package com.example.data.remote

import com.example.data.model.AircraftPhotoMetadata
import com.example.data.model.AircraftTypeLookup
import com.example.data.model.FlightState
import org.json.JSONArray
import org.json.JSONObject

object FlightParsers {

    fun parseOpenSkyStates(jsonString: String): List<FlightState> {
        val root = JSONObject(jsonString)
        val statesArray = root.optJSONArray("states") ?: return emptyList()
        val result = ArrayList<FlightState>(statesArray.length())

        for (i in 0 until statesArray.length()) {
            val row = statesArray.optJSONArray(i) ?: continue
            val lon = row.optDoubleOrNull(5) ?: continue
            val lat = row.optDoubleOrNull(6) ?: continue
            if (lat !in -85.0..85.0 || lon !in -180.0..180.0) continue

            val icao24 = row.optString(0, "").trim().lowercase()
            if (icao24.isEmpty()) continue

            val callsign = row.optNullableString(1)?.trim().orEmpty()
            val country = row.optNullableString(2)?.trim().orEmpty()
                .ifEmpty { IcaoCountryLookup.fromHexOrReg(icao24, null) }
            val lastContact = row.optLong(4, System.currentTimeMillis() / 1000L)
            val baroAlt = row.optDoubleOrNull(7)
            val onGround = row.optBoolean(8, false)
            val velocity = row.optDoubleOrNull(9)
            val trueTrack = row.optDoubleOrNull(10)?.toFloat()
            val verticalRate = row.optDoubleOrNull(11)
            val geoAlt = row.optDoubleOrNull(13)
            val squawk = row.optNullableString(14)?.trim()

            result.add(
                FlightState(
                    icao24 = icao24,
                    callsign = callsign,
                    originCountry = country,
                    latitude = lat,
                    longitude = lon,
                    altitudeMeters = baroAlt ?: geoAlt,
                    velocityMps = velocity,
                    trueTrackDeg = trueTrack,
                    verticalRateMps = verticalRate,
                    onGround = onGround,
                    squawk = squawk,
                    sourceLabel = "OpenSky",
                    lastContactEpochSec = lastContact
                )
            )
        }
        return result
    }

    fun parseAdsbLolAircraft(jsonString: String, forceMilitary: Boolean = false): List<FlightState> {
        val root = JSONObject(jsonString)
        val nowEpoch = root.optDouble("now", (System.currentTimeMillis() / 1000.0)).toLong()
        val acArray = root.optJSONArray("ac") ?: return emptyList()
        val result = ArrayList<FlightState>(acArray.length())

        for (i in 0 until acArray.length()) {
            val obj = acArray.optJSONObject(i) ?: continue
            val lat = obj.optDoubleOrNull("lat") ?: continue
            val lon = obj.optDoubleOrNull("lon") ?: continue
            if (lat !in -85.0..85.0 || lon !in -180.0..180.0) continue

            val hex = obj.optString("hex", "").trim().lowercase()
            if (hex.isEmpty()) continue

            val flight = obj.optString("flight", "").trim()
            val reg = obj.optNullableString("r")?.trim()
            val typeCode = obj.optNullableString("t")?.trim()?.uppercase()
            val modelName = AircraftTypeLookup.resolveModel(typeCode)

            // alt_baro can be "ground" or a numeric altitude in feet
            val rawAltBaro = obj.opt("alt_baro")
            var onGround = false
            var altMeters: Double? = null
            when (rawAltBaro) {
                is Number -> altMeters = rawAltBaro.toDouble() * 0.3048
                is String -> {
                    if (rawAltBaro.equals("ground", ignoreCase = true)) {
                        onGround = true
                        altMeters = 0.0
                    } else {
                        rawAltBaro.toDoubleOrNull()?.let { altMeters = it * 0.3048 }
                    }
                }
            }
            if (altMeters == null) {
                obj.optDoubleOrNull("alt_geom")?.let { altMeters = it * 0.3048 }
            }

            val gsKnots = obj.optDoubleOrNull("gs")
            val velocityMps = gsKnots?.let { it * 0.514444 }
            val track = obj.optDoubleOrNull("track")?.toFloat()
            val baroRateFpm = obj.optDoubleOrNull("baro_rate") ?: obj.optDoubleOrNull("geom_rate")
            val verticalRateMps = baroRateFpm?.let { it * 0.00508 }
            val squawk = obj.optNullableString("squawk")?.trim()
            val emergency = obj.optNullableString("emergency")?.trim()
            val dbFlags = obj.optInt("dbFlags", 0)
            val isMil = forceMilitary || (dbFlags and 1) == 1
            val seenPosSec = obj.optDouble("seen_pos", 0.0).toLong()

            result.add(
                FlightState(
                    icao24 = hex,
                    callsign = flight,
                    originCountry = IcaoCountryLookup.fromHexOrReg(hex, reg),
                    latitude = lat,
                    longitude = lon,
                    altitudeMeters = altMeters,
                    velocityMps = velocityMps,
                    trueTrackDeg = track,
                    verticalRateMps = verticalRateMps,
                    onGround = onGround,
                    squawk = squawk,
                    registration = reg,
                    aircraftTypeCode = typeCode,
                    aircraftModelName = modelName,
                    isMilitary = isMil,
                    emergencyStatus = emergency,
                    sourceLabel = "ADSB.lol",
                    lastContactEpochSec = (nowEpoch - seenPosSec).coerceAtLeast(0L)
                )
            )
        }
        return result
    }

    fun parsePlanespottersPhotosJson(jsonString: String): AircraftPhotoMetadata? {
        if (jsonString.isBlank()) return null
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return null
        val photos = root.optJSONArray("photos") ?: return null
        for (i in 0 until photos.length()) {
            val item = photos.optJSONObject(i) ?: continue
            val thumb = item.optJSONObject("thumbnail")?.optNullableString("src")?.let(::sanitizeHttpsImageUrl)
            val thumbLarge = item.optJSONObject("thumbnail_large")?.optNullableString("src")?.let(::sanitizeHttpsImageUrl)
            val selectedThumb = thumb ?: thumbLarge ?: continue
            val selectedLarge = thumbLarge ?: selectedThumb
            val link = item.optNullableString("link")?.let(::sanitizeHttpsImageUrl)
                ?: "https://www.planespotters.net/"
            val photographer = item.optNullableString("photographer")?.trim().orEmpty()
                .ifEmpty { "Planespotters.net contributor" }
            val photoId = item.optNullableString("id") ?: i.toString()

            return AircraftPhotoMetadata(
                photoId = photoId,
                thumbnailUrl = selectedThumb,
                largeThumbnailUrl = selectedLarge,
                sourceLinkUrl = link,
                photographer = photographer,
                sourceName = "Planespotters.net"
            )
        }
        return null
    }

    private fun sanitizeHttpsImageUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        if (trimmed.any { it.isWhitespace() }) return null
        return trimmed
    }

    private fun JSONArray.optDoubleOrNull(index: Int): Double? {
        if (isNull(index)) return null
        val value = opt(index) ?: return null
        return (value as? Number)?.toDouble()?.takeIf { !it.isNaN() && !it.isInfinite() }
    }

    private fun JSONArray.optNullableString(index: Int): String? {
        if (isNull(index)) return null
        return optString(index, null)
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key) ?: return null
        return (value as? Number)?.toDouble()?.takeIf { !it.isNaN() && !it.isInfinite() }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val s = optString(key, "")
        return s.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }
}

object IcaoCountryLookup {
    fun fromHexOrReg(hex: String, reg: String?): String {
        val r = reg?.uppercase().orEmpty()
        when {
            r.startsWith("F-") -> return "France"
            r.startsWith("G-") -> return "United Kingdom"
            r.startsWith("D-") -> return "Germany"
            r.startsWith("N") && r.length >= 2 && r[1].isDigit() -> return "United States"
            r.startsWith("C-") -> return "Canada"
            r.startsWith("CN-") -> return "Morocco"
            r.startsWith("A6-") -> return "UAE"
            r.startsWith("A7-") -> return "Qatar"
            r.startsWith("HZ-") -> return "Saudi Arabia"
            r.startsWith("JA") -> return "Japan"
            r.startsWith("HL") -> return "South Korea"
            r.startsWith("TC-") -> return "Turkey"
            r.startsWith("PH-") -> return "Netherlands"
            r.startsWith("HB-") -> return "Switzerland"
            r.startsWith("EC-") -> return "Spain"
            r.startsWith("I-") -> return "Italy"
            r.startsWith("OE-") -> return "Austria"
            r.startsWith("OO-") -> return "Belgium"
            r.startsWith("EI-") -> return "Ireland"
            r.startsWith("VH-") -> return "Australia"
            r.startsWith("9V-") -> return "Singapore"
            r.startsWith("VT-") -> return "India"
            r.startsWith("B-") -> return "China / Taiwan"
            r.startsWith("PR-") || r.startsWith("PT-") || r.startsWith("PP-") -> return "Brazil"
            r.startsWith("7T-") -> return "Algeria"
            r.startsWith("TS-") -> return "Tunisia"
            r.startsWith("SU-") -> return "Egypt"
        }

        val h = hex.lowercase().removePrefix("~")
        val value = h.toLongOrNull(16) ?: return "International"
        return when (value) {
            in 0xA00000L..0xAFFFFFL -> "United States"
            in 0x400000L..0x43FFFFL -> "United Kingdom"
            in 0x380000L..0x3BFFFFL -> "France"
            in 0x3C0000L..0x3FFFFFL -> "Germany"
            in 0x340000L..0x37FFFFL -> "Spain"
            in 0x300000L..0x33FFFFL -> "Italy"
            in 0x480000L..0x487FFFL -> "Netherlands"
            in 0x4B0000L..0x4B7FFFL -> "Switzerland"
            in 0x4B8000L..0x4BFFFFL -> "Turkey"
            in 0x896000L..0x896FFFL -> "UAE"
            in 0x06A000L..0x06AFFFL -> "Qatar"
            in 0x710000L..0x717FFFL -> "Saudi Arabia"
            in 0x840000L..0x87FFFFL -> "Japan"
            in 0x718000L..0x71FFFFL -> "South Korea"
            in 0x780000L..0x7BFFFFL -> "China"
            in 0xC00000L..0xC3FFFFL -> "Canada"
            in 0x7C0000L..0x7FFFFFL -> "Australia"
            in 0x020000L..0x027FFFL -> "Morocco"
            in 0x0A0000L..0x0A7FFFL -> "Algeria"
            in 0x028000L..0x02FFFFL -> "Tunisia"
            in 0x010000L..0x017FFFL -> "Egypt"
            in 0x800000L..0x83FFFFL -> "India"
            in 0xE40000L..0xE7FFFFL -> "Brazil"
            else -> "International"
        }
    }
}
