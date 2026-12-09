// LibraryScreen.kt — v0.2.1
// v0.1.1: removed — search bar deleted per product decision; albums-only wall
// v0.2.0: FilterSortBar — sort by alphabet / total plays / release date
// v0.2.1: fix — full-file clean paste; wall uses state.albums (full library, not recent page)
package com.flames.flamecast.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.flames.flamecast.data.Album
import com.flames.flamecast.ui.UiState

/**
 * Dark, art-first library. Each cell is basically the cover with the
 * album name whispering underneath — no cards, no chrome, just the wall.
 */
@Composable
fun LibraryScreen(
    state: UiState,
    coverUrl: (String?) -> String?,
    onAlbumClick: (Album) -> Unit,
) {
    var sortMode by rememberSaveable { mutableStateOf(SortOption.ALPHABETICAL) }

    val gridState = rememberLazyGridState()
    LaunchedEffect(sortMode) {                       // ← ADD these three lines
        gridState.animateScrollToItem(0)
    }

    Column(Modifier.fillMaxSize()) {
        FilterSortBar(
            current = sortMode,
            options = listOf(
                SortOption.ALPHABETICAL,
                SortOption.TOTAL_PLAYS,
                SortOption.RELEASE_DATE,
            ),
            onSelected = { sortMode = it },
        )

        if (state.error != null) {
            Text(
                state.error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp),
            )
        }

        if (state.albums.isNotEmpty()) {
            val sorted = when (sortMode) {
                SortOption.ALPHABETICAL ->
                    state.albums.sortedBy { it.name.lowercase() }
                SortOption.TOTAL_PLAYS ->
                    state.albums.sortedWith(
                        compareByDescending<Album> { it.playCount ?: 0L }
                            .thenBy { it.name.lowercase() },
                    )
                SortOption.RELEASE_DATE ->
                    state.albums.sortedWith(
                        compareByDescending<Album> { it.releaseDate?.year ?: it.year ?: 0 }
                            .thenBy { it.name.lowercase() },
                    )
            }
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(140.dp),
            ) {
                items(sorted, key = { it.id }) { album ->
                    AlbumCell(album, coverUrl, onAlbumClick)
                }
            }
        } else if (!state.isLoading) {
            Text("No albums yet — check server settings", modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun AlbumCell(album: Album, coverUrl: (String?) -> String?, onClick: (Album) -> Unit) {
    Column(
        Modifier.padding(8.dp).clickable { onClick(album) },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AsyncImage(
            model = coverUrl(album.coverArt),
            contentDescription = album.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.aspectRatio(1f).fillMaxWidth(),
        )
        Text(album.name, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        Text(
            album.artist ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
