package com.flames.flamecast.data

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class MusicRepository(private val servers: ServerRepository) {

    var apiCache: Pair<ServerProfile, SubsonicApi>? = null

    fun api(profile: ServerProfile): SubsonicApi {
        apiCache?.let { (p, a) -> if (p == profile) return a }
        val client = OkHttpClient.Builder()
            .addInterceptor(SubsonicAuthInterceptor(profile.username, profile.password))
            .connectTimeout(10, TimeUnit.SECONDS)
            .build()
        val retrofit = Retrofit.Builder()
            .baseUrl(if (profile.baseUrl.endsWith("/")) profile.baseUrl else profile.baseUrl + "/")
            .client(client)
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
        val api = retrofit.create(SubsonicApi::class.java)
        apiCache = profile to api
        return api
    }

    /** Authenticated cover URL for Coil. Token lives in the interceptor, so we append manually. */
    fun coverUrl(profile: ServerProfile, coverArtId: String?): String? =
        servers.coverUrl(profile, coverArtId)?.let {
            // TODO: swap to authenticated interceptor variant when we add user-agent token to image loader
            it
        }
}
