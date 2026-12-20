package com.example.data.remote

import com.example.data.model.AdsbDbRouteData
import com.example.data.model.AirportWaypoint
import com.example.data.model.OpenSkyFlightLegRecord
import com.example.data.model.TrailPoint
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface AdsbDbService {
    @GET("v0/callsign/{callsign}")
    suspend fun getRouteByCallsign(
        @Path("callsign") callsign: String
    ): Response<ResponseBody>
}

interface OpenSkyRouteService {
    @GET("api/flights/aircraft")
    suspend fun getFlightsByAircraft(
        @Query("icao24") icao24: String,
        @Query("begin") beginEpochSec: Long,
        @Query("end") endEpochSec: Long
    ): Response<ResponseBody>

    @GET("api/tracks/all")
    suspend fun getTrackByAircraft(
        @Query("icao24") icao24: String,
        @Query("time") timeEpochSec: Long = 0L
    ): Response<ResponseBody>
}

object RouteAndRadioNetworkModule {
    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("Accept", "application/json")
                    .header("User-Agent", "GlobalFlightAndroid/1.0")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    val adsbDbService: AdsbDbService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.adsbdb.com/")
            .client(okHttpClient)
            .build()
            .create(AdsbDbService::class.java)
    }

    val openSkyRouteService: OpenSkyRouteService by lazy {
        Retrofit.Builder()
            .baseUrl("https://opensky-network.org/")
            .client(okHttpClient)
            .build()
            .create(OpenSkyRouteService::class.java)
    }
}

object RouteAndRadioParsers {

    fun parseAdsbDbRoute(jsonText: String): AdsbDbRouteData? {
        if (jsonText.isBlank()) return null
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        val responseObj = root.optJSONObject("response") ?: return null
        val routeObj = responseObj.optJSONObject("flightroute") ?: return null

        val callsign = routeObj.optString("callsign", "").trim().uppercase()
        val airlineName = routeObj.optJSONObject("airline")
            ?.optString("name", "")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        val origin = parseAdsbDbAirport(routeObj.optJSONObject("origin"))
        val destination = parseAdsbDbAirport(routeObj.optJSONObject("destination"))

        if (origin == null && destination == null) return null
        return AdsbDbRouteData(
            callsign = callsign,
            airlineName = airlineName,
            origin = origin,
            destination = destination
        )
    }

    private fun parseAdsbDbAirport(obj: JSONObject?): AirportWaypoint? {
        obj ?: return null
        val icao = obj.optString("icao_code", "").trim().uppercase()
        val iata = obj.optString("iata_code", "").trim().uppercase()
        val name = obj.optString("name", "").trim()
        val city = obj.optString("municipality", "").trim()
        val country = obj.optString("country_name", "").trim()
        val lat = if (obj.has("latitude") && !obj.isNull("latitude")) obj.optDouble("latitude", Double.NaN) else Double.NaN
        val lon = if (obj.has("longitude") && !obj.isNull("longitude")) obj.optDouble("longitude", Double.NaN) else Double.NaN
        val elev = obj.optInt("elevation", 0)

        if (icao.isBlank() && iata.isBlank() && name.isBlank()) return null
        return AirportWaypoint(
            icaoCode = icao,
            iataCode = iata,
            name = name,
            city = city,
            country = country,
            latitude = lat.takeIf { !it.isNaN() },
            longitude = lon.takeIf { !it.isNaN() },
            elevationFt = elev
        )
    }

    fun parseOpenSkyFlightLegs(jsonText: String): List<OpenSkyFlightLegRecord> {
        if (jsonText.isBlank()) return emptyList()
        val array = runCatching { JSONArray(jsonText) }.getOrNull() ?: return emptyList()
        val results = mutableListOf<OpenSkyFlightLegRecord>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val icao24 = obj.optString("icao24", "").trim().lowercase()
            val callsign = obj.optString("callsign", "").trim().uppercase()
            val dep = obj.optString("estDepartureAirport", "").trim().uppercase().takeIf { it.isNotBlank() && it != "null" }
            val arr = obj.optString("estArrivalAirport", "").trim().uppercase().takeIf { it.isNotBlank() && it != "null" }
            val firstSeen = obj.optLong("firstSeen", 0L)
            val lastSeen = obj.optLong("lastSeen", 0L)
            if (dep == null && arr == null) continue
            results += OpenSkyFlightLegRecord(
                icao24 = icao24,
                callsign = callsign,
                departureIcao = dep,
                arrivalIcao = arr,
                firstSeenEpochSec = firstSeen,
                lastSeenEpochSec = lastSeen
            )
        }
        return results
    }

    fun parseOpenSkyTrack(jsonText: String): List<TrailPoint> {
        if (jsonText.isBlank()) return emptyList()
        val obj = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val path = obj.optJSONArray("path") ?: return emptyList()
        val points = mutableListOf<TrailPoint>()
        for (i in 0 until path.length()) {
            val row = path.optJSONArray(i) ?: continue
            if (row.length() < 3) continue
            val lat = row.optDouble(1, Double.NaN)
            val lon = row.optDouble(2, Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            points += TrailPoint(latitude = lat, longitude = lon)
        }
        return points
    }
}
