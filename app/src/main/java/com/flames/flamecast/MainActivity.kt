// MainActivity.kt — v0.1.3
// v0.1.2: change — cyberpunk colorScheme (perfect black bg)
// v0.1.3: change — acid yellow primary, neon teal secondary/description text, crimson tertiary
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flames.flamecast.data.Album
import com.flames.flamecast.data.ServerRepository
import com.flames.flamecast.ui.AppViewModel
import com.flames.flamecast.ui.screens.LibraryScreen
import com.flames.flamecast.ui.screens.NowPlayingBar
import com.flames.flamecast.ui.screens.SettingsScreen

// Palette derived from the user's cyberpunk moodboard:
// #000000 base, #c5003c crimson, #880425 deep wine, #f3e600 acid yellow, #55ead4 neon teal
private val CyberBlack = Color(0xFF000000)
private val CyberSurface = Color(0xFF0A0A0C)     // near-black, subtle lift
private val CyberSurfaceHigh = Color(0xFF131318)  // cards/player bar
private val CyberPink = Color(0xFFC5003C)        // crimson
private val CyberPinkDim = Color(0xFF880425)     // deep wine (containers)
private val CyberYellow = Color(0xFFF3E600)      // acid yellow — PRIMARY
private val CyberTeal = Color(0xFF55EAD4)        // neon teal — secondary/description text
private val CyberWhite = Color(0xFFEAEAF0)       // main text, slightly cool white
private val CyberGray = Color(0xFF8A8A99)        // faded text

private val FlamecastColors = darkColorScheme(
    primary = CyberYellow,
    onPrimary = Color(0xFF1A1500),              // near-black text on yellow buttons
    primaryContainer = Color(0xFF6E5C00),
    onPrimaryContainer = CyberYellow,
    secondary = CyberTeal,
    onSecondary = Color(0xFF00201B),
    secondaryContainer = Color(0xFF12332E),
    onSecondaryContainer = CyberTeal,
    tertiary = CyberPink,
    onTertiary = Color.White,
    tertiaryContainer = CyberPinkDim,
    onTertiaryContainer = Color(0xFFFFD9DE),
    background = CyberBlack,
    onBackground = CyberWhite,
    surface = CyberBlack,
    onSurface = CyberWhite,
    surfaceVariant = CyberSurface,
    onSurfaceVariant = CyberTeal,              // ← descriptions, album artists, smaller text
    outline = Color(0xFF3A3A44),
    error = Color(0xFFFF5449),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            FlamecastTheme {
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
 * Art-first cyberpunk: perfect black (OLED), ACID YELLOW primary — the loud one.
 * Neon teal handles secondary/description text. Crimson chills in tertiary.
 */
@Composable
fun FlamecastTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = FlamecastColors, content = content)
}
