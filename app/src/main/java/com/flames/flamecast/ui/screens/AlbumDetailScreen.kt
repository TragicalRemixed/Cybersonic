// AlbumDetailScreen.kt — v0.4.1
// v0.2.0: LANDSCAPE — two-pane: hero+info left, tracklist right (portrait unchanged)
// v0.3.0: DISC SPLITS — multi-disc albums get crimson "Disc N" headers; portrait + landscape both
// v0.4.0: CYBER FRAME — yellow corner brackets + border, crimson tactical header on the tracklist panel
// v0.4.1: fix — landscape manifest pane gets proper weight (was overlapping); header = name - minutes - plays
package com.flames.flamecast.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

// ---------- Cyber-frame decoration ----------

/** Draws L-shaped corner brackets: top-start and bottom-end, plus a thin outline. */
private fun Modifier.cyberFrame(
    bracket: Color,
    outline: Color,
    strokeWidth: Float = 3f,
): Modifier = this.drawBehind {
    val arm = 16.dp.toPx()
    val sw = strokeWidth.dp.toPx()
    val w = size.width
    val h = size.height

    // Thin border around the whole panel
    drawRect(
        color = outline,
        style = Stroke(width = 1.dp.toPx()),
    )

    // Top-left bracket
    drawLine(bracket, Offset(0f, 0f), Offset(arm, 0f), strokeWidth = sw)
    drawLine(bracket, Offset(0f, 0f), Offset(0f, arm), strokeWidth = sw)
    // Bottom-right bracket
    drawLine(bracket, Offset(w, h), Offset(w - arm, h), strokeWidth = sw)
    drawLine(bracket, Offset(w, h), Offset(w, h - arm), strokeWidth = sw)
}

/**
 * Tracklist panel: bordered surface, corner brackets, header with
 * album name - total minutes - play count.
 */
@Composable
private fun TrackManifest(
    album: Album,
    songs: List<Song>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val bracket = MaterialTheme.colorScheme.primary        // acid yellow
    val outline = MaterialTheme.colorScheme.outline        // thin grey border
    val header = MaterialTheme.colorScheme.tertiary        // crimson

    val totalMinutes = songs.sumOf { it.duration } / 60
    val plays = album.playCount

    Column(
        modifier
            .fillMaxHeight()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .cyberFrame(bracket, outline)
            .padding(6.dp),
    ) {
        // Header row: name - minutes - plays
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                album.name,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = header,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                buildString {
                    append("${songs.size} trk · $totalMinutes min")
                    if (plays != null) append(" · ${plays} play" + (if (plays == 1L) "" else "s"))
                },
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        // Divider under header
        HorizontalDivider(
            color = outline,
            thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 10.dp),
        )

        content()
    }
}

// ---------- LANDSCAPE: hero+info left, framed tracks right ----------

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

        // RIGHT pane: cyber-framed track manifest — weighted, no more overlap
        TrackManifest(
            album = album,
            songs = songs,
            modifier = Modifier.weight(0.62f),
        ) {
            TracksList(
                songs = songs,
                isLoading = isLoading,
                playingSongId = playingSongId,
                onPlayTrack = onPlayTrack,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ---------- PORTRAIT: stacked layout with framed tracklist ----------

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

        // Cyber-framed track manifest (disc-split tracks inside, height-capped)
        item(key = "manifest") {
            TrackManifest(
                album = album,
                songs = songs,
                modifier = Modifier,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 640.dp)
                ) {
                    TracksList(
                        songs = songs,
                        isLoading = isLoading,
                        playingSongId = playingSongId,
                        onPlayTrack = onPlayTrack,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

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

/** Scrollable tracklist — inside the manifest panel, disc-split. */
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
        item(key = "footer") { Spacer(Modifier.height(12.dp)) }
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
