package com.flames.flamecast.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.session.MediaController

/**
 * Big square art, fat seek bar, three transport buttons. Nothing else
 * deserves pixels on this screen.
 */
@Composable
fun NowPlayingBar(
    controller: MediaController?,
    title: String,
    artist: String?,
    coverUrl: String?,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (coverUrl != null) {
                coil.compose.AsyncImage(model = coverUrl, contentDescription = null,
                    modifier = Modifier.size(56.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(artist ?: "", style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            IconButton(onClick = { controller?.togglePlayPause() }) {
                Icon(
                    if ((controller?.isPlaying ?: false)) androidx.compose.material.icons.Icons.Filled.Pause
                    else androidx.compose.material.icons.Icons.Filled.PlayArrow,
                    contentDescription = "Play/Pause",
                )
            }
            IconButton(onClick = { controller?.seekToNextMediaItem() }) {
                Icon(androidx.compose.material.icons.Icons.Filled.SkipNext, contentDescription = "Next")
            }
        }
    }
}

private fun Player.togglePlayPause() = if (isPlaying) pause() else play()
