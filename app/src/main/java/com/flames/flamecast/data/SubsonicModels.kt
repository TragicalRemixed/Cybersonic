// SubsonicModels.kt — v0.1.3
// v0.1.2: Album gets nested song list
// v0.1.3: Artist gets artistImageUrl (Navidrome/OpenSubsonic extension — server-scraped artist PNGs)
package com.flames.flamecast.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SubsonicResponse(
    @SerialName("subsonic-response") val body: Body,
) {
    @Serializable
    data class Body(
        val status: String = "failed",
        val version: String? = null,
        val error: Error? = null,
        val artists: ArtistsResult? = null,
        val album: Album? = null,
        @SerialName("albumList2") val albums: AlbumsList? = null,
        val searchResult3: SearchResult3? = null,
        val playlists: PlaylistsWrapper? = null,
        val playlist: PlaylistWithEntries? = null,
    ) {
        @Serializable
        data class Error(val code: Int, val message: String)
        @Serializable
        data class ArtistsResult(val index: List<ArtistIndex> = emptyList())
        @Serializable
        data class ArtistIndex(val name: String, val artist: List<Artist> = emptyList())
        @Serializable
        data class AlbumsList(val album: List<Album> = emptyList())
        @Serializable
        data class SearchResult3(
            val artist: List<Artist> = emptyList(),
            val album: List<Album> = emptyList(),
            val song: List<Song> = emptyList(),
        )
        @Serializable
        data class PlaylistsWrapper(val playlist: List<Playlist> = emptyList())
        @Serializable
        data class PlaylistWithEntries(
            val id: String,
            val name: String,
            val songCount: Int = 0,
            val entry: List<Song> = emptyList(),
        )
    }
}

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val songCount: Int = 0,
    val duration: Int = 0,
    val owner: String? = null,
    val public: Boolean? = null,
)

@Serializable
data class Artist(
    val id: String,
    val name: String,
    val albumCount: Int = 0,
    val coverArt: String? = null,
    @SerialName("artistImageUrl") val imageUrl: String? = null,
)

@Serializable
data class Album(
    val id: String,
    val name: String,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int = 0,
    val year: Int? = null,
    val duration: Int = 0,
    val song: List<Song> = emptyList(),
)

@Serializable
data class Song(
    val id: String,
    val parent: String? = null,
    val title: String,
    val album: String? = null,
    val artist: String? = null,
    val track: Int? = null,
    val year: Int? = null,
    val coverArt: String? = null,
    val duration: Int = 0,
    val contentType: String? = null,
)
