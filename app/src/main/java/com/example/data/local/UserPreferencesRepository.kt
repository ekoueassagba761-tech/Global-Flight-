package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AirspaceHub
import com.example.data.model.TextSizePreset
import com.example.data.model.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

import org.json.JSONObject

private val Context.flightPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "global_flight_prefs"
)

data class UserPreferences(
    val unitSystem: UnitSystem = UnitSystem.AVIATION,
    val autoRefreshEnabled: Boolean = true,
    val darkThemeEnabled: Boolean = true,
    val immersiveFullscreenEnabled: Boolean = true,
    val textSizePreset: TextSizePreset = TextSizePreset.LARGE,
    val selectedHub: AirspaceHub = AirspaceHub.EUROPE,
    val customCameraStreams: Map<String, String> = emptyMap(),
    val customRadioStreams: Map<String, String> = emptyMap()
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val AUTO_REFRESH = booleanPreferencesKey("auto_refresh")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val IMMERSIVE_FULLSCREEN = booleanPreferencesKey("immersive_fullscreen")
        val TEXT_SIZE_PRESET = stringPreferencesKey("text_size_preset")
        val SELECTED_HUB = stringPreferencesKey("selected_hub")
        val CUSTOM_CAMERA_STREAMS = stringPreferencesKey("custom_camera_streams")
        val CUSTOM_RADIO_STREAMS = stringPreferencesKey("custom_radio_streams")
    }

    val preferencesFlow: Flow<UserPreferences> = context.flightPrefsDataStore.data.map { prefs ->
        val units = when (prefs[Keys.UNIT_SYSTEM]) {
            UnitSystem.METRIC.name -> UnitSystem.METRIC
            else -> UnitSystem.AVIATION
        }
        val textSizePreset = when (prefs[Keys.TEXT_SIZE_PRESET]) {
            TextSizePreset.STANDARD.name -> TextSizePreset.STANDARD
            TextSizePreset.EXTRA_LARGE.name -> TextSizePreset.EXTRA_LARGE
            else -> TextSizePreset.LARGE
        }
        val hubId = prefs[Keys.SELECTED_HUB] ?: AirspaceHub.EUROPE.id
        val hub = AirspaceHub.entries.firstOrNull { it.id == hubId } ?: AirspaceHub.EUROPE
        val customStreams = parseStreamsJson(prefs[Keys.CUSTOM_CAMERA_STREAMS])
        val customRadio = parseStreamsJson(prefs[Keys.CUSTOM_RADIO_STREAMS])
        UserPreferences(
            unitSystem = units,
            autoRefreshEnabled = prefs[Keys.AUTO_REFRESH] ?: true,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            immersiveFullscreenEnabled = prefs[Keys.IMMERSIVE_FULLSCREEN] ?: true,
            textSizePreset = textSizePreset,
            selectedHub = hub,
            customCameraStreams = customStreams,
            customRadioStreams = customRadio
        )
    }

    suspend fun setUnitSystem(units: UnitSystem) {
        context.flightPrefsDataStore.edit { it[Keys.UNIT_SYSTEM] = units.name }
    }

    suspend fun setAutoRefresh(enabled: Boolean) {
        context.flightPrefsDataStore.edit { it[Keys.AUTO_REFRESH] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.flightPrefsDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setImmersiveFullscreen(enabled: Boolean) {
        context.flightPrefsDataStore.edit { it[Keys.IMMERSIVE_FULLSCREEN] = enabled }
    }

    suspend fun setTextSizePreset(preset: TextSizePreset) {
        context.flightPrefsDataStore.edit { it[Keys.TEXT_SIZE_PRESET] = preset.name }
    }

    suspend fun setSelectedHub(hub: AirspaceHub) {
        context.flightPrefsDataStore.edit { it[Keys.SELECTED_HUB] = hub.id }
    }

    suspend fun setCustomCameraStream(cameraId: String, streamUrl: String?) {
        context.flightPrefsDataStore.edit { prefs ->
            val current = parseStreamsJson(prefs[Keys.CUSTOM_CAMERA_STREAMS]).toMutableMap()
            if (streamUrl.isNullOrBlank()) {
                current.remove(cameraId)
            } else {
                current[cameraId] = streamUrl.trim()
            }
            val json = JSONObject()
            current.forEach { (k, v) -> json.put(k, v) }
            prefs[Keys.CUSTOM_CAMERA_STREAMS] = json.toString()
        }
    }

    suspend fun setCustomRadioStream(channelId: String, streamUrl: String?) {
        context.flightPrefsDataStore.edit { prefs ->
            val current = parseStreamsJson(prefs[Keys.CUSTOM_RADIO_STREAMS]).toMutableMap()
            if (streamUrl.isNullOrBlank()) {
                current.remove(channelId)
            } else {
                current[channelId] = streamUrl.trim()
            }
            val json = JSONObject()
            current.forEach { (k, v) -> json.put(k, v) }
            prefs[Keys.CUSTOM_RADIO_STREAMS] = json.toString()
        }
    }

    private fun parseStreamsJson(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optString(key, "")
                if (value.isNotBlank()) result[key] = value
            }
            result
        }.getOrDefault(emptyMap())
    }
}
