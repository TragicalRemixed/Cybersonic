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

@Entity(tableName = "artists")
data class ArtistEntity(
    @PrimaryKey val key: String,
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
    @PrimaryKey val key: String,
    val serverKey: String,
    val id: String,
    val name: String,
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val playCount: Long? = null,
    val songCount: Int = 0,
    val year: Int? = null,
    val releaseDate: ReleaseDate? = null,
    val created: String? = null,
    val duration: Int = 0,
    val genresJson: String = "",
    val releaseTypesJson: String = "",
)

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val key: String,
    val serverKey: String,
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
    val contentType: String? = null,
)

// ---------- DAOs ----------

@Dao
interface LibraryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtists(artists: List<ArtistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlbums(albums: List<AlbumEntity>)

    @Query("SELECT * FROM artists WHERE serverKey = :serverKey ORDER BY name COLLATE NOCASE")
    suspend fun artistsFor(serverKey: String): List<ArtistEntity>

    @Query("SELECT * FROM albums WHERE serverKey = :serverKey")
    suspend fun albumsFor(serverKey: String): List<AlbumEntity>

    @Query("SELECT COUNT(*) FROM albums WHERE serverKey = :serverKey")
    suspend fun albumCount(serverKey: String): Int

    @Query("DELETE FROM artists WHERE serverKey = :serverKey")
    suspend fun clearArtists(serverKey: String)

    @Query("DELETE FROM albums WHERE serverKey = :serverKey")
    suspend fun clearAlbums(serverKey: String)

    @androidx.room.Transaction
    suspend fun replaceLibrary(
        serverKey: String,
        artists: List<ArtistEntity>,
        albums: List<AlbumEntity>,
    ) {
        clearArtists(serverKey)
        clearAlbums(serverKey)
        upsertArtists(artists)
        upsertAlbums(albums)
    }
}

// ---------- Database ----------

@Database(
    entities = [ArtistEntity::class, AlbumEntity::class, SongEntity::class],
    version = 1,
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
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}

// ---------- Mappers: entities <-> existing data classes ----------
// Keeps SubsonicModels.kt untouched; UI keeps working with the same types.

private val listJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

fun serverKeyOf(profile: ServerProfile): String =
    "${profile.baseUrl.trim().removeSuffix("/").lowercase()}|${profile.username}"

fun Artist.toEntity(serverKey: String) = ArtistEntity(
    key = "$serverKey:$id", serverKey = serverKey, id = id, name = name,
    albumCount = albumCount, coverArt = coverArt, playCount = playCount,
    imageUrl = imageUrl,
)

fun ArtistEntity.toModel() = Artist(
    id = id, name = name, albumCount = albumCount, coverArt = coverArt,
    playCount = playCount, imageUrl = imageUrl,
)

fun Album.toEntity(serverKey: String) = AlbumEntity(
    key = "$serverKey:$id", serverKey = serverKey, id = id, name = name,
    artist = artist, artistId = artistId, coverArt = coverArt, playCount = playCount,
    songCount = songCount, year = year, releaseDate = releaseDate, created = created,
    duration = duration,
    genresJson = listJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(Genre.serializer()), genres),
    releaseTypesJson = listJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.builtins.serializer<String>()), releaseTypes),
)

fun AlbumEntity.toModel() = Album(
    id = id, name = name, artist = artist, artistId = artistId, coverArt = coverArt,
    playCount = playCount, songCount = songCount, year = year,
    releaseDate = releaseDate, created = created, duration = duration,
    genres = runCatching {
        listJson.decodeFromString(kotlinx.serialization.builtins.ListSerializer(Genre.serializer()), genresJson)
    }.getOrDefault(emptyList()),
    releaseTypes = runCatching {
        listJson.decodeFromString(kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.builtins.serializer<String>()), releaseTypesJson)
    }.getOrDefault(emptyList()),
)
