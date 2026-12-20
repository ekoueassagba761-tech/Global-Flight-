package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.IndigoHighAlt

enum class FlightCategory(val code: String, val label: String, val color: Color) {
    VFR("VFR", "Visual (VFR)", EmeraldAirborne),
    MVFR("MVFR", "Marginal (MVFR)", SkyCyan),
    IFR("IFR", "Instrument (IFR)", IndigoHighAlt),
    LIFR("LIFR", "Low Instrument (LIFR)", SquawkRed)
}

data class MetarReport(
    val airportCode: String,
    val airportName: String,
    val latitude: Double,
    val longitude: Double,
    val rawMetar: String,
    val flightCategory: FlightCategory,
    val windDirDeg: Int,
    val windSpeedKt: Int,
    val windGustKt: Int?,
    val tempC: Int,
    val dewPointC: Int,
    val altimeterInHg: Double,
    val visibilityKm: Double,
    val weatherSummary: String
)

data class RadarReflectivityCell(
    val latitude: Double,
    val longitude: Double,
    val radiusKm: Double,
    val dbzIntensity: Float // 15f (light rain) to 55f (heavy thunderstorm)
)

data class WindVector(
    val latitude: Double,
    val longitude: Double,
    val directionDeg: Float,
    val speedKnots: Float
)
