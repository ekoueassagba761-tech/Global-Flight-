package com.example.data.repository

import com.example.data.local.CachedFlightEntity
import com.example.data.local.FlightDao
import com.example.data.model.AirspaceHub
import com.example.data.model.FlightState
import com.example.data.model.TrailPoint
import com.example.data.model.sanitizeSearchToken
import com.example.data.remote.FlightNetworkModule
import com.example.data.remote.FlightParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class AirspaceFetchResult(
    val flights: List<FlightState>,
    val sourceSummary: String,
    val warningMessage: String? = null,
    val recommendedIntervalSec: Int = 15,
    val fetchedAtMs: Long = System.currentTimeMillis()
)

class AirspaceApiException(
    message: String,
    val isRateLimited: Boolean = false,
    val retryAfterSec: Int? = null
) : Exception(message)

/**
 * Tracks upstream rate-limit (HTTP 429) cooldown windows and Retry-After headers
 * so polling never hammers an already throttled API.
 */
class ProviderCooldownTracker(
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val openSkyBlockedUntil = AtomicLong(0L)
    private val adsbBlockedUntil = AtomicLong(0L)

    fun isOpenSkyInCooldown(): Boolean = clockMs() < openSkyBlockedUntil.get()
    fun isAdsbInCooldown(): Boolean = clockMs() < adsbBlockedUntil.get()

    fun openSkyRemainingSec(): Int {
        val rem = ((openSkyBlockedUntil.get() - clockMs()) / 1000L).toInt()
        return rem.coerceAtLeast(0)
    }

    fun adsbRemainingSec(): Int {
        val rem = ((adsbBlockedUntil.get() - clockMs()) / 1000L).toInt()
        return rem.coerceAtLeast(0)
    }

    fun recordOpenSkyRateLimit(retryAfterHeader: String?): Int {
        val waitSec = parseRetryAfterSeconds(retryAfterHeader, defaultSec = 45)
        openSkyBlockedUntil.set(clockMs() + waitSec * 1000L)
        return waitSec
    }

    fun recordAdsbRateLimit(retryAfterHeader: String?): Int {
        val waitSec = parseRetryAfterSeconds(retryAfterHeader, defaultSec = 25)
        adsbBlockedUntil.set(clockMs() + waitSec * 1000L)
        return waitSec
    }

    companion object {
        fun parseRetryAfterSeconds(header: String?, defaultSec: Int): Int {
            val parsed = header?.trim()?.toIntOrNull()
            return (parsed ?: defaultSec).coerceIn(10, 300)
        }
    }
}

private sealed interface ApiCallOutcome {
    data class Success(val body: String) : ApiCallOutcome
    data class Failure(
        val reason: String,
        val isRateLimited: Boolean = false,
        val retryAfterSec: Int? = null
    ) : ApiCallOutcome
}

class FlightRepository(
    private val flightDao: FlightDao,
    private val cooldowns: ProviderCooldownTracker = ProviderCooldownTracker()
) {
    private val trailHistory = ConcurrentHashMap<String, MutableList<TrailPoint>>()

    val pinnedFlights: Flow<List<FlightState>> = flightDao.observePinnedFlights()
        .map { list -> list.map { it.toDomain() } }

    val recentFlights: Flow<List<FlightState>> = flightDao.observeRecentFlights()
        .map { list -> list.map { it.toDomain() } }

    val pinnedIds: Flow<Set<String>> = flightDao.observePinnedIds()
        .map { it.map { id -> id.lowercase() }.toSet() }

    suspend fun fetchAirspace(
        hub: AirspaceHub,
        customLat: Double? = null,
        customLon: Double? = null
    ): Result<AirspaceFetchResult> = withContext(Dispatchers.IO) {
        runCatching {
            when (hub) {
                AirspaceHub.GLOBAL -> fetchGlobalMixed()
                AirspaceHub.MILITARY -> {
                    ensureAdsbReady()
                    when (val res = executeAdsbCall { FlightNetworkModule.adsbLolService.getMilitary() }) {
                        is ApiCallOutcome.Success -> {
                            val flights = FlightParsers.parseAdsbLolAircraft(res.body, forceMilitary = true)
                            AirspaceFetchResult(
                                flights = attachTrails(flights.take(450)),
                                sourceSummary = "ADSB.lol Military"
                            )
                        }
                        is ApiCallOutcome.Failure -> throw AirspaceApiException(
                            message = res.reason,
                            isRateLimited = res.isRateLimited,
                            retryAfterSec = res.retryAfterSec
                        )
                    }
                }
                AirspaceHub.EMERGENCY -> fetchEmergencySquawks()
                AirspaceHub.NEARBY -> {
                    val lat = customLat ?: hub.centerLat
                    val lon = customLon ?: hub.centerLon
                    fetchRegionalWithFallback(lat, lon, hub.radiusNm)
                }
                else -> fetchRegionalWithFallback(hub.centerLat, hub.centerLon, hub.radiusNm)
            }
        }
    }

    private suspend fun fetchGlobalMixed(): AirspaceFetchResult {
        var openSkyWarning: String? = null

        if (!cooldowns.isOpenSkyInCooldown()) {
            when (val openSkyRes = executeOpenSkyCall { FlightNetworkModule.openSkyService.getAllStates() }) {
                is ApiCallOutcome.Success -> {
                    val parsed = runCatching { FlightParsers.parseOpenSkyStates(openSkyRes.body) }.getOrNull()
                    if (!parsed.isNullOrEmpty()) {
                        val prioritized = parsed
                            .filter { !it.onGround }
                            .let { airborne ->
                                if (airborne.size <= 500) airborne
                                else {
                                    val step = airborne.size / 500.0
                                    List(500) { idx -> airborne[(idx * step).toInt().coerceAtMost(airborne.lastIndex)] }
                                }
                            }
                        return AirspaceFetchResult(
                            flights = attachTrails(prioritized),
                            sourceSummary = "OpenSky Global (${parsed.size} live)",
                            recommendedIntervalSec = 20
                        )
                    } else {
                        openSkyWarning = "OpenSky returned empty global state; using ADSB.lol sectors"
                    }
                }
                is ApiCallOutcome.Failure -> {
                    openSkyWarning = "${openSkyRes.reason} • using ADSB.lol fallback"
                }
            }
        } else {
            openSkyWarning = "OpenSky cooldown (${cooldowns.openSkyRemainingSec()}s) • using ADSB.lol fallback"
        }

        ensureAdsbReady()

        // Fallback: parallel regional sweep across 4 high-density hubs + military to stay well below rate limits
        val sectors = listOf(
            48.85 to 2.35,     // Europe
            40.64 to -73.77,   // North America
            25.25 to 55.36,    // Middle East
            35.55 to 139.78    // Asia-Pacific
        )
        val outcomes = coroutineScope {
            val sectorJobs = sectors.map { (lat, lon) ->
                async {
                    executeAdsbCall { FlightNetworkModule.adsbLolService.getByRadius(lat, lon, 250) }
                }
            }
            val milJob = async {
                executeAdsbCall { FlightNetworkModule.adsbLolService.getMilitary() }
            }
            sectorJobs.awaitAll() + milJob.await()
        }

        val combined = mutableListOf<FlightState>()
        var firstFailure: ApiCallOutcome.Failure? = null
        var successCount = 0

        outcomes.forEachIndexed { idx, outcome ->
            when (outcome) {
                is ApiCallOutcome.Success -> {
                    successCount++
                    val isMil = idx == outcomes.lastIndex
                    runCatching {
                        FlightParsers.parseAdsbLolAircraft(outcome.body, forceMilitary = isMil)
                    }.getOrNull()?.let { combined.addAll(it) }
                }
                is ApiCallOutcome.Failure -> {
                    if (firstFailure == null) firstFailure = outcome
                }
            }
        }

        val unique = combined.distinctBy { it.icao24 }.take(500)
        if (unique.isEmpty() && successCount == 0) {
            val failure = firstFailure
            throw AirspaceApiException(
                message = failure?.reason ?: "Unable to reach OpenSky or ADSB.lol feeds",
                isRateLimited = failure?.isRateLimited ?: false,
                retryAfterSec = failure?.retryAfterSec
            )
        }

        return AirspaceFetchResult(
            flights = attachTrails(unique),
            sourceSummary = "ADSB.lol Global Sectors",
            warningMessage = openSkyWarning,
            recommendedIntervalSec = 20
        )
    }

    private suspend fun fetchRegionalWithFallback(
        lat: Double,
        lon: Double,
        radiusNm: Int
    ): AirspaceFetchResult {
        var adsbFailure: ApiCallOutcome.Failure? = null

        if (!cooldowns.isAdsbInCooldown()) {
            when (val res = executeAdsbCall { FlightNetworkModule.adsbLolService.getByRadius(lat, lon, radiusNm) }) {
                is ApiCallOutcome.Success -> {
                    val parsed = FlightParsers.parseAdsbLolAircraft(res.body)
                    return AirspaceFetchResult(
                        flights = attachTrails(parsed.take(450)),
                        sourceSummary = "ADSB.lol Radar"
                    )
                }
                is ApiCallOutcome.Failure -> adsbFailure = res
            }
        } else {
            adsbFailure = ApiCallOutcome.Failure(
                reason = "ADSB.lol cooldown (${cooldowns.adsbRemainingSec()}s)",
                isRateLimited = true,
                retryAfterSec = cooldowns.adsbRemainingSec()
            )
        }

        if (!cooldowns.isOpenSkyInCooldown()) {
            val openSkyRes = executeOpenSkyCall {
                FlightNetworkModule.openSkyService.getAllStates(
                    laMin = (lat - 4.5).coerceAtLeast(-85.0),
                    loMin = (lon - 6.0).coerceAtLeast(-180.0),
                    laMax = (lat + 4.5).coerceAtMost(85.0),
                    loMax = (lon + 6.0).coerceAtMost(180.0)
                )
            }
            when (openSkyRes) {
                is ApiCallOutcome.Success -> {
                    val parsed = FlightParsers.parseOpenSkyStates(openSkyRes.body)
                    return AirspaceFetchResult(
                        flights = attachTrails(parsed.take(450)),
                        sourceSummary = "OpenSky Regional",
                        warningMessage = adsbFailure?.let { "${it.reason} • Using OpenSky fallback" },
                        recommendedIntervalSec = 20
                    )
                }
                is ApiCallOutcome.Failure -> {
                    throw AirspaceApiException(
                        message = adsbFailure?.reason ?: openSkyRes.reason,
                        isRateLimited = (adsbFailure?.isRateLimited == true) || openSkyRes.isRateLimited,
                        retryAfterSec = adsbFailure?.retryAfterSec ?: openSkyRes.retryAfterSec
                    )
                }
            }
        }

        throw AirspaceApiException(
            message = adsbFailure?.reason ?: "Upstream ADS-B rate limit active",
            isRateLimited = true,
            retryAfterSec = adsbFailure?.retryAfterSec ?: cooldowns.adsbRemainingSec()
        )
    }

    private suspend fun fetchEmergencySquawks(): AirspaceFetchResult = coroutineScope {
        ensureAdsbReady()
        val codes = listOf("7700", "7600", "7500")
        val outcomes = codes.map { code ->
            async {
                executeAdsbCall { FlightNetworkModule.adsbLolService.getBySquawk(code) }
            }
        }.awaitAll()

        var anySuccess = false
        var firstFailure: ApiCallOutcome.Failure? = null
        val collected = mutableListOf<FlightState>()

        for (outcome in outcomes) {
            when (outcome) {
                is ApiCallOutcome.Success -> {
                    anySuccess = true
                    runCatching { FlightParsers.parseAdsbLolAircraft(outcome.body) }
                        .getOrNull()?.let { collected.addAll(it) }
                }
                is ApiCallOutcome.Failure -> {
                    if (firstFailure == null) firstFailure = outcome
                }
            }
        }

        if (!anySuccess && firstFailure != null) {
            throw AirspaceApiException(
                message = firstFailure.reason,
                isRateLimited = firstFailure.isRateLimited,
                retryAfterSec = firstFailure.retryAfterSec
            )
        }

        AirspaceFetchResult(
            flights = attachTrails(collected.distinctBy { it.icao24 }),
            sourceSummary = "Emergency Transponders (7700/7600/7500)",
            warningMessage = if (firstFailure != null) "Partial scan: ${firstFailure.reason}" else null
        )
    }

    suspend fun searchGlobalLive(query: String): Result<List<FlightState>> = withContext(Dispatchers.IO) {
        val clean = sanitizeSearchToken(query)
        if (clean.length < 2) {
            return@withContext Result.failure(
                AirspaceApiException("Enter at least 2 alphanumeric characters to search global ADS-B")
            )
        }
        if (cooldowns.isAdsbInCooldown()) {
            val sec = cooldowns.adsbRemainingSec()
            return@withContext Result.failure(
                AirspaceApiException(
                    message = "Global search rate-limited — retry in ${sec}s",
                    isRateLimited = true,
                    retryAfterSec = sec
                )
            )
        }

        runCatching {
            coroutineScope {
                val byCallsign = async {
                    executeAdsbCall { FlightNetworkModule.adsbLolService.getByCallsign(clean) }
                }
                val byReg = async {
                    executeAdsbCall { FlightNetworkModule.adsbLolService.getByReg(clean) }
                }
                val byHex = async {
                    if (clean.length == 6 && clean.all { it in '0'..'9' || it in 'A'..'F' }) {
                        executeAdsbCall { FlightNetworkModule.adsbLolService.getByHex(clean.lowercase()) }
                    } else null
                }

                val outcomes = listOfNotNull(byCallsign.await(), byReg.await(), byHex.await())
                var anySuccess = false
                var firstFailure: ApiCallOutcome.Failure? = null
                val merged = mutableListOf<FlightState>()

                for (outcome in outcomes) {
                    when (outcome) {
                        is ApiCallOutcome.Success -> {
                            anySuccess = true
                            runCatching { FlightParsers.parseAdsbLolAircraft(outcome.body) }
                                .getOrNull()?.let { merged.addAll(it) }
                        }
                        is ApiCallOutcome.Failure -> {
                            if (firstFailure == null) firstFailure = outcome
                        }
                    }
                }

                if (!anySuccess && firstFailure != null) {
                    throw AirspaceApiException(
                        message = firstFailure.reason,
                        isRateLimited = firstFailure.isRateLimited,
                        retryAfterSec = firstFailure.retryAfterSec
                    )
                }

                attachTrails(merged.distinctBy { it.icao24 })
            }
        }
    }

    suspend fun enrichOrRefreshFlight(current: FlightState): FlightState = withContext(Dispatchers.IO) {
        val refreshed = if (!cooldowns.isAdsbInCooldown()) {
            when (val res = executeAdsbCall { FlightNetworkModule.adsbLolService.getByHex(current.icao24.lowercase()) }) {
                is ApiCallOutcome.Success -> runCatching {
                    FlightParsers.parseAdsbLolAircraft(res.body).firstOrNull()
                }.getOrNull()
                is ApiCallOutcome.Failure -> null
            }
        } else null

        val merged = if (refreshed != null) {
            refreshed.copy(
                originCountry = if (refreshed.originCountry == "International") current.originCountry else refreshed.originCountry,
                trail = recordAndGetTrail(refreshed.icao24, refreshed.latitude, refreshed.longitude)
            )
        } else {
            current.copy(
                trail = recordAndGetTrail(current.icao24, current.latitude, current.longitude)
            )
        }

        val existing = flightDao.getFlightById(merged.icao24.lowercase())
        flightDao.upsertFlight(
            CachedFlightEntity.fromDomain(
                flight = merged,
                isPinned = existing?.isPinned ?: false
            )
        )
        merged
    }

    suspend fun refreshPinnedFlightsBatch(pinned: List<FlightState>): Result<Int> = withContext(Dispatchers.IO) {
        if (pinned.isEmpty()) return@withContext Result.success(0)
        if (cooldowns.isAdsbInCooldown()) {
            val sec = cooldowns.adsbRemainingSec()
            return@withContext Result.failure(
                AirspaceApiException("ADSB.lol cooldown — retry in ${sec}s", isRateLimited = true, retryAfterSec = sec)
            )
        }

        var updatedCount = 0
        var firstFailure: ApiCallOutcome.Failure? = null

        for (flight in pinned.take(10)) {
            when (val res = executeAdsbCall { FlightNetworkModule.adsbLolService.getByHex(flight.icao24.lowercase()) }) {
                is ApiCallOutcome.Success -> {
                    val fresh = runCatching { FlightParsers.parseAdsbLolAircraft(res.body).firstOrNull() }.getOrNull()
                    if (fresh != null) {
                        val merged = fresh.copy(
                            originCountry = if (fresh.originCountry == "International") flight.originCountry else fresh.originCountry,
                            trail = recordAndGetTrail(fresh.icao24, fresh.latitude, fresh.longitude)
                        )
                        flightDao.upsertFlight(CachedFlightEntity.fromDomain(merged, isPinned = true))
                        updatedCount++
                    }
                }
                is ApiCallOutcome.Failure -> {
                    if (firstFailure == null) firstFailure = res
                    if (res.isRateLimited) break
                }
            }
        }

        if (updatedCount == 0 && firstFailure != null) {
            Result.failure(
                AirspaceApiException(
                    message = firstFailure.reason,
                    isRateLimited = firstFailure.isRateLimited,
                    retryAfterSec = firstFailure.retryAfterSec
                )
            )
        } else {
            Result.success(updatedCount)
        }
    }

    suspend fun togglePin(flight: FlightState) = withContext(Dispatchers.IO) {
        val id = flight.icao24.lowercase()
        val existing = flightDao.getFlightById(id)
        if (existing == null) {
            flightDao.upsertFlight(CachedFlightEntity.fromDomain(flight, isPinned = true))
        } else {
            flightDao.upsertFlight(
                CachedFlightEntity.fromDomain(
                    flight = flight,
                    isPinned = !existing.isPinned
                )
            )
        }
    }

    suspend fun removeCachedFlight(icao24: String) = withContext(Dispatchers.IO) {
        flightDao.deleteFlight(icao24.lowercase())
    }

    private fun ensureAdsbReady() {
        if (cooldowns.isAdsbInCooldown()) {
            val sec = cooldowns.adsbRemainingSec()
            throw AirspaceApiException(
                message = "ADSB.lol rate limit active — retry in ${sec}s",
                isRateLimited = true,
                retryAfterSec = sec
            )
        }
    }

    private suspend fun executeOpenSkyCall(
        call: suspend () -> Response<ResponseBody>
    ): ApiCallOutcome {
        return executeHttpCall(
            providerName = "OpenSky",
            onRateLimit = { retryHeader -> cooldowns.recordOpenSkyRateLimit(retryHeader) },
            call = call
        )
    }

    private suspend fun executeAdsbCall(
        call: suspend () -> Response<ResponseBody>
    ): ApiCallOutcome {
        return executeHttpCall(
            providerName = "ADSB.lol",
            onRateLimit = { retryHeader -> cooldowns.recordAdsbRateLimit(retryHeader) },
            call = call
        )
    }

    private suspend fun executeHttpCall(
        providerName: String,
        onRateLimit: (String?) -> Int,
        call: suspend () -> Response<ResponseBody>
    ): ApiCallOutcome {
        return try {
            val response = call()
            when {
                response.isSuccessful -> {
                    val bodyStr = response.body()?.string().orEmpty()
                    if (bodyStr.isBlank()) {
                        ApiCallOutcome.Failure("$providerName returned an empty response")
                    } else {
                        ApiCallOutcome.Success(bodyStr)
                    }
                }
                response.code() == 429 -> {
                    val waitSec = onRateLimit(response.headers()["Retry-After"])
                    ApiCallOutcome.Failure(
                        reason = "$providerName rate-limited (HTTP 429, retry in ${waitSec}s)",
                        isRateLimited = true,
                        retryAfterSec = waitSec
                    )
                }
                response.code() == 404 -> {
                    // ADSB.lol returns empty or 404 when no aircraft match a callsign/reg
                    ApiCallOutcome.Success("{\"ac\":[]}")
                }
                else -> {
                    ApiCallOutcome.Failure("$providerName HTTP ${response.code()}")
                }
            }
        } catch (_: SocketTimeoutException) {
            ApiCallOutcome.Failure("$providerName request timed out")
        } catch (e: IOException) {
            ApiCallOutcome.Failure("$providerName network error: ${e.localizedMessage ?: "offline"}")
        } catch (e: Exception) {
            ApiCallOutcome.Failure("$providerName error: ${e.localizedMessage ?: "unexpected response"}")
        }
    }

    private fun attachTrails(flights: List<FlightState>): List<FlightState> {
        return flights.map { flight ->
            flight.copy(
                trail = recordAndGetTrail(flight.icao24, flight.latitude, flight.longitude)
            )
        }
    }

    private fun recordAndGetTrail(icao24: String, lat: Double, lon: Double): List<TrailPoint> {
        val list = trailHistory.getOrPut(icao24.lowercase()) { mutableListOf() }
        synchronized(list) {
            val last = list.lastOrNull()
            if (last == null || kotlin.math.abs(last.latitude - lat) > 0.0005 || kotlin.math.abs(last.longitude - lon) > 0.0005) {
                list.add(TrailPoint(lat, lon))
                if (list.size > 14) {
                    list.removeAt(0)
                }
            }
            return list.toList()
        }
    }
}
