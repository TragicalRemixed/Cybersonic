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
    val genres: String = "",        // "Rock;Pop" — plain text, semicolon-joined
    val releaseTypes: String = "",  // "Album;Live" — plain text, semicolon-joined
)

// ---------- The librarian (functions to read/write the notebook) ----------

@Dao
interface LibraryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveArtists(artists: List<ArtistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAlbums(albums: List<AlbumEntity>)

    @Query("SELECT * FROM artists WHERE serverKey = :serverKey ORDER BY name COLLATE NOCASE")
    suspend fun loadArtists(serverKey: String): List<ArtistEntity>

    @Query("SELECT * FROM albums WHERE serverKey = :serverKey")
    suspend fun loadAlbums(serverKey: String): List<AlbumEntity>

    @Query("SELECT COUNT(*) FROM albums WHERE serverKey = :serverKey")
    suspend fun countAlbums(serverKey: String): Int

    @Query("DELETE FROM artists WHERE serverKey = :serverKey")
    suspend fun clearArtists(serverKey: String)

    @Query("DELETE FROM albums WHERE serverKey = :serverKey")
    suspend fun clearAlbums(serverKey: String)
}

// ---------- The database itself (one single copy for the whole app) ----------

@Database(entities = [ArtistEntity::class, AlbumEntity::class], version = 1, exportSchema = false)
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
                ).build().also { instance = it }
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
    // Lists become plain text. Semicolon = separator. ";" inside a genre name is basically unheard of.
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
