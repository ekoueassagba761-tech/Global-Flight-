package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.authSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "global_flight_auth_session"
)

interface AuthSessionStore {
    suspend fun recordSession(uid: String, issuedAtEpochSec: Long)
    suspend fun getSessionIssuedAt(uid: String): Long?
    suspend fun clearSession()
    suspend fun markOnboardingCompleted(uid: String)
    suspend fun isOnboardingCompleted(uid: String): Boolean

    companion object {
        const val DEFAULT_MAX_SESSION_AGE_SEC: Long = 12L * 3600L // 12 hours
    }
}

class DataStoreAuthSessionStore(private val context: Context) : AuthSessionStore {
    private object Keys {
        val SESSION_UID = stringPreferencesKey("session_uid")
        val ISSUED_AT_SEC = longPreferencesKey("session_issued_at_sec")
        fun onboardingCompletedKey(uid: String) = booleanPreferencesKey("onboarding_done_$uid")
    }

    override suspend fun recordSession(uid: String, issuedAtEpochSec: Long) {
        context.authSessionDataStore.edit { prefs ->
            prefs[Keys.SESSION_UID] = uid
            prefs[Keys.ISSUED_AT_SEC] = issuedAtEpochSec
        }
    }

    override suspend fun getSessionIssuedAt(uid: String): Long? {
        val prefs = context.authSessionDataStore.data.first()
        val storedUid = prefs[Keys.SESSION_UID]
        return if (storedUid == uid) prefs[Keys.ISSUED_AT_SEC] else null
    }

    override suspend fun clearSession() {
        context.authSessionDataStore.edit { prefs ->
            prefs.remove(Keys.SESSION_UID)
            prefs.remove(Keys.ISSUED_AT_SEC)
        }
    }

    override suspend fun markOnboardingCompleted(uid: String) {
        context.authSessionDataStore.edit { prefs ->
            prefs[Keys.onboardingCompletedKey(uid)] = true
        }
    }

    override suspend fun isOnboardingCompleted(uid: String): Boolean {
        val prefs = context.authSessionDataStore.data.first()
        return prefs[Keys.onboardingCompletedKey(uid)] == true
    }
}

class InMemoryAuthSessionStore : AuthSessionStore {
    private var storedUid: String? = null
    private var issuedAtSec: Long? = null
    private val completedUids = mutableSetOf<String>()

    override suspend fun recordSession(uid: String, issuedAtEpochSec: Long) {
        storedUid = uid
        issuedAtSec = issuedAtEpochSec
    }

    override suspend fun getSessionIssuedAt(uid: String): Long? =
        if (storedUid == uid) issuedAtSec else null

    override suspend fun clearSession() {
        storedUid = null
        issuedAtSec = null
    }

    override suspend fun markOnboardingCompleted(uid: String) {
        completedUids += uid
    }

    override suspend fun isOnboardingCompleted(uid: String): Boolean = uid in completedUids
}
