package com.example.data.remote

import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface OpenSkyService {
    @GET("api/states/all")
    suspend fun getAllStates(
        @Query("lamin") laMin: Double? = null,
        @Query("lomin") loMin: Double? = null,
        @Query("lamax") laMax: Double? = null,
        @Query("lomax") loMax: Double? = null
    ): Response<ResponseBody>
}

interface AdsbLolService {
    @GET("v2/lat/{lat}/lon/{lon}/dist/{dist}")
    suspend fun getByRadius(
        @Path("lat") lat: Double,
        @Path("lon") lon: Double,
        @Path("dist") distNm: Int
    ): Response<ResponseBody>

    @GET("v2/mil")
    suspend fun getMilitary(): Response<ResponseBody>

    @GET("v2/sqk/{squawk}")
    suspend fun getBySquawk(@Path("squawk") squawk: String): Response<ResponseBody>

    @GET("v2/callsign/{callsign}")
    suspend fun getByCallsign(@Path("callsign") callsign: String): Response<ResponseBody>

    @GET("v2/hex/{icao}")
    suspend fun getByHex(@Path("icao") icao: String): Response<ResponseBody>

    @GET("v2/reg/{reg}")
    suspend fun getByReg(@Path("reg") reg: String): Response<ResponseBody>
}

interface PlanespottersPhotoService {
    @GET("pub/photos/hex/{icao24}")
    suspend fun getPhotosByHex(@Path("icao24") icao24: String): Response<ResponseBody>

    @GET("pub/photos/reg/{registration}")
    suspend fun getPhotosByRegistration(@Path("registration") registration: String): Response<ResponseBody>
}

object FlightNetworkModule {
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

    val openSkyService: OpenSkyService by lazy {
        Retrofit.Builder()
            .baseUrl("https://opensky-network.org/")
            .client(okHttpClient)
            .build()
            .create(OpenSkyService::class.java)
    }

    val adsbLolService: AdsbLolService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.adsb.lol/")
            .client(okHttpClient)
            .build()
            .create(AdsbLolService::class.java)
    }

    val planespottersService: PlanespottersPhotoService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.planespotters.net/")
            .client(okHttpClient)
            .build()
            .create(PlanespottersPhotoService::class.java)
    }
}
