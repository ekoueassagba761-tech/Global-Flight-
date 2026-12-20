package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.FlightState

@Entity(tableName = "cached_flights")
data class CachedFlightEntity(
    @PrimaryKey val icao24: String,
    val callsign: String,
    val originCountry: String,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val velocityMps: Double?,
    val trueTrackDeg: Float?,
    val verticalRateMps: Double?,
    val onGround: Boolean,
    val squawk: String?,
    val registration: String?,
    val aircraftTypeCode: String?,
    val aircraftModelName: String?,
    val isMilitary: Boolean,
    val emergencyStatus: String?,
    val sourceLabel: String,
    val lastContactEpochSec: Long,
    val isPinned: Boolean,
    val lastViewedAtMs: Long
) {
    fun toDomain(): FlightState = FlightState(
        icao24 = icao24,
        callsign = callsign,
        originCountry = originCountry,
        latitude = latitude,
        longitude = longitude,
        altitudeMeters = altitudeMeters,
        velocityMps = velocityMps,
        trueTrackDeg = trueTrackDeg,
        verticalRateMps = verticalRateMps,
        onGround = onGround,
        squawk = squawk,
        registration = registration,
        aircraftTypeCode = aircraftTypeCode,
        aircraftModelName = aircraftModelName,
        isMilitary = isMilitary,
        emergencyStatus = emergencyStatus,
        sourceLabel = sourceLabel,
        lastContactEpochSec = lastContactEpochSec
    )

    companion object {
        fun fromDomain(
            flight: FlightState,
            isPinned: Boolean,
            lastViewedAtMs: Long = System.currentTimeMillis()
        ): CachedFlightEntity = CachedFlightEntity(
            icao24 = flight.icao24.lowercase(),
            callsign = flight.callsign,
            originCountry = flight.originCountry,
            latitude = flight.latitude,
            longitude = flight.longitude,
            altitudeMeters = flight.altitudeMeters,
            velocityMps = flight.velocityMps,
            trueTrackDeg = flight.trueTrackDeg,
            verticalRateMps = flight.verticalRateMps,
            onGround = flight.onGround,
            squawk = flight.squawk,
            registration = flight.registration,
            aircraftTypeCode = flight.aircraftTypeCode,
            aircraftModelName = flight.aircraftModelName,
            isMilitary = flight.isMilitary,
            emergencyStatus = flight.emergencyStatus,
            sourceLabel = flight.sourceLabel,
            lastContactEpochSec = flight.lastContactEpochSec,
            isPinned = isPinned,
            lastViewedAtMs = lastViewedAtMs
        )
    }
}
