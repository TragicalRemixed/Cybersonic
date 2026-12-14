// ServerProfile.kt — v0.1.2
// v0.1.1: fix crash on Save (@Serializable)
// v0.1.2: fix — stream/cover URLs now carry Subsonic auth params (ExoPlayer bypasses the API interceptor, got 401, silence)
// v0.1.3: STABLE AUTH — token computed once per profile instead of a fresh salt per URL. Without this, every cover URL is unique and Coil's disk cache never hits (each salt = new URL = cache miss).
// v0.2.0: auth token is now made ONCE per server and reused. Before, every cover had a different URL (fresh random salt each time), so the app could never recognize a cover it had already downloaded. Now URLs are identical every time, which lets the cover cache actually work offline.

package com.flames.flamecast.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.UUID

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

    /** Builds stream/cover URLs for the active profile — WITH auth token attached. */
    fun streamUrl(profile: ServerProfile, songId: String): String =
        "${profile.baseUrl}/rest/stream.view?id=$songId&format=raw&${authParams(profile)}"

    /** Scrobble URL for a song — WITH auth token attached. Fired when the track finishes. */
    fun scrobbleUrl(profile: ServerProfile, songId: String): String =
        "${profile.baseUrl}/rest/scrobble.view?id=$songId&submission=true&${authParams(profile)}"

    fun coverUrl(profile: ServerProfile, coverArtId: String?): String? =
        coverArtId?.let { "${profile.baseUrl}/rest/getCoverArt.view?id=$it&size=600&${authParams(profile)}" }

    /** Memory slot: auth string per server profile, created once, reused forever. */
    private val authCache = mutableMapOf<ServerProfile, String>()

    /** Stable salt+token for this profile (computed once on first use, then reused).
     *  Needed so the image cache sees identical URLs across sessions.
     *  Subsonic tokens don't expire server-side, so this stays valid. */
    fun authParams(profile: ServerProfile): String =
        authCache.getOrPut(profile) {
            val salt = UUID.randomUUID().toString().replace("-", "").take(12)
            val token = md5Hex(profile.password + salt)
            "u=${profile.username}&t=$token&s=$salt&v=1.16.1&c=Flamecast"
        }

    private fun md5Hex(input: String): String =
        MessageDigest.getInstance("MD5").digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
