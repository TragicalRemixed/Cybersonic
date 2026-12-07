// ServerProfile.kt — v0.1.1
// v0.0.1: fix KEY_ACTIVE type (intPreferencesKey)
// v0.1.1: fix crash on Save — ServerProfile now @Serializable (was missing annotation + plugin)
package com.flames.flamecast.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore("servers")

@Serializable
data class ServerProfile(
    val name: String,
    val baseUrl: String,     // e.g. "http://192.168.1.50:4533"
    val username: String,
    val password: String,
)

data class ServersState(
    val profiles: List<ServerProfile>,
    val activeIndex: Int,
) {
    val active: ServerProfile? get() = profiles.getOrNull(activeIndex)
}

class ServerRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val KEY_PROFILES = stringPreferencesKey("profiles_json")
    private val KEY_ACTIVE = intPreferencesKey("active_index")

    val state: Flow<ServersState> = context.dataStore.data.map { prefs ->
        val profiles = prefs[KEY_PROFILES]
            ?.let { runCatching { json.decodeFromString<List<ServerProfile>>(it) }.getOrNull() }
            ?: emptyList()
        ServersState(profiles, prefs[KEY_ACTIVE] ?: 0)
    }

    suspend fun save(profiles: List<ServerProfile>, activeIndex: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PROFILES] = json.encodeToString(profiles)
            prefs[KEY_ACTIVE] = activeIndex
        }
    }

    /** Builds stream/cover URLs for the active profile. */
    fun streamUrl(profile: ServerProfile, songId: String): String =
        "${profile.baseUrl}/rest/stream.view?id=$songId&format=raw"

    fun coverUrl(profile: ServerProfile, coverArtId: String?): String? =
        coverArtId?.let { "${profile.baseUrl}/rest/getCoverArt.view?id=$it&size=600" }
}
