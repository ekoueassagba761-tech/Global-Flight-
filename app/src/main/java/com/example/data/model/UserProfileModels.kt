package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AviationRole(val rawValue: String) {
    SPOTTER("SPOTTER"),
    STUDENT_PILOT("STUDENT_PILOT"),
    COMMERCIAL_PILOT("COMMERCIAL_PILOT"),
    ATC_CONTROLLER("ATC_CONTROLLER"),
    DISPATCHER("DISPATCHER");

    companion object {
        fun fromRaw(raw: String?): AviationRole =
            entries.firstOrNull { it.name == raw } ?: SPOTTER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val phoneNumber: String = "",
    val accountRole: String = "USER",
    val callsign: String = "",
    val role: String = AviationRole.SPOTTER.name,
    val homeAirport: String = "",
    val preferredHubId: String = AirspaceHub.GLOBAL.id,
    val bio: String = "",
    val preferredUnitSystem: String = UnitSystem.AVIATION.name,
    val spotterLogCount: Int = 0,
    @ServerTimestamp val termsAcceptedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val parsedRole: AviationRole
        get() = AviationRole.fromRaw(role)

    @get:Exclude
    val parsedHub: AirspaceHub
        get() = AirspaceHub.entries.firstOrNull { it.id == preferredHubId } ?: AirspaceHub.GLOBAL

    @get:Exclude
    val parsedUnitSystem: UnitSystem
        get() = UnitSystem.entries.firstOrNull { it.name == preferredUnitSystem } ?: UnitSystem.AVIATION
}

data class UserProfileDraft(
    val displayName: String,
    val callsign: String,
    val role: AviationRole,
    val homeAirport: String,
    val preferredHubId: String,
    val bio: String,
    val preferredUnitSystem: UnitSystem
) {
    fun normalized(): UserProfileDraft {
        val cleanName = displayName.trim().take(ProfileBounds.MAX_DISPLAY_NAME)
        val cleanCallsign = callsign.trim().uppercase().take(ProfileBounds.MAX_CALLSIGN)
        val cleanAirport = homeAirport.trim().uppercase().take(ProfileBounds.MAX_HOME_AIRPORT)
        val cleanHub = AirspaceHub.entries.firstOrNull { it.id == preferredHubId }?.id
            ?: AirspaceHub.GLOBAL.id
        val cleanBio = bio.trim().take(ProfileBounds.MAX_BIO)
        return copy(
            displayName = cleanName,
            callsign = cleanCallsign,
            homeAirport = cleanAirport,
            preferredHubId = cleanHub,
            bio = cleanBio
        )
    }

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "displayName" to displayName,
        "callsign" to callsign,
        "role" to role.name,
        "homeAirport" to homeAirport,
        "preferredHubId" to preferredHubId,
        "bio" to bio,
        "preferredUnitSystem" to preferredUnitSystem.name,
        "spotterLogCount" to 0,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toRegistrationCreateMap(
        uid: String,
        username: String,
        phoneNumber: String
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "displayName" to displayName,
        "username" to AuthValidationRules.normalizeUsername(username),
        "phoneNumber" to phoneNumber.trim(),
        "accountRole" to "USER",
        "callsign" to callsign,
        "role" to role.name,
        "homeAirport" to homeAirport,
        "preferredHubId" to preferredHubId,
        "bio" to bio,
        "preferredUnitSystem" to preferredUnitSystem.name,
        "spotterLogCount" to 0,
        "termsAcceptedAt" to FieldValue.serverTimestamp(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "displayName" to displayName,
        "callsign" to callsign,
        "role" to role.name,
        "homeAirport" to homeAirport,
        "preferredHubId" to preferredHubId,
        "bio" to bio,
        "preferredUnitSystem" to preferredUnitSystem.name,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toOnboardingCompletionUpdateMap(
        username: String,
        phoneNumber: String
    ): Map<String, Any> = mapOf(
        "displayName" to displayName,
        "username" to AuthValidationRules.normalizeUsername(username),
        "phoneNumber" to phoneNumber.trim(),
        "accountRole" to "USER",
        "callsign" to callsign,
        "role" to role.name,
        "homeAirport" to homeAirport,
        "preferredHubId" to preferredHubId,
        "bio" to bio,
        "preferredUnitSystem" to preferredUnitSystem.name,
        "termsAcceptedAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class SpotterLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "",
    val aircraftType: String = "",
    val airportIcao: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SpotterLogPage(
    val entries: List<SpotterLogEntry> = emptyList(),
    val lastVisibleSnapshot: DocumentSnapshot? = null,
    val hasMore: Boolean = false
)

data class SpotterLogDraft(
    val callsign: String,
    val aircraftType: String,
    val airportIcao: String,
    val notes: String
) {
    fun normalized(): SpotterLogDraft = copy(
        callsign = callsign.trim().uppercase().take(ProfileBounds.MAX_LOG_CALLSIGN),
        aircraftType = aircraftType.trim().uppercase().take(ProfileBounds.MAX_LOG_AIRCRAFT_TYPE),
        airportIcao = airportIcao.trim().uppercase().take(ProfileBounds.MAX_HOME_AIRPORT),
        notes = notes.trim().take(ProfileBounds.MAX_LOG_NOTES)
    )

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "callsign" to callsign,
        "aircraftType" to aircraftType,
        "airportIcao" to airportIcao,
        "notes" to notes,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

object ProfileBounds {
    const val MIN_DISPLAY_NAME = 1
    const val MAX_DISPLAY_NAME = 60
    const val MIN_CALLSIGN = 2
    const val MAX_CALLSIGN = 20
    const val MAX_HOME_AIRPORT = 8
    const val MAX_BIO = 240
    const val MIN_LOG_CALLSIGN = 1
    const val MAX_LOG_CALLSIGN = 16
    const val MAX_LOG_AIRCRAFT_TYPE = 24
    const val MAX_LOG_NOTES = 200
}
