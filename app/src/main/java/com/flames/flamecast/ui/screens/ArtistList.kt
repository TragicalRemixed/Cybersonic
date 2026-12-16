// ArtistList.kt — v0.1.1
// v0.0.0 (renamed from ArtistGridScreen before any renaming debt piled up)
// Alphabetical Album Artist list with a grid/list toggle:
//  - GRID: circular 96dp images, centered names
//  - LIST: compact rows, small circular avatar left, name + album count right
// v0.1.0: FilterSortBar — sort by alphabet / total plays
// v0.1.1: TOTAL_PLAYS uses derived artistPlayCounts map (server index lacks playCount)
// v0.1.2: tweak — default sort is now TOTAL_PLAYS (was alphabetical)
// v0.1.3: tweak — sort mode hoisted to MainActivity (persisted in AppSettings); survives restarts
package com.flames.flamecast.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.flames.flamecast.data.Artist

@Composable
fun ArtistList(
    artists: List<Artist>,
    artistPlayCounts: Map<String, Long>,
    imageUrl: (Artist) -> String?,
    isGridView: Boolean,
    onToggleView: () -> Unit,
    onArtistClick: (Artist) -> Unit,
    sortMode: SortOption,
    onSortChange: (SortOption) -> Unit,
) {
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
        LaunchedEffect(sortMode) {
        gridState.scrollToItem(0)
        listState.scrollToItem(0)
}

    val sorted = when (sortMode) {
        SortOption.ALPHABETICAL ->
            artists.sortedBy { it.name.lowercase() }
        SortOption.TOTAL_PLAYS ->
            artists.sortedWith(
                compareByDescending<Artist> { artistPlayCounts[it.id] ?: it.playCount ?: 0L }
                    .thenBy { it.name.lowercase() },
            )
        else -> artists.sortedBy { it.name.lowercase() }
    }

    Column(Modifier.fillMaxSize()) {
        FilterSortBar(
            current = sortMode,
            options = listOf(
                SortOption.ALPHABETICAL,
                SortOption.TOTAL_PLAYS,
            ),
            onSelected = onSortChange,
        )

        Box(Modifier.fillMaxSize()) {
            if (isGridView) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(110.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(sorted, key = { it.id }) { artist ->
                        ArtistGridCell(artist, imageUrl, onArtistClick)
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    listItems(sorted, key = { it.id }) { artist ->
                        ArtistListRow(artist, imageUrl, onArtistClick)
                    }
                }
            }

            // Floating view-toggle button, bottom-right
            IconButton(
                onClick = onToggleView,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = CircleShape,
                    ),
            ) {
                Icon(
                    if (isGridView) Icons.Filled.ViewList else Icons.Filled.GridView,
                    contentDescription = if (isGridView) "Switch to list" else "Switch to grid",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ArtistGridCell(
    artist: Artist,
    imageUrl: (Artist) -> String?,
    onClick: (Artist) -> Unit,
) {
    Column(
        Modifier
            .padding(12.dp)
            .clickable { onClick(artist) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ArtistAvatar(artist, imageUrl, size = 96.dp, placeholderSize = 36.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            artist.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun ArtistListRow(
    artist: Artist,
    imageUrl: (Artist) -> String?,
    onClick: (Artist) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick(artist) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtistAvatar(artist, imageUrl, size = 48.dp, placeholderSize = 20.sp)
        Spacer(Modifier.width(16.dp))
        Text(
            artist.name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${artist.albumCount} album" + if (artist.albumCount == 1) "" else "s",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Circular artist image; initial-letter placeholder when the server has none. */
@Composable
private fun ArtistAvatar(
    artist: Artist,
    imageUrl: (Artist) -> String?,
    size: androidx.compose.ui.unit.Dp,
    placeholderSize: androidx.compose.ui.unit.TextUnit,
) {
    val url = imageUrl(artist)
    if (url != null) {
        AsyncImage(
            model = url,
            contentDescription = artist.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape),
        )
    } else {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                artist.name.take(1).uppercase(),
                fontSize = placeholderSize,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
