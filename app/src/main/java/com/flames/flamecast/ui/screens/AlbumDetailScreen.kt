// AlbumDetailScreen.kt — v0.3.0
// v0.2.0: LANDSCAPE — two-pane: hero+info left, tracklist right (portrait unchanged)
// v0.3.0: DISC SPLITS — multi-disc albums get crimson "Disc N" headers; portrait + landscape both
package com.flames.flamecast.ui.screens

import android.content.res.Configuration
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
import androidx.compose.ui.platform.LocalConfiguration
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
    val isLandscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (isLandscape) {
        LandscapeAlbumDetail(album, songs, isLoading, coverUrl, playingSongId, onBack, onPlayTrack)
    } else {
        PortraitAlbumDetail(album, songs, isLoading, coverUrl, playingSongId, onBack, onPlayTrack)
    }
}

// ---------- LANDSCAPE: hero+info left, tracks right ----------

@Composable
private fun LandscapeAlbumDetail(
    album: Album,
    songs: List<Song>,
    isLoading: Boolean,
    coverUrl: String?,
    playingSongId: String?,
    onBack: () -> Unit,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
) {
    Row(Modifier.fillMaxSize()) {
        // LEFT pane: cover, title, artist, meta, play pill
        Column(
            Modifier
                .weight(0.38f)
                .fillMaxHeight()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp)),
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
            Text(
                album.name,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Text(
                album.artist ?: "",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            AlbumMetaText(album)
            Button(
                onClick = { if (songs.isNotEmpty()) onPlayTrack(songs, 0) },
                enabled = songs.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text("Play", style = MaterialTheme.typography.titleSmall)
            }
        }

        // RIGHT pane: tracklist, scrollable, disc-split
        TracksList(
            songs = songs,
            isLoading = isLoading,
            playingSongId = playingSongId,
            onPlayTrack = onPlayTrack,
            modifier = Modifier.weight(0.62f),
        )
    }
}

// ---------- PORTRAIT: unchanged stacked layout ----------

@Composable
private fun PortraitAlbumDetail(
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
        item(key = "back") {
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
        item(key = "hero") {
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
        item(key = "meta") {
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
                AlbumMetaText(album)
            }
        }

        // Play pill
        item(key = "play") {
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

        // Tracklist, disc-split
        DiscSplitTracks(songs, isLoading, playingSongId, onPlayTrack)

        item(key = "footer") { Spacer(Modifier.height(24.dp)) }
    }
}

// ---------- Shared pieces ----------

/** Meta line: real genres, then release date (YYYY-MM-DD) or year fallback. */
@Composable
private fun AlbumMetaText(album: Album) {
    val genreNames = album.genres
        .mapNotNull { it.name }
        .filter { it.isNotBlank() }
        .joinToString(" · ")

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
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Group songs by disc (null discNumber → 1). Single-disc albums get no headers. */
private fun groupByDisc(songs: List<Song>): Map<Int, List<Song>> {
    val map = linkedMapOf<Int, MutableList<Song>>()
    songs.forEach { song ->
        val disc = song.discNumber ?: 1
        map.getOrPut(disc) { mutableListOf() }.add(song)
    }
    return map
}

/**
 * Disc-split tracklist for LazyColumn scope: emits disc headers (crimson, only
 * when there is more than one disc) followed by that disc's tracks.
 * Track indexing spans the WHOLE album, so "play from here" keeps the full queue.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.DiscSplitTracks(
    songs: List<Song>,
    isLoading: Boolean,
    playingSongId: String?,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
) {
    if (isLoading && songs.isEmpty()) {
        item(key = "loading") { Text("Loading tracks...", Modifier.padding(16.dp)) }
        return
    }

    val discs = groupByDisc(songs)
    val multiDisc = discs.size > 1

    discs.forEach { (discNo, discSongs) ->
        if (multiDisc) {
            item(key = "disc_header_$discNo") {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(
                        "Disc $discNo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.tertiary,   // crimson
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.tertiaryContainer, // deep wine
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
        items(discSongs, key = { it.id }) { song ->
            val startIndex = songs.indexOfFirst { it.id == song.id }
            TrackRow(song, songs, playingSongId, onPlayTrack, startIndex)
        }
    }
}

/** Scrollable tracklist — the right pane in landscape, disc-split. */
@Composable
private fun TracksList(
    songs: List<Song>,
    isLoading: Boolean,
    playingSongId: String?,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize()) {
        DiscSplitTracks(songs, isLoading, playingSongId, onPlayTrack)
        item(key = "footer") { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun TrackRow(
    song: Song,
    songs: List<Song>,
    playingSongId: String?,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
    startIndex: Int,
) {
    val isPlaying = song.id == playingSongId
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onPlayTrack(songs, startIndex) }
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

fun formatSeconds(total: Int): String {
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
