// PlaybackService.kt — v0.2.0
// v0.1.1: attempted back-buffer retain — API unavailable in our Media3 version, reverted
// v0.2.0: SCROBBLE — tracks that finish naturally fire scrobble.view to the server,
//         so play counts in Navidrome (and our Total Plays sorting) stay honest.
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Key used to smuggle the scrobble URL inside a MediaItem's request-metadata extras. */
internal const val SCROBBLE_URL_KEY = "scrobble_url"

/**
 * Gapless playback happens for free: ExoPlayer buffers the next MediaItem
 * while the current one plays. We just hand it the full queue of stream URLs.
 *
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
            .build()

        player.addListener(listener)
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = mediaSession

    /** Fire-and-forget scrobble GET on a background thread. Failures are swallowed:
     *  a missed play-count is never worth interrupting playback over. */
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
        super.onDestroy()
    }
}

/** Helper to build a playable MediaItem from a Subsonic Song.
 *  Carries the authenticated scrobble URL inside request-metadata extras. */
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
