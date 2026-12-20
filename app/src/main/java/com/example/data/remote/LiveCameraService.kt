package com.example.data.remote

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface FaaWeatherCamsService {
    @GET("sites")
    suspend fun getSites(): Response<ResponseBody>

    @GET("summary")
    suspend fun getSiteSummary(@Query("siteId") siteId: Int): Response<ResponseBody>
}

data class StreamProbeResult(
    val isReachable: Boolean,
    val httpCode: Int? = null,
    val detail: String,
    val verifiedAtEpochSec: Long = System.currentTimeMillis() / 1000L
)

object LiveCameraNetworkModule {
    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "GlobalFlightAndroid/1.0")
                    .header("Accept", "application/json, application/vnd.apple.mpegurl, */*")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    val faaWeatherCamsService: FaaWeatherCamsService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.weathercams.faa.gov/")
            .client(probeClient)
            .build()
            .create(FaaWeatherCamsService::class.java)
    }

    fun probeStreamEndpoint(url: String): StreamProbeResult {
        if (!url.startsWith("https://", ignoreCase = true)) {
            return StreamProbeResult(
                isReachable = false,
                detail = "Only authorized HTTPS stream URLs are permitted"
            )
        }
        return try {
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Range", "bytes=0-2048")
                .build()
            probeClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) {
                    StreamProbeResult(
                        isReachable = true,
                        httpCode = resp.code,
                        detail = "Verified HTTP ${resp.code}"
                    )
                } else {
                    StreamProbeResult(
                        isReachable = false,
                        httpCode = resp.code,
                        detail = "Stream unavailable (HTTP ${resp.code})"
                    )
                }
            }
        } catch (e: Exception) {
            StreamProbeResult(
                isReachable = false,
                detail = e.localizedMessage ?: "Connection failed while verifying stream"
            )
        }
    }
}
