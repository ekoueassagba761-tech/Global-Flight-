package com.example.data.repository

import com.example.data.model.AircraftPhotoLookupState
import com.example.data.model.AircraftPhotoMetadata
import com.example.data.model.FlightState
import com.example.data.remote.FlightNetworkModule
import com.example.data.remote.FlightParsers
import com.example.data.remote.PlanespottersPhotoService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class AircraftPhotoRepository(
    private val photoService: PlanespottersPhotoService = FlightNetworkModule.planespottersService,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private data class CachedEntry(
        val state: AircraftPhotoLookupState,
        val expiresAtMs: Long,
        val attemptedWithRegistration: Boolean
    )

    private val cache = ConcurrentHashMap<String, CachedEntry>()
    private val inFlightKeys = ConcurrentHashMap.newKeySet<String>()
    private val listFetchSemaphore = Semaphore(permits = 3)
    private val rateLimitedUntilMs = AtomicLong(0L)

    private val _photosFlow = MutableStateFlow<Map<String, AircraftPhotoLookupState>>(emptyMap())
    val photosFlow: StateFlow<Map<String, AircraftPhotoLookupState>> = _photosFlow.asStateFlow()

    suspend fun ensurePhotoLoaded(flight: FlightState) {
        val key = normalizeIcaoKey(flight.icao24)
        if (key.isEmpty()) return

        val reg = normalizeRegistration(flight.registration)
        val existing = cache[key]
        val now = clockMs()
        if (existing != null && now < existing.expiresAtMs) {
            if (existing.state is AircraftPhotoLookupState.Loaded) return
            if (existing.state is AircraftPhotoLookupState.Unavailable &&
                (reg == null || existing.attemptedWithRegistration)
            ) {
                return
            }
        }

        if (!inFlightKeys.add(key)) return
        try {
            listFetchSemaphore.withPermit {
                resolveAndCache(key = key, registration = reg)
            }
        } finally {
            inFlightKeys.remove(key)
        }
    }

    suspend fun fetchPhotoPriority(flight: FlightState) {
        val key = normalizeIcaoKey(flight.icao24)
        if (key.isEmpty()) return

        val reg = normalizeRegistration(flight.registration)
        val existing = cache[key]
        val now = clockMs()
        if (existing != null && now < existing.expiresAtMs) {
            if (existing.state is AircraftPhotoLookupState.Loaded) return
            if (existing.state is AircraftPhotoLookupState.Unavailable &&
                (reg == null || existing.attemptedWithRegistration)
            ) {
                return
            }
        }

        if (!inFlightKeys.add(key)) return
        try {
            resolveAndCache(key = key, registration = reg)
        } finally {
            inFlightKeys.remove(key)
        }
    }

    private suspend fun resolveAndCache(
        key: String,
        registration: String?
    ) = withContext(Dispatchers.IO) {
        val now = clockMs()
        if (now < rateLimitedUntilMs.get()) {
            if (_photosFlow.value[key] !is AircraftPhotoLookupState.Loaded) {
                publishState(
                    key = key,
                    state = AircraftPhotoLookupState.Unavailable("Rate-limited"),
                    ttlMs = 30_000L,
                    attemptedWithRegistration = false
                )
            }
            return@withContext
        }

        publishTransientLoading(key)

        var photo: AircraftPhotoMetadata? = null
        var transientFailureReason: String? = null

        // 1. Primary lookup by real 6-hex ICAO24 transponder address
        if (isValidIcao24Hex(key)) {
            when (val res = queryPhotoByHex(key)) {
                is PhotoQueryResult.Found -> photo = res.photo
                is PhotoQueryResult.Empty -> Unit
                is PhotoQueryResult.RateLimited -> {
                    publishState(
                        key = key,
                        state = AircraftPhotoLookupState.Unavailable(res.reason),
                        ttlMs = 45_000L,
                        attemptedWithRegistration = false
                    )
                    return@withContext
                }
                is PhotoQueryResult.Error -> transientFailureReason = res.reason
            }
        }

        // 2. Fallback lookup by tail registration if available
        if (photo == null && registration != null) {
            when (val res = queryPhotoByReg(registration)) {
                is PhotoQueryResult.Found -> photo = res.photo
                is PhotoQueryResult.Empty -> Unit
                is PhotoQueryResult.RateLimited -> {
                    publishState(
                        key = key,
                        state = AircraftPhotoLookupState.Unavailable(res.reason),
                        ttlMs = 45_000L,
                        attemptedWithRegistration = true
                    )
                    return@withContext
                }
                is PhotoQueryResult.Error -> transientFailureReason = res.reason
            }
        }

        if (photo != null) {
            publishState(
                key = key,
                state = AircraftPhotoLookupState.Loaded(photo),
                ttlMs = LOADED_TTL_MS,
                attemptedWithRegistration = registration != null
            )
        } else {
            publishState(
                key = key,
                state = AircraftPhotoLookupState.Unavailable(transientFailureReason),
                ttlMs = if (transientFailureReason != null) ERROR_RETRY_TTL_MS else UNAVAILABLE_TTL_MS,
                attemptedWithRegistration = registration != null
            )
        }
    }

    private sealed interface PhotoQueryResult {
        data class Found(val photo: AircraftPhotoMetadata) : PhotoQueryResult
        data object Empty : PhotoQueryResult
        data class RateLimited(val reason: String) : PhotoQueryResult
        data class Error(val reason: String) : PhotoQueryResult
    }

    private suspend fun queryPhotoByHex(icao24: String): PhotoQueryResult {
        return executePhotoCall { photoService.getPhotosByHex(icao24) }
    }

    private suspend fun queryPhotoByReg(registration: String): PhotoQueryResult {
        return executePhotoCall { photoService.getPhotosByRegistration(registration) }
    }

    private suspend fun executePhotoCall(
        call: suspend () -> retrofit2.Response<okhttp3.ResponseBody>
    ): PhotoQueryResult {
        return try {
            val response = call()
            when {
                response.isSuccessful -> {
                    val body = response.body()?.string().orEmpty()
                    val parsed = FlightParsers.parsePlanespottersPhotosJson(body)
                    if (parsed != null) PhotoQueryResult.Found(parsed) else PhotoQueryResult.Empty
                }
                response.code() == 404 -> PhotoQueryResult.Empty
                response.code() == 429 -> {
                    val retrySec = response.headers()["Retry-After"]?.toIntOrNull()?.coerceIn(15, 180) ?: 45
                    rateLimitedUntilMs.set(clockMs() + retrySec * 1000L)
                    PhotoQueryResult.RateLimited("HTTP 429")
                }
                else -> PhotoQueryResult.Error("HTTP ${response.code()}")
            }
        } catch (e: Exception) {
            PhotoQueryResult.Error(e.localizedMessage ?: "Network error")
        }
    }

    private fun publishTransientLoading(key: String) {
        val current = _photosFlow.value
        if (current[key] is AircraftPhotoLookupState.Loaded) return
        _photosFlow.value = current + (key to AircraftPhotoLookupState.Loading)
    }

    private fun publishState(
        key: String,
        state: AircraftPhotoLookupState,
        ttlMs: Long,
        attemptedWithRegistration: Boolean
    ) {
        cache[key] = CachedEntry(
            state = state,
            expiresAtMs = clockMs() + ttlMs,
            attemptedWithRegistration = attemptedWithRegistration
        )
        // Cap in-memory cache to avoid unbounded growth during long sessions
        if (cache.size > MAX_CACHE_ENTRIES) {
            val keysToDrop = cache.entries
                .sortedBy { it.value.expiresAtMs }
                .take(cache.size - MAX_CACHE_ENTRIES)
                .map { it.key }
            keysToDrop.forEach { cache.remove(it) }
        }
        val next = HashMap<String, AircraftPhotoLookupState>(cache.size)
        cache.forEach { (k, v) -> next[k] = v.state }
        _photosFlow.value = next
    }

    companion object {
        private const val LOADED_TTL_MS = 2 * 60 * 60 * 1000L
        private const val UNAVAILABLE_TTL_MS = 15 * 60 * 1000L
        private const val ERROR_RETRY_TTL_MS = 60 * 1000L
        private const val MAX_CACHE_ENTRIES = 600

        fun normalizeIcaoKey(icao24: String): String =
            icao24.trim().removePrefix("~").lowercase()

        fun isValidIcao24Hex(normalizedKey: String): Boolean =
            normalizedKey.length == 6 && normalizedKey.all { it in '0'..'9' || it in 'a'..'f' }

        fun normalizeRegistration(registration: String?): String? {
            val cleaned = registration?.trim()?.uppercase()?.filter {
                it in 'A'..'Z' || it in '0'..'9' || it == '-'
            }.orEmpty()
            return cleaned.takeIf { it.length >= 3 }
        }
    }
}
