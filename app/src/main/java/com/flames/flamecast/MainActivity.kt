package com.flames.flamecast

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flames.flamecast.data.Album
import com.flames.flamecast.data.ServerRepository
import com.flames.flamecast.ui.AppViewModel
import com.flames.flamecast.ui.screens.LibraryScreen
import com.flames.flamecast.ui.screens.NowPlayingBar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            ForcedDark {
                val vm: AppViewModel = viewModel()
                val state by vm.ui.collectAsState()
                val servers = ServerRepository(applicationContext)

                LaunchedEffect(Unit) { vm.loadLibrary() }

                Scaffold(bottomBar = {
                    NowPlayingBar(
                        controller = vm.controller,
                        title = "Nothing playing",
                        artist = null,
                        coverUrl = null, // wired to controller metadata in Part 2
                    )
                }) { pad ->
                    LibraryScreen(
                        state = state,
                        coverUrl = { state.servers.active?.let { p -> servers.coverUrl(p, it) } },
                        onAlbumClick = { album: Album ->
                            // TODO Part 2: navigate to AlbumDetailScreen and enqueue tracks
                        },
                        onSearch = vm::search,
                    )
                }
            }
        }
    }
}

/**
 * The vibe said dark and art-first — so dark it stays, wallpaper be damned.
 */
@Composable
fun ForcedDark(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(),
        content = content,
    )
}
