// SubsonicModels.kt — v0.3.0
// v0.1.3: Artist gets artistImageUrl
// v0.2.0: feature — Album gets genres + releaseTypes (OpenSubsonic, fed by Picard tags); ArtistInfo2 for biography
// v0.2.1: Album gets releaseDate + created (fallbacks for album meta)
// v0.2.2: releaseDate is an object {year,month,day}, not a string (parse crash fix) — full-file clean paste
// v0.2.3: playCount added to Artist + Album (Total Plays sorting)
// v0.2.4: discNumber added to Song (disc splits on album page)
// v0.2.5: playCount added to Song (per-disc play counts on album page)
// v0.3.0: no model changes — scrobbling fires from PlaybackService via URL (response is the
//         standard subsonic-response envelope, not deserialized). Ledger reconciled.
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
        val artist: Artist? = null,
        val album: Album? = null,
        @SerialName("albumList2") val albums: AlbumsList? = null,
        val searchResult3: SearchResult3? = null,
        val playlists: PlaylistsWrapper? = null,
        val playlist: PlaylistWithEntries? = null,
        @SerialName("artistInfo2") val artistInfo: ArtistInfo2? = null,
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
data class Genre(val name: String? = null)

@Serializable
data class ReleaseDate(
    val year: Int? = null,
    val month: Int? = null,
    val day: Int? = null,
)

@Serializable
data class ArtistInfo2(
    val biography: String? = null,
    val musicBrainzId: String? = null,
    val lastFmUrl: String? = null,
    val smallImageUrl: String? = null,
    val mediumImageUrl: String? = null,
    val largeImageUrl: String? = null,
)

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
    val playCount: Long? = null,
    @SerialName("artistImageUrl") val imageUrl: String? = null,
    val album: List<Album> = emptyList(),
    val genres: List<Genre> = emptyList(),
)

@Serializable
data class Album(
    val id: String,
    val name: String,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val playCount: Long? = null,
    val songCount: Int = 0,
    val year: Int? = null,
    @SerialName("releaseDate") val releaseDate: ReleaseDate? = null,
    val created: String? = null,
    val duration: Int = 0,
    val song: List<Song> = emptyList(),
    val genres: List<Genre> = emptyList(),
    @SerialName("releaseTypes") val releaseTypes: List<String> = emptyList(),
)

@Serializable
data class Song(
    val id: String,
    val parent: String? = null,
    val title: String,
    val album: String? = null,
    val artist: String? = null,
    val track: Int? = null,
    val discNumber: Int? = null,
    val year: Int? = null,
    val coverArt: String? = null,
    val duration: Int = 0,
    val playCount: Long? = null,
    val userRating: Int? = null,     // OpenSubsonic: 0-5 stars, from the user's ratings
    val contentType: String? = null,
)
