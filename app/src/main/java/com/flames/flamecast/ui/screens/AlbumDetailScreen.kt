// AlbumDetailScreen.kt — v0.5.5
// v0.2.0: LANDSCAPE — two-pane: hero+info left, tracklist right (portrait unchanged)
// v0.3.0: DISC SPLITS — multi-disc albums get crimson "Disc N" headers; portrait + landscape both
// v0.4.0: CYBER FRAME — yellow corner brackets + border, crimson tactical header on the tracklist panel
// v0.4.1: fix — landscape manifest pane gets proper weight (was overlapping); header = name - minutes - plays
// v0.5.0: PER-DISC BLOCKS — every disc gets its own cyber block; tap plays that disc only;
//         double-tap collapses the block. Album-level header kept above the blocks.
// v0.5.1: disc plays computed from per-song playCount (real data), album plays as fallback — full clean paste
// v0.5.2: fix — single tap toggles collapse, double tap plays the disc (expansion was unreliable)
// v0.5.3: fix — collapse toggle read stale captured state in BOTH branches; now reads the live state map
// v0.5.4: PLAY BUTTON — rectangular cyber-styled "PLAY ▶" matching the disc blocks (bracket frame, mono);
//         compact. Replaces the rounded yellow pill in both orientations. Later widened to block width.
// v0.5.5: FONT — all hardcoded FontFamily.Monospace swapped for CyberMono (Share Tech Mono)
// v0.6.0: DOWNLOADS — cyber "VAULT" button next to PLAY (portrait + landscape);
//         toggles album download, shows per-album progress (x/y tracks)
package com.flames.flamecast.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.flames.flamecast.data.Album
import com.flames.flamecast.data.Song
import com.flames.flamecast.playback.DownloadState
import com.flames.flamecast.ui.theme.CyberMono

@Composable
fun AlbumDetailScreen(
    album: Album,
    songs: List<Song>,
    isLoading: Boolean,
    coverUrl: String?,
    playingSongId: String?,
    downloadState: DownloadState?,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    onBack: () -> Unit,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
) {
    val isLandscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (isLandscape) {
        LandscapeAlbumDetail(album, songs, isLoading, coverUrl, playingSongId, downloadState, onDownload, onRemoveDownload, onBack, onPlayTrack)
    } else {
        PortraitAlbumDetail(album, songs, isLoading, coverUrl, playingSongId, downloadState, onDownload, onRemoveDownload, onBack, onPlayTrack)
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

// ---------- Cyber play button (Concept 1: the bracket button) ----------

/**
 * Rectangular cyber-styled play button: glass-dark fill, thin outline border,
 * yellow corner brackets, Share Tech Mono "PLAY" with a triangle glyph.
 * Matches the disc blocks' frame language. Block-width, 40dp tall.
 */
@Composable
private fun CyberPlayButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bracket = MaterialTheme.colorScheme.primary        // acid yellow
    val outline = MaterialTheme.colorScheme.outline        // thin grey border
    val content = MaterialTheme.colorScheme.onSurface

    Box(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .cyberFrame(bracket, outline)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Triangle glyph drawn from geometry — subtler than the fat Material icon
            Text("▶", fontFamily = CyberMono, fontSize = 13.sp, color = bracket)
            Spacer(Modifier.width(8.dp))
            Text(
                "PLAY",
                fontFamily = CyberMono,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = content,
            )
        }
    }
}

// ---------- Cyber download row (the VAULT toggle) ----------

/**
 * Album download toggle, styled like the PLAY button (bracket frame, mono).
 * States: no download → "VAULT ⬇" (download); downloading → progress x/y;
 * fully downloaded → "IN VAULT" with a remove option on tap.
 */
@Composable
private fun DownloadButtonRow(
    downloadState: DownloadState?,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bracket = MaterialTheme.colorScheme.primary        // acid yellow
    val outline = MaterialTheme.colorScheme.outline
    val teal = MaterialTheme.colorScheme.onSurfaceVariant  // neon teal

    val completed = downloadState != null &&
        downloadState.tracksDownloaded >= downloadState.tracksQueued && downloadState.tracksQueued > 0
    val downloading = downloadState != null && !completed

    Box(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .cyberFrame(if (completed) teal else bracket, outline)
            .clickable(enabled = !downloading) {
                if (completed) onRemoveDownload() else onDownload()
            }
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                completed -> {
                    Icon(Icons.Filled.DownloadDone, contentDescription = "Downloaded",
                         tint = teal, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("IN VAULT", fontFamily = CyberMono, fontSize = 12.sp,
                         fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = teal)
                }
                downloading -> {
                    Icon(Icons.Filled.Downloading, contentDescription = "Downloading",
                         tint = bracket, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "VAULT ${downloadState.tracksDownloaded}/${downloadState.tracksQueued}",
                        fontFamily = CyberMono, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = bracket,
                    )
                }
                else -> {
                    Icon(Icons.Filled.Download, contentDescription = "Download",
                         tint = bracket, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("VAULT ⬇", fontFamily = CyberMono, fontSize = 12.sp,
                         fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                         color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

// ---------- Per-disc block ----------

/**
 * One cyber block per disc: framed panel, mono header "Disc N · trk · min · plays".
 * Tap header → play only this disc. Double-tap → collapse/expand the block.
 * Collapsed blocks render header only. Track rows inside enqueue this disc.
 */
@Composable
private fun DiscBlock(
    album: Album,
    discNo: Int,
    discSongs: List<Song>,
    collapsed: Boolean,
    playingSongId: String?,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
    onToggleCollapse: () -> Unit,
) {
    val bracket = MaterialTheme.colorScheme.primary        // acid yellow
    val outline = MaterialTheme.colorScheme.outline        // thin grey border
    val header = MaterialTheme.colorScheme.tertiary        // crimson

    val minutes = discSongs.sumOf { it.duration } / 60
    // Real per-disc plays: sum of the songs' play counts; album total as fallback
    val plays = discSongs.sumOf { it.playCount ?: 0L }.takeIf { it > 0L } ?: album.playCount

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .cyberFrame(bracket, outline)
            .padding(6.dp),
    ) {
        // Header row: Disc N · trk · min · plays — tap = play disc, double-tap = collapse
        Row(
            Modifier
                .fillMaxWidth()
                .pointerInput(discNo) {
                    detectTapGestures(
                        onTap = { onToggleCollapse() },
                        onDoubleTap = { if (discSongs.isNotEmpty()) onPlayTrack(discSongs, 0) },
                    )
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Disc $discNo",
                fontFamily = CyberMono,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = header,
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                buildString {
                    append("${discSongs.size} trk · $minutes min")
                    if (plays != null) append(" · ${plays} play" + (if (plays == 1L) "" else "s"))
                },
                fontFamily = CyberMono,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        if (!collapsed) {
            HorizontalDivider(
                color = outline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 10.dp),
            )

            discSongs.forEach { song ->
                TrackRow(
                    song = song,
                    songs = discSongs,
                    playingSongId = playingSongId,
                    onPlayTrack = onPlayTrack,
                    startIndex = discSongs.indexOfFirst { it.id == song.id },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

/**
 * The disc-block stack: emits one DiscBlock per disc. Single-disc albums fall back
 * to a single album-level block (header = album name).
 */
@Composable
private fun DiscBlocks(
    album: Album,
    songs: List<Song>,
    isLoading: Boolean,
    playingSongId: String?,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
) {
    val collapsed = remember { mutableStateMapOf<Int, Boolean>() }

    if (isLoading && songs.isEmpty()) {
        Text("Loading tracks...", Modifier.padding(16.dp))
        return
    }

    val discs = groupByDisc(songs)
    val multiDisc = discs.size > 1

    discs.forEach { (discNo, discSongs) ->
        val isCollapsed = collapsed[discNo] ?: false
        if (multiDisc) {
            DiscBlock(
                album = album,
                discNo = discNo,
                discSongs = discSongs,
                collapsed = isCollapsed,
                playingSongId = playingSongId,
                onPlayTrack = onPlayTrack,
                onToggleCollapse = {
                    collapsed[discNo] = !(collapsed[discNo] ?: false)
                },
            )
        } else {
            // Single disc: album-level block with the album-name header
            AlbumHeaderBlock(album, discSongs, playingSongId, onPlayTrack, isCollapsed) {
                collapsed[discNo] = !(collapsed[discNo] ?: false)
            }
        }
    }
}

/** Album-level block (single-disc case): header = album name · trk · min · plays. */
@Composable
private fun AlbumHeaderBlock(
    album: Album,
    songs: List<Song>,
    playingSongId: String?,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
) {
    val bracket = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    val header = MaterialTheme.colorScheme.tertiary

    val minutes = songs.sumOf { it.duration } / 60
    // Real plays: sum of song play counts; album total as fallback
    val plays = songs.sumOf { it.playCount ?: 0L }.takeIf { it > 0L } ?: album.playCount

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .cyberFrame(bracket, outline)
            .padding(6.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .pointerInput(album.id) {
                    detectTapGestures(
                        onTap = { onToggleCollapse() },
                        onDoubleTap = { if (songs.isNotEmpty()) onPlayTrack(songs, 0) },
                    )
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                album.name,
                fontFamily = CyberMono,
                fontSize = 13.sp,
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
                    append("${songs.size} trk · $minutes min")
                    if (plays != null) append(" · ${plays} play" + (if (plays == 1L) "" else "s"))
                },
                fontFamily = CyberMono,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        if (!collapsed) {
            HorizontalDivider(
                color = outline,
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 10.dp),
            )

            songs.forEach { song ->
                TrackRow(
                    song = song,
                    songs = songs,
                    playingSongId = playingSongId,
                    onPlayTrack = onPlayTrack,
                    startIndex = songs.indexOfFirst { it.id == song.id },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

// ---------- LANDSCAPE: hero+info left, disc blocks right ----------

@Composable
private fun LandscapeAlbumDetail(
    album: Album,
    songs: List<Song>,
    isLoading: Boolean,
    coverUrl: String?,
    playingSongId: String?,
    downloadState: DownloadState?,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    onBack: () -> Unit,
    onPlayTrack: (songs: List<Song>, startIndex: Int) -> Unit,
) {
    Row(Modifier.fillMaxSize()) {
        // LEFT pane: cover, title, artist, meta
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
        }

        // RIGHT pane: action row (PLAY | VAULT) above the disc blocks
        Column(
            Modifier
                .weight(0.62f)
                .fillMaxHeight()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                CyberPlayButton(
                    enabled = songs.isNotEmpty(),
                    onClick = { onPlayTrack(songs, 0) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                DownloadButtonRow(downloadState, onDownload, onRemoveDownload, Modifier.weight(1f))
            }
            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                item(key = "disc_blocks") {
                    DiscBlocks(album, songs, isLoading, playingSongId, onPlayTrack)
                }
                item(key = "footer") { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

// ---------- PORTRAIT: stacked layout with per-disc blocks ----------

@Composable
private fun PortraitAlbumDetail(
    album: Album,
    songs: List<Song>,
    isLoading: Boolean,
    coverUrl: String?,
    playingSongId: String?,
    downloadState: DownloadState?,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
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

        // Cyber play button — block width, matching the disc blocks below
        item(key = "play") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 20.dp)) {
                CyberPlayButton(
                    enabled = songs.isNotEmpty(),
                    onClick = { onPlayTrack(songs, 0) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                DownloadButtonRow(downloadState, onDownload, onRemoveDownload, Modifier.weight(1f))
            }
        }

        // Per-disc cyber blocks
        item(key = "disc_blocks") {
            DiscBlocks(album, songs, isLoading, playingSongId, onPlayTrack)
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
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 1) Track number — zero-padded (01, 02 … 10)
        if (isPlaying) {
            Icon(
                Icons.Filled.GraphicEq, "Playing",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(32.dp),
            )
        } else {
            Text(
                song.track?.let { "%02d".format(it) } ?: "·",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(32.dp),
            )
        }

        // 2) Track name — flexible, truncates with ellipsis
        Text(
            song.title,
            fontSize = 16.sp,
            color = if (isPlaying) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )

        // 3) Star rating (e.g. 4★) — only when the user has rated the track
        song.userRating?.takeIf { it > 0 }?.let { rating ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${rating}★",
                    fontFamily = CyberMono,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(10.dp))
            }
        }

        // 4) Play count (e.g. 40×) — only when played at least once
        song.playCount?.takeIf { it > 0 }?.let { plays ->
            Text(
                "${plays}×",
                fontFamily = CyberMono,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(10.dp))
        }

        // 5) Duration — fixed width so the right edge stays aligned
        Text(
            formatSeconds(song.duration),
            fontFamily = CyberMono,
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
