// AlbumDetailScreen.kt — v0.1.3
// v0.0.0 birth
// v0.1.0: redesign — hero cover art, big title/artist, genre/year meta, yellow Play pill, playing-track highlight
// v0.1.1: real genres in meta (was hardcoded "Heavy Metal")
// v0.1.2: release date YYYY-MM-DD with year fallback
// v0.1.3: releaseDate parsed as {year,month,day} object (server contract fix) — full-file clean paste
package com.flames.flamecast.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.flames.flamecast.data.Album
import com.flames.flamecast.data.Song

@Composable
fun AlbumDetailScreen(
    album: Album,
    songs: List<Song>,
    isLoading: Boolean,
    coverUrl: String?,
    playingSongId: String?,
    onBack: () -> Unit,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        // Header: floating back button (scrolls away with content)
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
            }
        }

        // Hero cover
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                if (coverUrl != null) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Title / artist / meta
        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(album.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(
                    album.artist ?: "",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, // neon teal
                )

                // Meta: real genres, then release date (YYYY-MM-DD) or year fallback
                val genreNames = album.genres
                    .mapNotNull { it.name }
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")

                // releaseDate arrives as {year, month, day} object; created as ISO datetime
                val rd = album.releaseDate
                val dateLabel = if (rd?.year != null) {
                    listOfNotNull(
                        rd.year.toString(),
                        rd.month?.let { "%02d".format(it) },
                        rd.day?.let { "%02d".format(it) },
                    ).joinToString("-")
                } else {
                    album.created?.take(10)?.takeIf { it.length == 10 }
                        ?: album.year?.toString()
                }

                val meta = listOfNotNull(
                    genreNames.takeIf { it.isNotEmpty() },
                    dateLabel,
                ).joinToString(" • ")

                if (meta.isNotEmpty()) {
                    Text(
                        meta,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        // Play pill
        item {
            Button(
                onClick = { if (songs.isNotEmpty()) onPlayTrack(songs, 0) },
                enabled = songs.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 20.dp)
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Text("Play", style = MaterialTheme.typography.titleMedium)
            }
        }

        // Tracklist
        when {
            isLoading -> item { Text("Loading tracks...", Modifier.padding(16.dp)) }
            else -> items(songs, key = { it.id }) { song ->
                val isPlaying = song.id == playingSongId
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onPlayTrack(songs, songs.indexOf(song)) }
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isPlaying) {
                        Icon(
                            Icons.Filled.GraphicEq, "Playing",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(32.dp),
                        )
                    } else {
                        Text(
                            "${song.track ?: "·"}",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(32.dp),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title,
                            fontSize = 16.sp,
                            color = if (isPlaying) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        formatSeconds(song.duration),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

fun formatSeconds(total: Int): String {
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
