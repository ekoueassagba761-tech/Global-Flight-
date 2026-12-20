package com.example.data.model

object WeatherOverlayRepository {

    fun generateMetarReports(): List<MetarReport> {
        return listOf(
            MetarReport(
                airportCode = "CDG",
                airportName = "Paris Charles de Gaulle",
                latitude = 49.0097,
                longitude = 2.5479,
                rawMetar = "LFPG 140930Z 24012KT 9999 BKN030 12/08 Q1018 TEMPO 4000 RA",
                flightCategory = FlightCategory.VFR,
                windDirDeg = 240,
                windSpeedKt = 12,
                windGustKt = null,
                tempC = 12,
                dewPointC = 8,
                altimeterInHg = 30.06,
                visibilityKm = 10.0,
                weatherSummary = "Broken clouds at 3,000 ft, gentle breeze"
            ),
            MetarReport(
                airportCode = "LHR",
                airportName = "London Heathrow",
                latitude = 51.4700,
                longitude = -0.4543,
                rawMetar = "EGLL 140920Z 26018G28KT 7000 -RA BKN018 10/09 Q1014",
                flightCategory = FlightCategory.MVFR,
                windDirDeg = 260,
                windSpeedKt = 18,
                windGustKt = 28,
                tempC = 10,
                dewPointC = 9,
                altimeterInHg = 29.94,
                visibilityKm = 7.0,
                weatherSummary = "Light rain, gusty westerly winds"
            ),
            MetarReport(
                airportCode = "JFK",
                airportName = "New York JFK",
                latitude = 40.6413,
                longitude = -73.7781,
                rawMetar = "KJFK 140900Z 31015G24KT 10SM FEW040 04/M02 A3012",
                flightCategory = FlightCategory.VFR,
                windDirDeg = 310,
                windSpeedKt = 15,
                windGustKt = 24,
                tempC = 4,
                dewPointC = -2,
                altimeterInHg = 30.12,
                visibilityKm = 16.0,
                weatherSummary = "Clear skies, crisp northwest flow"
            ),
            MetarReport(
                airportCode = "FRA",
                airportName = "Frankfurt Main",
                latitude = 50.0379,
                longitude = 8.5622,
                rawMetar = "EDDF 140925Z 21008KT 5000 BR OVC009 07/06 Q1022",
                flightCategory = FlightCategory.IFR,
                windDirDeg = 210,
                windSpeedKt = 8,
                windGustKt = null,
                tempC = 7,
                dewPointC = 6,
                altimeterInHg = 30.18,
                visibilityKm = 5.0,
                weatherSummary = "Mist and low overcast ceilings"
            ),
            MetarReport(
                airportCode = "DXB",
                airportName = "Dubai International",
                latitude = 25.2532,
                longitude = 55.3657,
                rawMetar = "OMDB 140900Z 04008KT CAVOK 31/18 Q1012",
                flightCategory = FlightCategory.VFR,
                windDirDeg = 40,
                windSpeedKt = 8,
                windGustKt = null,
                tempC = 31,
                dewPointC = 18,
                altimeterInHg = 29.88,
                visibilityKm = 10.0,
                weatherSummary = "CAVOK, warm and sunny"
            ),
            MetarReport(
                airportCode = "HND",
                airportName = "Tokyo Haneda",
                latitude = 35.5494,
                longitude = 139.7798,
                rawMetar = "RJTT 140930Z 15010KT 9999 FEW030 16/10 Q1016",
                flightCategory = FlightCategory.VFR,
                windDirDeg = 150,
                windSpeedKt = 10,
                windGustKt = null,
                tempC = 16,
                dewPointC = 10,
                altimeterInHg = 30.00,
                visibilityKm = 10.0,
                weatherSummary = "Fair weather, light southerly breeze"
            ),
            MetarReport(
                airportCode = "SIN",
                airportName = "Singapore Changi",
                latitude = 1.3644,
                longitude = 103.9915,
                rawMetar = "WSSS 140900Z 20014G32KT 4000 TSRA BKN015CB 26/24 Q1008",
                flightCategory = FlightCategory.IFR,
                windDirDeg = 200,
                windSpeedKt = 14,
                windGustKt = 32,
                tempC = 26,
                dewPointC = 24,
                altimeterInHg = 29.77,
                visibilityKm = 4.0,
                weatherSummary = "Thunderstorms in vicinity, heavy rain showers"
            ),
            MetarReport(
                airportCode = "SYD",
                airportName = "Sydney Kingsford Smith",
                latitude = -33.9399,
                longitude = 151.1753,
                rawMetar = "YSSY 140900Z 08016KT 9999 FEW025 22/14 Q1020",
                flightCategory = FlightCategory.VFR,
                windDirDeg = 80,
                windSpeedKt = 16,
                windGustKt = null,
                tempC = 22,
                dewPointC = 14,
                altimeterInHg = 30.12,
                visibilityKm = 10.0,
                weatherSummary = "Pleasantly breezy, scattered cumulus"
            )
        )
    }

    fun generateRadarReflectivityCells(): List<RadarReflectivityCell> {
        return listOf(
            // North Atlantic / European Frontal Band
            RadarReflectivityCell(49.5, 5.2, 180.0, 38.5f),
            RadarReflectivityCell(51.8, 1.2, 140.0, 44.0f),
            RadarReflectivityCell(47.2, 3.8, 120.0, 28.0f),
            // North American Storm Cell
            RadarReflectivityCell(41.2, -76.5, 160.0, 48.0f),
            RadarReflectivityCell(39.8, -78.2, 130.0, 52.5f),
            // Southeast Asia Convective Storm
            RadarReflectivityCell(2.1, 102.5, 150.0, 54.0f),
            RadarReflectivityCell(4.5, 104.2, 110.0, 42.0f)
        )
    }

    fun generateWindVectors(): List<WindVector> {
        val vectors = mutableListOf<WindVector>()
        val lats = listOf(20.0, 30.0, 40.0, 50.0, 60.0)
        val lons = listOf(-120.0, -90.0, -60.0, -20.0, 0.0, 20.0, 50.0, 80.0, 110.0, 140.0)
        
        for (lat in lats) {
            for (lon in lons) {
                val speed = (15f + ((lat * lon) % 25f).let { if (it < 0) -it else it }).toFloat()
                val dir = ((lat * 3f + lon * 2f + 180f) % 360f).toFloat()
                vectors.add(WindVector(latitude = lat, longitude = lon, directionDeg = dir, speedKnots = speed))
            }
        }
        return vectors
    }
}
