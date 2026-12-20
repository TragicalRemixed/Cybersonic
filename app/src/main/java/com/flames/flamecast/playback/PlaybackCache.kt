// PlaybackCache.kt — v0.0.2
// v0.0.1: initial — shared cache singleton
// v0.0.2: STORAGE — cache moved from cacheDir -> filesDir. Android then reports
//         downloads under the app's own size in Settings (like Symfonium), and
//         the system "Clear cache" button can no longer nuke pinned albums.
//         One-time cost: existing downloads in the old cacheDir location are
//         abandoned (orphaned folder) — re-download once after this change.
package com.flames.flamecast.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.flames.flamecast.data.AppSettings
import com.flames.flamecast.data.CacheSizes
import java.io.File

@OptIn(UnstableApi::class)
object PlaybackCache {

    @Volatile private var cache: SimpleCache? = null

    @Synchronized
    fun get(context: Context): SimpleCache {
        cache?.let { return it }
        val appCtx = context.applicationContext

        // One-time migration from the old cacheDir location (v0.0.2 storage move).
        // The cache folder AND the DownloadManager's record DB both go — the DB
        // otherwise keeps claiming tracks are COMPLETED whose bytes just died.
        migrateFromCacheDir(appCtx)

        return SimpleCache(
            // filesDir (NOT cacheDir): counts as app data in Settings, and the
            // system "Clear cache" button can't touch it. Pinned downloads safe.
            File(appCtx.filesDir, "playback_cache"),
            LeastRecentlyUsedCacheEvictor(CacheSizes.gb(AppSettings(appCtx).cacheSizeGb)),
            StandaloneDatabaseProvider(appCtx),
        ).also { cache = it }
    }

    /** Legacy cleanup: old cache folder + the download records that pointed
     *  into it. Runs once (second launch: folder gone, DB already fresh). */
    private fun migrateFromCacheDir(appCtx: Context) {
        val legacyDir = File(appCtx.cacheDir, "playback_cache")
        if (!legacyDir.exists()) return   // already migrated

        runCatching { legacyDir.deleteRecursively() }

        // Download records live in Media3's standalone SQLite ("exoplayer_internal.db").
        // Delete the file + WAL/journal sidecars; the provider recreates it empty.
        val dbFile = appCtx.getDatabasePath("exoplayer_internal.db")
        runCatching { dbFile.delete() }
        runCatching { File(dbFile.path + "-wal").delete() }
        runCatching { File(dbFile.path + "-shm").delete() }
        runCatching { File(dbFile.path + "-journal").delete() }
    }
}
