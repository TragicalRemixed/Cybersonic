package com.flames.flamecast.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

// ---------- Row shapes (what gets saved on disk) ----------

@Entity(tableName = "artists")
data class ArtistEntity(
    @PrimaryKey val key: String,   // "server|user:artistId"
    val serverKey: String,
    val id: String,
    val name: String,
    val albumCount: Int,
    val coverArt: String? = null,
    val playCount: Long? = null,
    val imageUrl: String? = null,
)

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey val key: String,   // "server|user:albumId"
    val serverKey: String,
    val id: String,
    val name: String,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val playCount: Long? = null,
    val songCount: Int = 0,
    val year: Int? = null,
    val created: String? = null,
    val duration: Int = 0,
    val genres: String = "",        // "Rock;Pop" — semicolon-joined
    val releaseTypes: String = "",  // "Album;Live" — semicolon-joined
)

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val key: String,   // "server|user:albumId:songId" (scoped to album so re-fetching an album replaces cleanly)
    val serverKey: String,
    val albumId: String,
    val id: String,
    val parent: String? = null,
    val title: String,
    val album: String? = null,
    val artist: String? = null,
    val track: Int? = null,
    val year: Int? = null,
    val coverArt: String? = null,
    val duration: Int = 0,
    val playCount: Long? = null,
    val userRating: Int? = null,
    val contentType: String? = null,
)

@Entity(tableName = "artist_bios")
data class ArtistBioEntity(
    @PrimaryKey val key: String,   // "server|user:artistId"
    val serverKey: String,
    val artistId: String,
    val biography: String? = null,
    val lastFmUrl: String? = null,
    val musicBrainzId: String? = null,
)

/** A scrobble that couldn't reach the server (offline play). Flushed on reconnect. */
@Entity(tableName = "scrobble_queue")
data class ScrobbleQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,               // full authenticated scrobble URL
    val createdAt: Long = System.currentTimeMillis(),
)

// ---------- The librarian (functions to read/write the notebook) ----------

@Dao
interface LibraryDao {

    // Artists
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveArtists(artists: List<ArtistEntity>)

    @Query("SELECT * FROM artists WHERE serverKey = :serverKey ORDER BY name COLLATE NOCASE")
    suspend fun loadArtists(serverKey: String): List<ArtistEntity>

    @Query("DELETE FROM artists WHERE serverKey = :serverKey")
    suspend fun clearArtists(serverKey: String)

    // Albums
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAlbums(albums: List<AlbumEntity>)

    @Query("SELECT * FROM albums WHERE serverKey = :serverKey")
    suspend fun loadAlbums(serverKey: String): List<AlbumEntity>

    @Query("SELECT * FROM albums WHERE serverKey = :serverKey AND artistId = :artistId")
    suspend fun loadAlbumsByArtist(serverKey: String, artistId: String): List<AlbumEntity>

    @Query("SELECT COUNT(*) FROM albums WHERE serverKey = :serverKey")
    suspend fun countAlbums(serverKey: String): Int

    @Query("DELETE FROM albums WHERE serverKey = :serverKey")
    suspend fun clearAlbums(serverKey: String)

    // Songs (album tracklists)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSongs(songs: List<SongEntity>)

    @Query("SELECT * FROM songs WHERE serverKey = :serverKey AND albumId = :albumId ORDER BY track")
    suspend fun loadSongs(serverKey: String, albumId: String): List<SongEntity>

    @Query("DELETE FROM songs WHERE serverKey = :serverKey AND albumId = :albumId")
    suspend fun clearSongs(serverKey: String, albumId: String)

    // Artist bios
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBio(bio: ArtistBioEntity)

    @Query("SELECT * FROM artist_bios WHERE serverKey = :serverKey AND artistId = :artistId LIMIT 1")
    suspend fun loadBio(serverKey: String, artistId: String): ArtistBioEntity?

    // Scrobble queue (offline plays awaiting delivery)
    @Insert
    suspend fun enqueueScrobble(scrobble: ScrobbleQueueEntity)

    @Query("SELECT * FROM scrobble_queue ORDER BY createdAt")
    suspend fun loadScrobbles(): List<ScrobbleQueueEntity>

    @Query("DELETE FROM scrobble_queue WHERE id = :id")
    suspend fun deleteScrobble(id: Long)

    @Query("SELECT COUNT(*) FROM scrobble_queue")
    suspend fun countScrobbles(): Int
}

// ---------- The database itself (one single copy for the whole app) ----------

@Database(
    entities = [ArtistEntity::class, AlbumEntity::class, SongEntity::class, ArtistBioEntity::class, ScrobbleQueueEntity::class],
    version = 4,
    exportSchema = false,
)
abstract class CybersonicDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile private var instance: CybersonicDatabase? = null

        fun get(context: Context): CybersonicDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CybersonicDatabase::class.java,
                    "cybersonic.db",
                )
                // Simple and safe: schema changed -> start the notebook fresh once.
                // Open the app online once and the library re-syncs automatically.
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
            }
    }
}

// ---------- Translators (model <-> saved row). Pure boilerplate. ----------

/** Identifies one server profile, so two servers never mix data. */
fun serverKeyOf(profile: ServerProfile): String =
    profile.baseUrl.trim().removeSuffix("/").lowercase() + "|" + profile.username

fun Artist.toEntity(serverKey: String) = ArtistEntity(
    key = "$serverKey|$id",
    serverKey = serverKey,
    id = id,
    name = name,
    albumCount = albumCount,
    coverArt = coverArt,
    playCount = playCount,
    imageUrl = imageUrl,
)

fun ArtistEntity.toModel() = Artist(
    id = id,
    name = name,
    albumCount = albumCount,
    coverArt = coverArt,
    playCount = playCount,
    imageUrl = imageUrl,
)

fun Album.toEntity(serverKey: String) = AlbumEntity(
    key = "$serverKey|$id",
    serverKey = serverKey,
    id = id,
    name = name,
    artist = artist,
    artistId = artistId,
    coverArt = coverArt,
    playCount = playCount,
    songCount = songCount,
    year = year,
    created = created,
    duration = duration,
    genres = genres.mapNotNull { it.name }.filter { it.isNotBlank() }.joinToString(";"),
    releaseTypes = releaseTypes.joinToString(";"),
)

fun AlbumEntity.toModel() = Album(
    id = id,
    name = name,
    artist = artist,
    artistId = artistId,
    coverArt = coverArt,
    playCount = playCount,
    songCount = songCount,
    year = year,
    created = created,
    duration = duration,
    genres = genres.split(";").filter { it.isNotBlank() }.map { Genre(it) },
    releaseTypes = releaseTypes.split(";").filter { it.isNotBlank() },
)

fun Song.toEntity(serverKey: String, albumId: String) = SongEntity(
    key = "$serverKey|$albumId|$id",
    serverKey = serverKey,
    albumId = albumId,
    id = id,
    parent = parent,
    title = title,
    album = album,
    artist = artist,
    track = track,
    year = year,
    coverArt = coverArt,
    duration = duration,
    playCount = playCount,
    userRating = userRating,
    contentType = contentType,
)

fun SongEntity.toModel() = Song(
    id = id,
    parent = parent,
    title = title,
    album = album,
    artist = artist,
    track = track,
    year = year,
    coverArt = coverArt,
    duration = duration,
    playCount = playCount,
    userRating = userRating,
    contentType = contentType,
)
