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
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** Key used to smuggle the scrobble URL inside a MediaItem's request-metadata extras. */
internal const val SCROBBLE_URL_KEY = "scrobble_url"

/** Cache size: 2 GB. Roughly 250 average-quality songs. */
private const val CACHE_SIZE_BYTES: Long = 2L * 1024 * 1024 * 1024

/**
 * CACHE: audio flows through CacheDataSource — first play downloads from the server AND writes to disk simultaneously; replays come straight from disk with the network dead. Oldest-unplayed stuff gets tossed automatically when the 2 GB fills up.
 * Scrobbling: whoever builds the queue stuffs a scrobble URL into each item. When a track ends NATURALLY (MEDIA_ITEM_TRANSITION_REASON_AUTO), we fire it. Manual skips replace the pending scrobble without counting — honest stats.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .build()

    /** The playback cache. Lazily built once; lives on disk, survives restarts. */
    private var playbackCache: SimpleCache? = null

    /** Scrobble URL of the item currently playing. Counted when it finishes on its own. */
    private var pendingScrobbleUrl: String? = null

    /** Build (once) and return the cache-backed DataSource factory ExoPlayer reads through. */
    private fun cacheDataSourceFactory(): CacheDataSource.Factory {
        if (playbackCache == null) {
            val cacheDir = File(cacheDir, "playback_cache")
            playbackCache = SimpleCache(
                cacheDir,
                LeastRecentlyUsedCacheEvictor(CACHE_SIZE_BYTES),
                StandaloneDatabaseProvider(this),
            )
        }
        return CacheDataSource.Factory()
            .setCache(playbackCache!!)
            .setUpstreamDataSourceFactory(
                DefaultDataSource.Factory(
                    this,
                    DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true),
                )
            )
            // Network error? Play from cache if possible, never crash playback over caching.
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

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

    /** Fire-and-forget scrobble GET on a background thread. Failures are swallowed: a missed play-count is never worth interrupting playback over. */
    private fun fireScrobble(url: String) {
        Thread {
            try {
                http.newCall(Request.Builder().url(url).build()).execute().use { /* consumed */ }
            } catch (_: Exception) {
                // Offline / server down — drop this scrobble, move on.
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
        playbackCache?.release()
        playbackCache = null
        super.onDestroy()
    }
}

/** Helper to build a playable MediaItem from a Subsonic Song. Carries the authenticated scrobble URL inside request-metadata extras. */
@OptIn(UnstableApi::class)
fun songToMediaItem(streamUrl: String, scrobbleUrl: String?, song: com.flames.flamecast.data.Song): MediaItem =
    MediaItem.Builder()
        .setUri(streamUrl)
        .setMediaId(song.id)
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
