// NowPlayingSheet.kt — v0.0.0 (birth)
// Full-screen immersive player: big cover art, seek bar, shuffle/prev/play/next/repeat, queue count.
package com.flames.flamecast.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import com.flames.flamecast.ui.NowPlaying

@Composable
fun NowPlayingSheet(
    nowPlaying: NowPlaying,
    controller: MediaController?,
    onClose: () -> Unit,
) {
    // Poll the player's position while the sheet is open
    var positionMs by remember { mutableLongStateOf(controller?.currentPosition ?: 0L) }
    var durationMs by remember { mutableLongStateOf(controller?.duration ?: 0L) }
    var shuffleOn by remember { mutableStateOf(controller?.shuffleModeEnabled ?: false) }
    var repeatMode by remember { mutableStateOf(controller?.repeatMode ?: Player.REPEAT_MODE_OFF) }

    LaunchedEffect(controller, nowPlaying.isPlaying) {
        while (true) {
            controller?.let {
                positionMs = it.currentPosition
                durationMs = it.duration
                shuffleOn = it.shuffleModeEnabled
                repeatMode = it.repeatMode
            }
            kotlinx.coroutines.delay(500)
        }
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        // Top row: chevron-down to collapse
        Row(Modifier.fillMaxWidth()) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Close",
                     tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Big cover art — the hero
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp)),
        ) {
            if (nowPlaying.coverUrl != null) {
                AsyncImage(
                    model = nowPlaying.coverUrl,
                    contentDescription = "Album art",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        // Title + artist
        Text(nowPlaying.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2)
        Text(
            nowPlaying.artist ?: "",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, // neon teal
        )

        Spacer(Modifier.height(20.dp))

        // Seek bar + timestamps
        val dur = if (durationMs <= 0) 0 else durationMs
        Slider(
            value = if (dur > 0) positionMs.toFloat() / dur else 0f,
            onValueChange = { frac -> controller?.seekTo((frac * dur).toLong()) },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline,
            ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(positionMs), style = MaterialTheme.typography.labelSmall,
                 color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatMs(dur), style = MaterialTheme.typography.labelSmall,
                 color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.weight(1f))

        // Transport row: shuffle / prev / play / next / repeat
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { controller?.shuffleModeEnabled = !(controller?.shuffleModeEnabled ?: false) }) {
                Icon(Icons.Filled.Shuffle, "Shuffle",
                     tint = if (shuffleOn) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { controller?.seekToPreviousMediaItem() }) {
                Icon(Icons.Filled.SkipPrevious, "Previous", Modifier.size(40.dp))
            }
            FilledIconButton(
                onClick = { controller?.run { if (isPlaying) pause() else play() } },
                modifier = Modifier.size(72.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    if (nowPlaying.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    "Play/Pause",
                    Modifier.size(40.dp),
                )
            }
            IconButton(onClick = { controller?.seekToNextMediaItem() }) {
                Icon(Icons.Filled.SkipNext, "Next", Modifier.size(40.dp))
            }
            IconButton(onClick = {
                controller?.repeatMode = when (repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
            }) {
                Icon(
                    if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    "Repeat",
                    tint = if (repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary
                           else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Queue hint
        Text(
            "Queue: ${controller?.mediaItemCount ?: 0} tracks",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(16.dp))
    }
}

fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000).toInt()
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}
