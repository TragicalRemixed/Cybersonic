// MusicRepository.kt — v0.1.1
// v0.0.1: clean repaste
// v0.1.1: fix — point Retrofit at the Subsonic API /rest/ prefix (was hitting web UI, got HTML instead of JSON)
package com.flames.flamecast.data

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class MusicRepository(private val servers: ServerRepository) {

    private var apiCache: Pair<ServerProfile, SubsonicApi>? = null

    fun api(profile: ServerProfile): SubsonicApi {
        apiCache?.let { (p, a) -> if (p == profile) return a }
        val client = OkHttpClient.Builder()
            .addInterceptor(SubsonicAuthInterceptor(profile.username, profile.password))
            .connectTimeout(10, TimeUnit.SECONDS)
            .build()

        // Normalize the user-facing URL, then append the Subsonic API prefix.
        // User enters: http://100.89.27.98:4533
        // Retrofit calls: http://100.89.27.98:4533/rest/ping.view?...
        var base = profile.baseUrl.trim().removeSuffix("/")
        base = "$base/rest/"

        val retrofit = Retrofit.Builder()
            .baseUrl(base)
            .client(client)
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
        val api = retrofit.create(SubsonicApi::class.java)
        apiCache = profile to api
        return api
    }

    /** Authenticated cover URL for Coil. Token lives in the interceptor, so we append manually. */
    fun coverUrl(profile: ServerProfile, coverArtId: String?): String? =
        servers.coverUrl(profile, coverArtId)
}
