package com.example.data.remote

import com.example.data.model.AirportCameraFeed
import com.example.data.model.CameraAngleFrame
import com.example.data.model.CameraStreamStatus
import com.example.data.model.CameraViewZone
import com.example.data.model.StreamFormat
import org.json.JSONArray
import org.json.JSONObject

object LiveCameraParsers {

    fun parseFaaWeatherCamSites(
        rawJson: String,
        limit: Int = 24
    ): List<AirportCameraFeed> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val payload = root.optJSONArray("payload") ?: return emptyList()
        val nowSec = System.currentTimeMillis() / 1000L
        val results = mutableListOf<AirportCameraFeed>()

        for (i in 0 until payload.length()) {
            val obj = payload.optJSONObject(i) ?: continue
            val siteId = obj.optInt("siteId", -1).takeIf { it > 0 } ?: continue
            val active = obj.optBoolean("active", true)
            val inService = obj.optBoolean("inService", true)
            val siteName = obj.optString("siteName", "").trim()
            if (siteName.isEmpty()) continue

            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue

            val faaId = obj.optString("siteIdentifier", "").trim().uppercase()
            val icao = obj.optString("icao", "").trim().uppercase().ifEmpty { faaId }
            val state = obj.optString("state", "").trim()
            val countryCode = obj.optString("country", "United States").trim().ifEmpty { "United States" }
            val countryLabel = when (countryCode.uppercase()) {
                "US", "USA" -> "United States"
                "CA", "CAN" -> "Canada"
                else -> countryCode
            }
            val cityLabel = if (state.isNotEmpty()) "$siteName, $state" else siteName

            val zone = when {
                i % 3 == 0 -> CameraViewZone.RUNWAY
                i % 3 == 1 -> CameraViewZone.TAKEOFF
                else -> CameraViewZone.LANDING
            }

            val isOp = active && inService
            results += AirportCameraFeed(
                id = "faa_site_$siteId",
                airportName = "$siteName Aviation Field",
                iataCode = faaId.take(4),
                icaoCode = icao.take(4),
                city = cityLabel,
                country = countryLabel,
                latitude = lat,
                longitude = lon,
                cameraTitle = "FAA WeatherCam • $siteName",
                cameraLocation = "Public Runway & Approach Sector",
                viewZone = zone,
                streamFormat = StreamFormat.PUBLIC_WEATHERCAM_FEED,
                streamUrl = null,
                snapshotImageUrl = null,
                officialPortalUrl = "https://weathercams.faa.gov/map/-150.0,61.0,5/site/$siteId",
                attribution = "FAA Aviation Weather Camera Program",
                status = if (isOp) CameraStreamStatus.OPERATIONAL else CameraStreamStatus.OFFLINE,
                statusNote = if (isOp) {
                    "Public FAA WeatherCam directory active • Tap to load live runway angles"
                } else {
                    "FAA site marked inactive or out of service"
                },
                faaSiteId = siteId,
                lastVerifiedEpochSec = nowSec
            )

            if (results.size >= limit) break
        }
        return results
    }

    fun parseFaaSiteSummaryFrames(rawJson: String): List<CameraAngleFrame> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val payload = root.optJSONObject("payload") ?: root
        val nowSec = System.currentTimeMillis() / 1000L

        val candidateArrays = listOfNotNull(
            payload.optJSONArray("cameras"),
            payload.optJSONArray("directions"),
            payload.optJSONArray("cameraDirections"),
            root.optJSONArray("cameras")
        )

        val frames = mutableListOf<CameraAngleFrame>()
        for (arr in candidateArrays) {
            extractFramesFromArray(arr, nowSec, frames)
        }

        // Also handle payload object keyed by camera directions
        if (frames.isEmpty()) {
            val keys = payload.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val child = payload.optJSONObject(key) ?: continue
                val img = resolveHttpsImageUri(child) ?: continue
                val label = child.optString("direction", "").ifBlank {
                    child.optString("cameraDirection", key)
                }
                frames += CameraAngleFrame(
                    directionLabel = label.ifBlank { "Runway View" },
                    imageUrl = img,
                    capturedAtEpochSec = nowSec
                )
            }
        }

        return frames.distinctBy { it.imageUrl }
    }

    private fun extractFramesFromArray(
        arr: JSONArray,
        nowSec: Long,
        out: MutableList<CameraAngleFrame>
    ) {
        for (i in 0 until arr.length()) {
            val cam = arr.optJSONObject(i) ?: continue
            val img = resolveHttpsImageUri(cam) ?: continue
            val dir = cam.optString("direction", "")
                .ifBlank { cam.optString("cameraDirection", "") }
                .ifBlank { cam.optString("cameraName", "") }
                .ifBlank { "Angle ${i + 1}" }
            val ts = cam.optLong("timestamp", 0L).let { if (it > 1_000_000_000L) it else nowSec }
            out += CameraAngleFrame(
                directionLabel = dir,
                imageUrl = img,
                capturedAtEpochSec = ts
            )
        }
    }

    private fun resolveHttpsImageUri(obj: JSONObject): String? {
        val raw = obj.optString("imageUri", "")
            .ifBlank { obj.optString("currentImageUri", "") }
            .ifBlank { obj.optString("fullResUri", "") }
            .ifBlank { obj.optString("thumbnailUri", "") }
            .ifBlank { obj.optString("uri", "") }
            .trim()
        if (raw.isEmpty()) return null
        return when {
            raw.startsWith("https://", ignoreCase = true) -> raw
            raw.startsWith("//") -> "https:$raw"
            raw.startsWith("/") -> "https://weathercams.faa.gov$raw"
            else -> null
        }
    }
}
