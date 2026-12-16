// PlaybackCache.kt — v0.0.1
// The ONE playback cache for the whole app. Both PlaybackService (streaming)
// and DownloadTracker (downloads) MUST share the same instance — two caches
// pointing at the same folder corrupt each other. Downloads are "pinned":
// DownloadManager's CacheKeyFactory pins them so the LRU evictor never
// touches them; only streamed-but-not-downloaded songs get evicted.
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
        return SimpleCache(
            File(appCtx.cacheDir, "playback_cache"),
            LeastRecentlyUsedCacheEvictor(CacheSizes.gb(AppSettings(appCtx).cacheSizeGb)),
            StandaloneDatabaseProvider(appCtx),
        ).also { cache = it }
    }
}
