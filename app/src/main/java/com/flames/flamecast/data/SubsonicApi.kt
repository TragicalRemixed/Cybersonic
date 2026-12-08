// SubsonicApi.kt — v0.2.0
// v0.0.1: clean repaste with auth interceptor
// v0.2.0: feature — getArtistInfo2 endpoint (Last.fm biography for ArtistPage)
package com.flames.flamecast.data

import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.http.GET
import retrofit2.http.Query
import java.security.MessageDigest
import java.util.UUID

interface SubsonicApi {
    @GET("ping.view")
    suspend fun ping(): SubsonicResponse

    @GET("getArtists.view")
    suspend fun getArtists(): SubsonicResponse

    @GET("getArtist.view")
    suspend fun getArtist(@Query("id") id: String): SubsonicResponse

    @GET("getArtistInfo2.view")
    suspend fun getArtistInfo2(@Query("id") id: String): SubsonicResponse

    @GET("getAlbumList2.view")
    suspend fun getAlbumList2(
        @Query("type") type: String,
        @Query("size") size: Int = 50,
        @Query("offset") offset: Int = 0,
    ): SubsonicResponse

    @GET("getAlbum.view")
    suspend fun getAlbum(@Query("id") id: String): SubsonicResponse

    @GET("search3.view")
    suspend fun search3(
        @Query("query") query: String,
        @Query("artistCount") artistCount: Int = 10,
        @Query("albumCount") albumCount: Int = 10,
        @Query("songCount") songCount: Int = 30,
    ): SubsonicResponse

    @GET("getPlaylists.view")
    suspend fun getPlaylists(): SubsonicResponse

    @GET("getPlaylist.view")
    suspend fun getPlaylist(@Query("id") id: String): SubsonicResponse
}

/**
 * Injects auth params into every request:
 * u=<user>&t=<md5(password+salt)>&s=<salt>&v=1.16.1&c=Flamecast&f=json
 */
class SubsonicAuthInterceptor(user: String, password: String) : Interceptor {
    private val creds = AuthCreds(user, password)

    override fun intercept(chain: Interceptor.Chain): Response {
        val url = chain.request().url.newBuilder()
            .addQueryParameter("u", creds.user)
            .addQueryParameter("t", creds.token)
            .addQueryParameter("s", creds.salt)
            .addQueryParameter("v", "1.16.1")
            .addQueryParameter("c", "Flamecast")
            .addQueryParameter("f", "json")
            .build()
        return chain.proceed(chain.request().newBuilder().url(url).build())
    }

    private class AuthCreds(val user: String, password: String) {
        val salt: String = UUID.randomUUID().toString().replace("-", "").take(12)
        val token: String = md5Hex(password + salt)

        private fun md5Hex(input: String): String =
            MessageDigest.getInstance("MD5").digest(input.toByteArray())
                .joinToString("") { "%02x".format(it) }
    }
}
