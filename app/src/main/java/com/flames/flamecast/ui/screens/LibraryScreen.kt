// LibraryScreen.kt — v0.1.1
// v0.1.0: search bar (non-functional, hardcoded empty value)
// v0.1.1: removed — search bar deleted per product decision; albums-only wall
package com.flames.flamecast.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
    if (state.error != null) {
        Text(
            state.error,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(16.dp),
        )
    }

    if (state.recentAlbums.isNotEmpty()) {
        LazyVerticalGrid(columns = GridCells.Adaptive(140.dp)) {
            items(state.recentAlbums, key = { it.id }) { album ->
                AlbumCell(album, coverUrl, onAlbumClick)
            }
        }
    } else if (!state.isLoading) {
        Text("No albums yet — check server settings", modifier = Modifier.padding(16.dp))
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
