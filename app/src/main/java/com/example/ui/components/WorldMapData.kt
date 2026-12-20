package com.example.ui.components

/**
 * Simplified vector coastline polygons (lat, lon pairs) for the interactive global radar Canvas.
 * Uses Equirectangular projection so pan/zoom and lat/lon hit-testing stay crisp and exact.
 */
object WorldMapData {
    val continents: List<List<Pair<Double, Double>>> = listOf(
        // North & Central America
        listOf(
            70.0 to -162.0, 71.0 to -156.0, 69.0 to -135.0, 68.0 to -115.0, 66.0 to -95.0,
            63.0 to -80.0, 58.0 to -78.0, 53.0 to -60.0, 47.0 to -53.0, 44.0 to -66.0,
            41.0 to -70.0, 35.0 to -75.0, 25.0 to -80.0, 29.0 to -85.0, 28.0 to -96.0,
            21.0 to -97.0, 21.0 to -87.0, 15.0 to -84.0, 9.0 to -79.0, 8.0 to -83.0,
            14.0 to -92.0, 19.0 to -104.0, 24.0 to -110.0, 32.0 to -117.0, 38.0 to -123.0,
            48.0 to -125.0, 58.0 to -137.0, 60.0 to -150.0, 55.0 to -162.0, 63.0 to -166.0
        ),
        // Greenland
        listOf(
            82.0 to -32.0, 76.0 to -18.0, 68.0 to -26.0, 60.0 to -44.0, 67.0 to -53.0,
            76.0 to -68.0, 81.0 to -55.0
        ),
        // South America
        listOf(
            11.0 to -75.0, 10.0 to -62.0, 5.0 to -52.0, 0.0 to -49.0, -5.0 to -35.0,
            -15.0 to -39.0, -23.0 to -42.0, -34.0 to -53.0, -42.0 to -64.0, -54.0 to -68.0,
            -53.0 to -74.0, -42.0 to -74.0, -30.0 to -71.0, -18.0 to -70.0, -5.0 to -81.0,
            2.0 to -78.0, 8.0 to -77.0
        ),
        // Europe (Mainland)
        listOf(
            36.0 to -9.0, 43.0 to -9.0, 44.0 to -2.0, 48.0 to -4.0, 51.0 to 2.0,
            54.0 to 8.0, 57.0 to 10.0, 55.0 to 13.0, 54.0 to 19.0, 59.0 to 24.0,
            60.0 to 29.0, 66.0 to 25.0, 70.0 to 20.0, 71.0 to 28.0, 68.0 to 40.0,
            55.0 to 38.0, 46.0 to 38.0, 45.0 to 29.0, 41.0 to 29.0, 38.0 to 24.0,
            37.0 to 22.0, 40.0 to 19.0, 45.0 to 13.0, 40.0 to 18.0, 38.0 to 15.0,
            44.0 to 9.0, 41.0 to 2.0, 36.0 to -5.0
        ),
        // Great Britain & Ireland
        listOf(
            50.0 to -5.0, 52.0 to -5.0, 55.0 to -5.0, 58.0 to -5.0, 58.0 to -2.0,
            53.0 to 1.0, 51.0 to 1.0
        ),
        listOf(
            51.5 to -10.0, 54.0 to -10.0, 55.0 to -6.0, 52.0 to -6.5
        ),
        // Africa
        listOf(
            35.8 to -5.8, 37.0 to 10.0, 32.0 to 15.0, 31.0 to 32.0, 22.0 to 36.0,
            12.0 to 44.0, 11.5 to 51.0, 2.0 to 45.0, -10.0 to 40.0, -25.0 to 33.0,
            -34.5 to 20.0, -32.0 to 18.0, -18.0 to 12.0, -5.0 to 12.0, 4.0 to 9.0,
            5.0 to -3.0, 6.0 to -11.0, 15.0 to -17.0, 25.0 to -15.0, 32.0 to -9.5
        ),
        // Madagascar
        listOf(
            -12.0 to 49.0, -17.0 to 50.0, -25.0 to 47.0, -24.0 to 44.0, -15.0 to 46.0
        ),
        // Middle East & Asia
        listOf(
            41.0 to 29.0, 42.0 to 41.0, 46.0 to 48.0, 55.0 to 40.0, 68.0 to 44.0,
            71.0 to 65.0, 74.0 to 105.0, 71.0 to 140.0, 66.0 to 170.0, 60.0 to 164.0,
            52.0 to 141.0, 42.0 to 131.0, 38.0 to 128.0, 35.0 to 126.0, 38.0 to 121.0,
            31.0 to 122.0, 22.0 to 114.0, 20.0 to 106.0, 10.0 to 104.0, 1.5 to 103.5,
            8.0 to 98.0, 16.0 to 96.0, 22.0 to 91.0, 16.0 to 81.0, 8.0 to 77.5,
            20.0 to 72.5, 25.0 to 66.0, 25.0 to 57.0, 29.0 to 49.0, 24.0 to 52.0,
            22.0 to 59.5, 13.0 to 45.0, 20.0 to 40.0, 29.0 to 35.0, 36.0 to 36.0,
            37.0 to 27.0
        ),
        // Japan
        listOf(
            31.0 to 131.0, 34.0 to 136.0, 38.0 to 141.0, 43.0 to 145.0, 44.0 to 141.0,
            38.0 to 139.0, 35.0 to 132.0
        ),
        // Australia
        listOf(
            -12.0 to 131.0, -11.0 to 142.0, -19.0 to 147.0, -28.0 to 153.5, -37.5 to 150.0,
            -38.5 to 144.0, -34.0 to 135.0, -32.0 to 125.0, -34.0 to 115.0, -22.0 to 114.0,
            -16.0 to 124.0
        ),
        // New Zealand
        listOf(
            -35.0 to 173.0, -38.0 to 178.0, -46.0 to 168.0, -44.0 to 168.0, -40.0 to 174.0
        )
    )
}
