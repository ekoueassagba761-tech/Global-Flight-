package com.example.data.model

import java.net.URI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class LiveNavigationSection {
    AIRPORT_LIVE,
    TAKEOFF_LIVE,
    LANDING_LIVE,
    CAMERA_MAP,
    FLIGHT_RADAR
}

enum class CameraViewZone {
    RUNWAY,
    TAKEOFF,
    LANDING,
    TERMINAL,
    PARKING_APRON
}

enum class StreamFormat(val displayName: String) {
    HLS("HLS (.m3u8)"),
    MP4_DASH("HTTPS Stream"),
    PUBLIC_WEATHERCAM_FEED("FAA Public WeatherCam"),
    OFFICIAL_WEB_PORTAL("Official Airport Portal")
}

enum class CameraStreamStatus {
    OPERATIONAL,
    EXTERNAL_CONFIG_REQUIRED,
    OFFLINE,
    VERIFYING
}

enum class ContentFreshness {
    LIVE,
    DELAYED,
    RECORDED,
    UNAVAILABLE
}

enum class LiveDirectoryStatusFilter {
    ALL,
    OPERATIONAL,
    EXTERNAL_CONFIG,
    OFFLINE
}

data class CameraAngleFrame(
    val directionLabel: String,
    val imageUrl: String,
    val capturedAtEpochSec: Long? = null
)

data class FlightCameraRelation(
    val camera: AirportCameraFeed,
    val distanceNm: Double,
    val relationLabel: String,
    val isVerifiedFilmingFlight: Boolean = false
)

data class AirportCameraFeed(
    val id: String,
    val airportName: String,
    val iataCode: String,
    val icaoCode: String,
    val city: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val cameraTitle: String,
    val cameraLocation: String,
    val viewZone: CameraViewZone,
    val streamFormat: StreamFormat,
    val streamUrl: String? = null,
    val snapshotImageUrl: String? = null,
    val angleFrames: List<CameraAngleFrame> = emptyList(),
    val officialPortalUrl: String,
    val attribution: String,
    val status: CameraStreamStatus,
    val statusNote: String,
    val faaSiteId: Int? = null,
    val lastVerifiedEpochSec: Long? = null,
    val isUserConfigured: Boolean = false,
    val isRecordedArchive: Boolean = false
) {
    val displayAirportBadge: String
        get() = listOf(iataCode, icaoCode).filter { it.isNotBlank() }.joinToString(" / ")

    val contentFreshness: ContentFreshness
        get() = when {
            status == CameraStreamStatus.OFFLINE || status == CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED -> {
                ContentFreshness.UNAVAILABLE
            }
            streamFormat == StreamFormat.PUBLIC_WEATHERCAM_FEED -> ContentFreshness.DELAYED
            isRecordedArchive || (streamUrl?.contains(".mp4", ignoreCase = true) == true) -> {
                ContentFreshness.RECORDED
            }
            status == CameraStreamStatus.OPERATIONAL && !streamUrl.isNullOrBlank() -> ContentFreshness.LIVE
            else -> ContentFreshness.UNAVAILABLE
        }

    fun matchesSearch(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return airportName.lowercase().contains(q) ||
            iataCode.lowercase().contains(q) ||
            icaoCode.lowercase().contains(q) ||
            city.lowercase().contains(q) ||
            country.lowercase().contains(q) ||
            cameraTitle.lowercase().contains(q) ||
            cameraLocation.lowercase().contains(q)
    }

    fun matchesSection(section: LiveNavigationSection): Boolean = when (section) {
        LiveNavigationSection.AIRPORT_LIVE -> true
        LiveNavigationSection.TAKEOFF_LIVE -> {
            (viewZone == CameraViewZone.TAKEOFF || viewZone == CameraViewZone.RUNWAY) &&
                status == CameraStreamStatus.OPERATIONAL
        }
        LiveNavigationSection.LANDING_LIVE -> {
            viewZone == CameraViewZone.LANDING || viewZone == CameraViewZone.RUNWAY
        }
        LiveNavigationSection.CAMERA_MAP -> true
        LiveNavigationSection.FLIGHT_RADAR -> true
    }

    fun matchesStatusFilter(filter: LiveDirectoryStatusFilter): Boolean = when (filter) {
        LiveDirectoryStatusFilter.ALL -> true
        LiveDirectoryStatusFilter.OPERATIONAL -> status == CameraStreamStatus.OPERATIONAL
        LiveDirectoryStatusFilter.EXTERNAL_CONFIG -> status == CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED
        LiveDirectoryStatusFilter.OFFLINE -> status == CameraStreamStatus.OFFLINE
    }

    fun distanceNmTo(refLat: Double, refLon: Double): Double {
        val earthRadiusNm = 3440.065
        val dLat = Math.toRadians(latitude - refLat)
        val dLon = Math.toRadians(longitude - refLon)
        val rLat1 = Math.toRadians(refLat)
        val rLat2 = Math.toRadians(latitude)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusNm * c
    }

    fun bearingDegFrom(refLat: Double, refLon: Double): Int {
        val rLat1 = Math.toRadians(refLat)
        val rLat2 = Math.toRadians(latitude)
        val dLon = Math.toRadians(longitude - refLon)
        val y = sin(dLon) * cos(rLat2)
        val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLon)
        return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).roundToInt() % 360
    }

    fun formatLastVerified(nowEpochSec: Long = System.currentTimeMillis() / 1000L): String {
        val ts = lastVerifiedEpochSec ?: return "Not verified yet"
        val diff = (nowEpochSec - ts).coerceAtLeast(0L)
        return when {
            diff < 60L -> "Verified just now"
            diff < 3600L -> "Verified ${diff / 60L}m ago"
            diff < 86_400L -> "Verified ${diff / 3600L}h ago"
            else -> "Verified ${diff / 86_400L}d ago"
        }
    }
}

/**
 * Validates user-supplied authorized stream URLs.
 * Rejects insecure cleartext URLs, embedded credentials, and sensitive key query parameters.
 */
fun validateAuthorizedStreamUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || !trimmed.startsWith("https://", ignoreCase = true)) {
        return null
    }
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val host = uri.host?.trim().orEmpty()
    if (host.isEmpty() || !uri.userInfo.isNullOrBlank()) {
        return null
    }
    val lowerQuery = uri.rawQuery?.lowercase().orEmpty()
    val forbiddenCredentialKeys = listOf(
        "password=",
        "passwd=",
        "secret=",
        "client_secret=",
        "api_key=",
        "apikey=",
        "private_key=",
        "access_secret=",
        "bearer="
    )
    if (forbiddenCredentialKeys.any { lowerQuery.contains(it) }) {
        return null
    }
    return trimmed
}
