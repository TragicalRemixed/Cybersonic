// PlaybackService.kt — v0.4.0
// v0.2.0: SCROBBLE — tracks that finish naturally fire scrobble.view to the server
// v0.3.0: PLAYBACK CACHE — 2GB LRU SimpleCache; streamed songs replay offline
//         (cache size now configurable in Settings: 1/2/5/10 GB)
// v0.4.0: DOWNLOADS — cache is now the SHARED singleton (PlaybackCache.kt),
//         and cache keys unified with DownloadTracker so downloaded albums
//         are playback hits. Gapless playback: ExoPlayer buffers the next
//         MediaItem while the current one plays.
package com.flames.flamecast.playback

import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.flames.flamecast.data.CybersonicDatabase
import com.flames.flamecast.data.ScrobbleQueueEntity
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Key used to smuggle the scrobble URL inside a MediaItem's request-metadata extras. */
internal const val SCROBBLE_URL_KEY = "scrobble_url"

/**
 * Flush the offline scrobble queue: try each queued URL, delete rows that
 * succeed. Returns the number of scrobbles delivered. Safe to call anytime —
 * on a background thread, from anywhere (app start, after a successful
 * library refresh, when the user comes back online).
 */
object ScrobbleFlusher {
    private val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).build()

    /** Blocking; call from a coroutine/thread. Stops at the first failure (still offline). */
    fun flush(context: android.content.Context): Int {
        val dao = CybersonicDatabase.get(context).libraryDao()
        var delivered = 0
        try {
            // DB access from a plain thread: use runBlocking-free approach via
            // the Room DAO's suspend functions is not possible here, so we
            // query synchronously through a tiny dedicated approach: the DAO
            // methods are suspend — bridge with kotlinx-coroutines runBlocking.
            val pending = kotlinx.coroutines.runBlocking { dao.loadScrobbles() }
            for (row in pending) {
                val ok = try {
                    http.newCall(Request.Builder().url(row.url).build())
                        .execute().use { it.isSuccessful }
                } catch (_: Exception) {
                    false
                }
                if (!ok) break      // still offline — leave the rest queued
                kotlinx.coroutines.runBlocking { dao.deleteScrobble(row.id) }
                delivered++
            }
        } catch (_: Exception) {
            // DB hiccup or bad URL — bail, queue stays intact
        }
        return delivered
    }
}

/**
 * Scrobbling: whoever builds the queue stuffs a scrobble URL into each item.
 * When a track ends NATURALLY (MEDIA_ITEM_TRANSITION_REASON_AUTO), we fire it.
 * Manual skips replace the pending scrobble without counting — honest stats.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .build()

    /** Scrobble URL of the item currently playing. Counted when it finishes on its own. */
    private var pendingScrobbleUrl: String? = null

    /** Cache-backed DataSource factory ExoPlayer reads through.
     *  Uses the SHARED PlaybackCache singleton — same vault DownloadTracker
     *  writes downloads into. Unified cache keys (mediaId) mean a downloaded
     *  track is a playback HIT, never re-downloaded.
     *
     *  KEY CONTRACT: downloads are stored under customCacheKey = song.id
     *  (see DownloadTracker.downloadAlbum). The playback path MUST look up
     *  under the same key, or the vault is invisible offline. MediaItem.mediaId
     *  == song.id (set in songToMediaItem), so we key off that. */
    private fun cacheDataSourceFactory(): CacheDataSource.Factory =
        CacheDataSource.Factory()
            .setCache(PlaybackCache.get(this))
            .setUpstreamDataSourceFactory(
                DefaultDataSource.Factory(
                    this,
                    DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true),
                )
            )
            // KEY CONTRACT: downloads are stored under customCacheKey = song.id
            // (DownloadTracker.downloadAlbum). songToMediaItem() sets the same
            // customCacheKey on every MediaItem, so dataSpec.key arrives here
            // matching the vault — downloaded tracks are playback HITS.
            .setCacheKeyFactory { dataSpec -> dataSpec.key ?: dataSpec.uri.toString() }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    private val listener = object : Player.Listener {

        override fun onMediaItemTransition(newMediaItem: MediaItem?, reason: Int) {
            // AUTO = the previous track played to the end (gapless roll-over counts too)
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                pendingScrobbleUrl?.let { fireScrobble(it) }
            }
            // Whatever the reason, the new item becomes the pending one.
            // Skips (SEEK / playlist changes) simply overwrite without scrobbling.
            pendingScrobbleUrl = newMediaItem?.requestMetadata?.extras
                ?.getString(SCROBBLE_URL_KEY)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            // End of queue: the last track finished naturally — count it, then clear.
            if (playbackState == Player.STATE_ENDED) {
                pendingScrobbleUrl?.let { fireScrobble(it) }
                pendingScrobbleUrl = null
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones unplugged
            .setWakeMode(C.WAKE_MODE_LOCAL)
            // THE BIG ONE: route all media loading through the cache.
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(cacheDataSourceFactory())
            )
            .build()

        player.addListener(listener)
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = mediaSession

    /** Fire-and-forget scrobble GET on a background thread. On success: done.
     *  On failure (offline / server down): park it in the Room scrobble queue
     *  so it can be flushed when the network returns — offline plays still count. */
    private fun fireScrobble(url: String) {
        Thread {
            val ok = try {
                http.newCall(Request.Builder().url(url).build()).execute().use { it.isSuccessful }
            } catch (_: Exception) {
                false
            }
            if (!ok) {
                // Offline or server hiccup — queue it for later.
                try {
                    kotlinx.coroutines.runBlocking {
                        CybersonicDatabase.get(applicationContext)
                            .libraryDao()
                            .enqueueScrobble(ScrobbleQueueEntity(url = url))
                    }
                } catch (_: Exception) {
                    // Even the queue failed (DB closed?): drop, never crash playback.
                }
            }
        }.start()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        // NOTE: shared singleton NOT released here — DownloadTracker may still
        // be using it. SimpleCache cleans up when the process dies anyway.
        super.onDestroy()
    }
}

/** Helper to build a playable MediaItem from a Subsonic Song.
 *  Carries the authenticated scrobble URL inside request-metadata extras.
 *  CUSTOM CACHE KEY = song.id: DownloadTracker stores vaulted tracks under
 *  customCacheKey = song.id; this makes playback look up the SAME key, so a
 *  downloaded track is a cache HIT with no network needed. */
@OptIn(UnstableApi::class)
fun songToMediaItem(streamUrl: String, scrobbleUrl: String?, song: com.flames.flamecast.data.Song): MediaItem =
    MediaItem.Builder()
        .setUri(streamUrl)
        .setMediaId(song.id)
        .setCustomCacheKey(song.id)
        .setRequestMetadata(
            MediaItem.RequestMetadata.Builder()
                .setExtras(
                    Bundle().apply {
                        if (scrobbleUrl != null) putString(SCROBBLE_URL_KEY, scrobbleUrl)
                    }
                )
                .build()
        )
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .setTrackNumber(song.track ?: 0)
                .build()
        )
        .build()
