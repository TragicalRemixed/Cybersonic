// AlbumDetailScreen.kt — v0.0.0 (birth)
// Full-screen tracklist for a tapped album; tap a track to play the whole album from there (gapless).
package com.flames.flamecast.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flames.flamecast.data.Album
import com.flames.flamecast.data.Song

@Composable
fun AlbumDetailScreen(
    album: Album,
    songs: List<Song>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text(album.name, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                Text(album.artist ?: "", style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            IconButton(
                onClick = { if (songs.isNotEmpty()) onPlayTrack(songs, 0) },
                enabled = songs.isNotEmpty(),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play album")
            }
        }

        when {
            isLoading -> Text("Loading tracks...", Modifier.padding(16.dp))
            songs.isEmpty() -> Text("No tracks found.", Modifier.padding(16.dp))
            else -> LazyColumn {
                items(songs, key = { it.id }) { song ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPlayTrack(songs, songs.indexOf(song)) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${song.track ?: "·"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(32.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(song.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            Text(formatSeconds(song.duration), style = MaterialTheme.typography.bodySmall,
                                 color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

fun formatSeconds(total: Int): String {
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
