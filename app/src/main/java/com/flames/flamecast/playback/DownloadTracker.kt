// DownloadTracker.kt — v0.0.2
// v0.0.1: initial
// v0.0.2: FIX — offline classes import from androidx.media3.exoplayer.offline
//         (NOT androidx.media3.offline — that package doesn't exist; the
//         classes ship inside plain media3-exoplayer).
// Owns the Media3 DownloadManager: queues album downloads, tracks state,
// reports to listeners (the UI subscribes). Downloads land in the SHARED
// PlaybackCache, pinned — immune to LRU eviction, playable offline forever.
// PHASE 1: runs in-process; downloads pause when the app dies. Phase 2
// adds the foreground DownloadService with its own notification.
package com.flames.flamecast.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.database.StandaloneDatabaseProvider
import java.util.concurrent.Executor

/** State of one downloadable thing (an album, in practice). */
data class DownloadState(
    val id: String,                    // album id
    val tracksQueued: Int,             // how many tracks belong to this album
    val tracksDownloaded: Int,         // completed
    val state: Int,                    // Download.STATE_* raw value
)

/** Interface for the UI to subscribe. */
fun interface DownloadListener {
    fun onDownloadsChanged(states: List<DownloadState>)
}

@OptIn(UnstableApi::class)
class DownloadTracker(context: Context) {

    private val appCtx = context.applicationContext

    private val dataSourceFactory = CacheDataSource.Factory()
        .setCache(PlaybackCache.get(appCtx))
        .setUpstreamDataSourceFactory(
            DefaultDataSource.Factory(
                appCtx,
                DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true),
            )
        )
        .setCacheKeyFactory { dataSpec -> dataSpec.key ?: dataSpec.uri.toString() }
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    // NOTE: 1.5.1 has NO DownloadManager.Builder — that's newer Media3.
    // Constructor signature here: (context, databaseProvider, cache,
    // upstreamDataSourceFactory, Runnable::mainThreadAction).
    // THE EXECUTOR IS NOT OPTIONAL: it's the thread pool that actually
    // RUNS the downloads. An empty lambda = tasks queued forever, never
    // executed — hence "0/12 forever". (Google's own demo passes
    // Executors.newSingleThreadExecutor() for single downloads; we use a
    // small pool so parallel-album queuing stays responsive.)
    val downloadManager: DownloadManager = DownloadManager(
        appCtx,
        StandaloneDatabaseProvider(appCtx),
        PlaybackCache.get(appCtx),
        dataSourceFactory,
        Executor { runnable -> Thread(runnable).start() },
    )

    private val listeners = mutableListOf<DownloadListener>()

    init {
        downloadManager.addListener(object : DownloadManager.Listener {
            override fun onDownloadChanged(
                manager: DownloadManager, download: Download, finalException: Exception?
            ) { notifyListeners() }

            override fun onDownloadRemoved(manager: DownloadManager, download: Download) {
                notifyListeners()
            }
        })
        // If Android kills us mid-batch, resume unsaved progress on next start.
        downloadManager.resumeDownloads()
    }

    fun addListener(l: DownloadListener) {
        listeners.add(l)
        notifyListeners()
    }

    fun removeListener(l: DownloadListener) { listeners.remove(l) }

    private fun notifyListeners() {
        val states = currentStates()
        listeners.forEach { it.onDownloadsChanged(states) }
    }

    /** Snapshot of all downloads, grouped by album (parsed from request data key).
     *  NOTE: currentDownloads only holds ACTIVE/queued downloads — completed
     *  ones are looked up via downloadIndex so the counter climbs 0→N
     *  the way humans expect progress to read. Fully-completed albums are
     *  reported too (even with zero active downloads) so the button flips
     *  to IN VAULT instead of reverting to the undownloaded state. */
    fun currentStates(): List<DownloadState> {
        val active = downloadManager.currentDownloads
        val byAlbum = active.groupBy { it.request.data.toString(Charsets.UTF_8).substringBefore('|') }
        // NOTE (media3 1.5.1): getDownloads takes ONE @Download.State Int
        // (the IntArray filter overload arrived in later versions). Filter
        // for completed only, then we get finished tracks per album.
        val completedByAlbum = mutableMapOf<String, Int>()
        try {
            downloadManager.downloadIndex
                .getDownloads(Download.STATE_COMPLETED)
                .use { cursor ->
                    while (cursor.moveToNext()) {
                        val albumId = cursor.download.request.data
                            .toString(Charsets.UTF_8).substringBefore('|')
                        completedByAlbum[albumId] = (completedByAlbum[albumId] ?: 0) + 1
                    }
                }
        } catch (_: Exception) {
            // Index hiccup: degrade to active-only counts.
        }
        // Union: active albums + albums that exist only as completed rows
        // (their downloads left currentDownloads when they finished).
        val albumIds = (byAlbum.keys + completedByAlbum.keys).toSet()
        return albumIds.map { albumId ->
            val dls = byAlbum[albumId].orEmpty()
            val completed = completedByAlbum[albumId] ?: 0
            DownloadState(
                id = albumId,
                tracksQueued = dls.size + completed,
                tracksDownloaded = completed,
                state = dls.maxOfOrNull { it.state } ?: Download.STATE_COMPLETED,
            )
        }
    }

    /** Enqueue every song of an album. items = already-built MediaItems (stream URLs). */
    fun downloadAlbum(albumId: String, items: List<MediaItem>) {
        items.forEach { item ->
            val request = DownloadRequest.Builder(item.mediaId, item.localConfiguration!!.uri)
                .setData("$albumId|${item.mediaId}".toByteArray(Charsets.UTF_8))
                .setCustomCacheKey(item.mediaId)
                .build()
            downloadManager.addDownload(request)
        }
        notifyListeners()
    }

    /** Remove every downloaded track of an album from the cache. */
    fun removeAlbum(albumId: String) {
        downloadManager.currentDownloads
            .filter { it.request.data.toString(Charsets.UTF_8).substringBefore('|') == albumId }
            .forEach { downloadManager.removeDownload(it.request.id) }
        notifyListeners()
    }

    /** Fast check: is this album fully downloaded (all queued tracks completed)? */
    fun isAlbumDownloaded(albumId: String): Boolean {
        val dls = downloadManager.currentDownloads
            .filter { it.request.data.toString(Charsets.UTF_8).substringBefore('|') == albumId }
        return dls.isNotEmpty() && dls.all { it.state == Download.STATE_COMPLETED }
    }

    /** Partially downloaded (some tracks done, some not)? For UI state hints. */
    fun isAlbumDownloading(albumId: String): Boolean {
        val dls = downloadManager.currentDownloads
            .filter { it.request.data.toString(Charsets.UTF_8).substringBefore('|') == albumId }
        return dls.any { it.state == Download.STATE_DOWNLOADING }
    }

    /**
     * Settings telemetry: how many albums are vaulted and how many bytes they
     * occupy on disk. Size = actual file bytes of the vault folder: the files
     * on disk ARE the truth (the SimpleCache metadata API shifts between
     * media3 versions). Downloads and stream-cache share the folder, so this
     * measures everything the cache holds — including streamed tracks that
     * are not part of any vaulted album. Label it "cache", not "downloads".
     */
    fun vaultStats(): VaultStats {
        val completed = mutableListOf<Download>()
        try {
            downloadManager.downloadIndex
                .getDownloads(Download.STATE_COMPLETED)
                .use { cursor ->
                    while (cursor.moveToNext()) completed.add(cursor.download)
                }
        } catch (_: Exception) {
            // Index hiccup: report an honest zero rather than lying.
            return VaultStats(albums = 0, bytes = 0L)
        }

        val albums = completed
            .map { it.request.data.toString(Charsets.UTF_8).substringBefore('|') }
            .filter { it.isNotEmpty() }
            .toSet()

        // Sum of the cache dir on disk — simple, version-proof.
        val cacheDir = java.io.File(appCtx.filesDir, "playback_cache")
        val bytes = cacheDir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }

        return VaultStats(albums = albums.size, bytes = bytes)
    }
}

/** Snapshot for the settings row: N albums, X bytes on disk. */
data class VaultStats(
    val albums: Int,
    val bytes: Long,
) {
    /** "1.2 GB", "480 MB" — human-readable, one decimal for GB. */
    fun sizeLabel(): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return when {
            gb >= 1.0 -> "%.1f GB".format(gb)
            bytes >= 1024 * 1024 -> "%d MB".format(bytes / (1024 * 1024))
            bytes >= 1024 -> "%d KB".format(bytes / 1024)
            else -> "$bytes B"
        }
    }
}
