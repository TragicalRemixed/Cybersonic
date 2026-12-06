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
