// MainActivity.kt — v0.5.1
// v0.5.0: ArtistPage navigation
// v0.5.1: fix — removed redundant LaunchedEffect loadLibrary (auto-loads via ViewModel since v0.4.0);
//         fixes syntax error AND the startup "Add a server first" flicker
package com.flames.flamecast

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flames.flamecast.data.Album
import com.flames.flamecast.data.Artist
import com.flames.flamecast.data.ServerRepository
import com.flames.flamecast.ui.AppViewModel
import com.flames.flamecast.ui.screens.AlbumDetailScreen
import com.flames.flamecast.ui.screens.ArtistList
import com.flames.flamecast.ui.screens.ArtistPage
import com.flames.flamecast.ui.screens.LibraryScreen
import com.flames.flamecast.ui.screens.NowPlayingBar
import com.flames.flamecast.ui.screens.NowPlayingSheet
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
                var openAlbum by remember { mutableStateOf<Album?>(null) }
                var openArtist by remember { mutableStateOf<Artist?>(null) }
                var showSheet by remember { mutableStateOf(false) }
                var selectedTab by remember { mutableIntStateOf(0) }
                var artistGridMode by remember { mutableStateOf(true) }

                // NOTE: no manual loadLibrary kick-off here anymore —
                // AppViewModel auto-loads the library once the saved profile
                // arrives from DataStore (see AppViewModel v0.4.0+).

                Scaffold(bottomBar = {
                    NowPlayingBar(
                        nowPlaying = state.nowPlaying,
                        onToggle = vm::togglePlayPause,
                        onNext = vm::next,
                        onOpen = { showSheet = true },
                    )
                }) { pad ->
                    Box(Modifier.padding(pad)) {
                        when {
                            showSettings -> {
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
                                )
                            }
                            else -> {
                                Column(Modifier.fillMaxSize()) {
                                    openArtist?.let { artist ->
                                        val totalSongs = state.artistPageAlbums.sumOf { it.songCount }
                                        ArtistPage(
                                            artist = artist,
                                            albums = state.artistPageAlbums,
                                            info = state.artistPageInfo,
                                            imageUrl = artist.imageUrl?.takeIf { it.isNotBlank() }
                                                ?: artist.coverArt?.let { art ->
                                                    state.servers.active?.let { p -> servers.coverUrl(p, art) }
                                                },
                                            coverUrl = { coverArt ->
                                                state.servers.active?.let { p -> servers.coverUrl(p, coverArt) }
                                            },
                                            totalSongs = totalSongs,
                                            isLoading = state.artistPageLoading,
                                            onBack = { openArtist = null },
                                        )
                                    } ?: openAlbum?.let { album ->
                                        AlbumDetailScreen(
                                            album = album,
                                            songs = state.albumSongs,
                                            isLoading = state.albumLoading,
                                            coverUrl = state.servers.active?.let { p ->
                                                servers.coverUrl(p, album.coverArt)
                                            },
                                            playingSongId = state.nowPlaying.mediaId,
                                            onBack = { openAlbum = null },
                                            onPlayTrack = { songs, startIndex ->
                                                vm.playQueue(songs, startIndex)
                                            },
                                        )
                                    } ?: run {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            IconButton(onClick = { showSettings = true }) {
                                                Icon(Icons.Filled.Settings, contentDescription = "Settings")
                                            }
                                        }
                                        TabRow(selectedTabIndex = selectedTab) {
                                            Tab(
                                                selected = selectedTab == 0,
                                                onClick = { selectedTab = 0 },
                                                text = { Text("Albums") },
                                            )
                                            Tab(
                                                selected = selectedTab == 1,
                                                onClick = { selectedTab = 1 },
                                                text = { Text("Album Artists") },
                                            )
                                        }
                                        when (selectedTab) {
                                            0 -> LibraryScreen(
                                                state = state,
                                                coverUrl = { state.servers.active?.let { p -> servers.coverUrl(p, it) } },
                                                onAlbumClick = { album: Album ->
                                                    vm.loadAlbum(album.id)
                                                    openAlbum = album
                                                },
                                                onSearch = vm::search,
                                            )
                                            1 -> ArtistList(
                                                artists = state.artists,
                                                imageUrl = { artist: Artist ->
                                                    artist.imageUrl?.takeIf { it.isNotBlank() }
                                                        ?: artist.coverArt?.let { art ->
                                                            state.servers.active?.let { p -> servers.coverUrl(p, art) }
                                                        }
                                                },
                                                isGridView = artistGridMode,
                                                onToggleView = { artistGridMode = !artistGridMode },
                                                onArtistClick = { artist: Artist ->
                                                    vm.loadArtistPage(artist.id)
                                                    openArtist = artist
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // The immersive sheet, floats over everything
                        if (showSheet) {
                            Box(Modifier.fillMaxSize()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.background,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    NowPlayingSheet(
                                        nowPlaying = state.nowPlaying,
                                        controller = vm.controller,
                                        onClose = { showSheet = false },
                                    )
                                }
                            }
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
