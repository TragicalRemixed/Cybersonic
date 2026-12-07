// MainActivity.kt — v0.1.1
// v0.1.0: feature — settings screen wired in
// v0.1.1: fix — apply Scaffold insets padding to SettingsScreen too (was hidden under status bar)
package com.flames.flamecast

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flames.flamecast.data.Album
import com.flames.flamecast.data.ServerRepository
import com.flames.flamecast.ui.AppViewModel
import com.flames.flamecast.ui.screens.LibraryScreen
import com.flames.flamecast.ui.screens.NowPlayingBar
import com.flames.flamecast.ui.screens.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            ForcedDark {
                val vm: AppViewModel = viewModel()
                val state by vm.ui.collectAsState()
                val servers = ServerRepository(applicationContext)
                var showSettings by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) { vm.loadLibrary() }

                Scaffold(bottomBar = {
                    NowPlayingBar(
                        controller = vm.controller,
                        title = "Nothing playing",
                        artist = null,
                        coverUrl = null, // wired to controller metadata in Part 3
                    )
                }) { pad ->
                    if (showSettings) {
                        SettingsScreen(
                            servers = state.servers,
                            testMessage = state.testMessage,
                            onTest = { profile -> vm.testServer(profile) },
                            onSave = { profiles, active ->
                                vm.saveServers(profiles, active)
                                vm.loadLibrary()
                                showSettings = false
                            },
                            onClose = { showSettings = false },
                            modifier = Modifier.padding(pad),
                        )
                    } else {
                        Column(Modifier.padding(pad)) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = { showSettings = true }) {
                                    Icon(Icons.Filled.Settings, contentDescription = "Settings")
                                }
                            }
                            LibraryScreen(
                                state = state,
                                coverUrl = { state.servers.active?.let { p -> servers.coverUrl(p, it) } },
                                onAlbumClick = { _: Album ->
                                    // TODO Part 3: album detail + enqueue tracks
                                },
                                onSearch = vm::search,
                            )
                        }
                    }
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
