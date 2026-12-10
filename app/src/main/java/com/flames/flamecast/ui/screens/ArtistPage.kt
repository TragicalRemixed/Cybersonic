// ArtistPage.kt — v0.3.0
// v0.1.1: fix LazyRow imports
// v0.2.0: tweak — hero image now full-width rectangle filling top third of screen
//          + fixed ReleaseType ordering: album, ep, single, live, soundtrack, remix, demo, then rest alphabetical
// v0.3.0: LANDSCAPE — two-pane: hero+name+info left, album rows right (portrait unchanged)
package com.flames.flamecast.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.flames.flamecast.data.Artist
import com.flames.flamecast.data.ArtistInfo2

/** Your preferred ReleaseType ordering; anything unlisted sorts alphabetically after. */
private val RELEASE_TYPE_ORDER = listOf(
    "Album", "Ep", "Single", "Live", "Soundtrack", "Remix", "Demo",
)

@Composable
fun ArtistPage(
    artist: Artist,
    albums: List<Album>,
    info: ArtistInfo2?,
    imageUrl: String?,
    coverUrl: (coverArt: String?) -> String?,
    totalSongs: Int,
    isLoading: Boolean,
    onBack: () -> Unit,
    onAlbumClick: (Album) -> Unit,
) {
    val isLandscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (isLandscape) {
        LandscapeArtistPage(artist, albums, info, imageUrl, coverUrl, totalSongs, isLoading, onBack, onAlbumClick)
    } else {
        PortraitArtistPage(artist, albums, info, imageUrl, coverUrl, totalSongs, isLoading, onBack, onAlbumClick)
    }
}

// ---------- LANDSCAPE: hero+info left, album wall right ----------

@Composable
private fun LandscapeArtistPage(
    artist: Artist,
    albums: List<Album>,
    info: ArtistInfo2?,
    imageUrl: String?,
    coverUrl: (String?) -> String?,
    totalSongs: Int,
    isLoading: Boolean,
    onBack: () -> Unit,
    onAlbumClick: (Album) -> Unit,
) {
    Row(Modifier.fillMaxSize()) {
        // LEFT pane: hero, name, stats, genres, bio
        LazyColumn(
            Modifier
                .weight(0.38f)
                .fillMaxHeight()
                .padding(start = 8.dp),
        ) {
            item(key = "back") {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack, "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            item(key = "hero") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.05f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    if (imageUrl != null) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = artist.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                artist.name.take(1).uppercase(),
                                fontSize = 96.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            item(key = "title") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        artist.name,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${artist.albumCount} album" + (if (artist.albumCount == 1) "" else "s") +
                            " · $totalSongs song" + (if (totalSongs == 1) "" else "s"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "genres") {
                val genres = artist.genres.mapNotNull { it.name }.filter { it.isNotBlank() }
                if (genres.isNotEmpty()) {
                    Text(
                        "Genres: " + genres.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                }
            }
            item(key = "bio") {
                val bio = info?.biography
                if (bio != null) {
                    Text(
                        stripBioFooter(bio),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                } else if (!isLoading) {
                    Text(
                        "No biography available.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
            }
            item(key = "footer") { Spacer(Modifier.height(24.dp)) }
        }

        // RIGHT pane: album groups, scrollable
        AlbumGroups(albums, coverUrl, isLoading, onAlbumClick, Modifier.weight(0.62f))
    }
}

/** Grouped album rows — right pane in landscape, inline in portrait. */
@Composable
private fun AlbumGroups(
    albums: List<Album>,
    coverUrl: (String?) -> String?,
    isLoading: Boolean,
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize()) {
        if (isLoading && albums.isEmpty()) {
            item(key = "loading") { Text("Loading albums...", Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) }
        } else {
            val groups = groupByReleaseType(albums)
            groups.forEach { (type, typeAlbums) ->
                item(key = "header_$type") {
                    Text(
                        type,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
                item(key = "row_$type") {
                    LazyRowOfAlbums(typeAlbums, coverUrl, onAlbumClick)
                }
            }
        }
        item(key = "space_end") { Spacer(Modifier.height(24.dp)) }
    }
}

// ---------- PORTRAIT: unchanged stacked layout ----------

@Composable
private fun PortraitArtistPage(
    artist: Artist,
    albums: List<Album>,
    info: ArtistInfo2?,
    imageUrl: String?,
    coverUrl: (String?) -> String?,
    totalSongs: Int,
    isLoading: Boolean,
    onBack: () -> Unit,
    onAlbumClick: (Album) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        // Hero: full-width rectangle, roughly the top third of the screen (~360dp tall
        // on a typical phone; aspect keeps it proportional on other densities).
        item(key = "hero") {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.05f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                if (imageUrl != null) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop, // fills the box, crops overflow
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            artist.name.take(1).uppercase(),
                            fontSize = 120.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Floating back button over the hero, top-left
        item(key = "back") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .offset(y = (-56).dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack, "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Name + stats
        item(key = "title") {
            Column(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(artist.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${artist.albumCount} album" + (if (artist.albumCount == 1) "" else "s") +
                        " · $totalSongs song" + (if (totalSongs == 1) "" else "s"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Albums grouped by ReleaseType, in YOUR order
        item(key = "space_before_albums") { Spacer(Modifier.height(24.dp)) }

        item(key = "album_groups") {
            // Nested lazy column isn't allowed; grouped content rendered inline below
        }

        // Groups rendered as inline sections in the outer LazyColumn
        if (isLoading && albums.isEmpty()) {
            item(key = "loading") { Text("Loading albums...", Modifier.padding(horizontal = 24.dp)) }
        } else {
            val groups = groupByReleaseType(albums)
            groups.forEach { (type, typeAlbums) ->
                item(key = "header_$type") {
                    Text(
                        type,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
                item(key = "row_$type") {
                    LazyRowOfAlbums(typeAlbums, coverUrl, onAlbumClick)
                }
            }
        }

        // Information section: Genres + Biography
        item(key = "space_info") { Spacer(Modifier.height(16.dp)) }
        item(key = "info_header") {
            Text(
                "Information",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        item(key = "genres") {
            val genres = artist.genres.mapNotNull { it.name }.filter { it.isNotBlank() }
            if (genres.isNotEmpty()) {
                Text(
                    "Genres: " + genres.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
        }
        item(key = "bio") {
            val bio = info?.biography
            if (bio != null) {
                Text(
                    stripBioFooter(bio),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            } else if (!isLoading) {
                Text(
                    "No biography available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        }
        item(key = "footer_space") { Spacer(Modifier.height(32.dp)) }
    }
}

/** Group albums by releaseTypes; albums without the tag land under "Albums". */
private fun groupByReleaseType(albums: List<Album>): Map<String, List<Album>> {
    val map = linkedMapOf<String, MutableList<Album>>()
    albums.sortedByDescending { it.year ?: 0 }.forEach { album ->
        val types = album.releaseTypes.filter { it.isNotBlank() }
        if (types.isEmpty()) {
            map.getOrPut("Albums") { mutableListOf() }.add(album)
        } else {
            types.forEach { t ->
                map.getOrPut(t.replaceFirstChar { it.uppercase() }) { mutableListOf() }.add(album)
            }
        }
    }
    // Order the groups: your canonical order first, remainder alphabetical.
    val sorted = linkedMapOf<String, List<Album>>()
    RELEASE_TYPE_ORDER.forEach { type ->
        map[type]?.let { sorted[type] = it }
    }
    map.keys.filter { it !in RELEASE_TYPE_ORDER }.sorted().forEach { type ->
        sorted[type] = map[type]!!
    }
    // Untagged bucket always goes last
    if ("Albums" in map && "Albums" !in sorted) {
        sorted["Albums"] = map["Albums"]!!
    }
    return sorted
}

/** Last.fm bios end with a "Read more on Last.fm" footer link — strip it. */
private fun stripBioFooter(bio: String): String =
    bio.substringBefore(" <a target='_blank'").trim()

@Composable
private fun LazyRowOfAlbums(
    albums: List<Album>,
    coverUrl: (String?) -> String?,
    onAlbumClick: (Album) -> Unit,
) {
    LazyRow(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        listItems(albums, key = { it.id }) { album ->
            Column(
                Modifier
                    .width(140.dp)
                    .clickable { onAlbumClick(album) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val url = coverUrl(album.coverArt)
                Box(
                    Modifier.size(140.dp).clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    if (url != null) {
                        AsyncImage(
                            model = url,
                            contentDescription = album.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    album.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    album.year?.toString() ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}
