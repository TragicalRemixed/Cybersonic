package com.flames.flamecast

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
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
import com.flames.flamecast.ui.theme.CyberTypography

// Palette derived from the user's cyberpunk moodboard:
// #000000 base, #c5003c crimson, #880425 deep wine, #f3e600 acid yellow, #55ead4 neon teal
private val CyberBlack = Color(0xFF000000)
private val CyberSurface = Color(0xFF0A0A0C)     // near-black, subtle lift
private val CyberSurfaceHigh = Color(0xFF131318)  // cards/player bar
private val CyberPink = Color(0xFFC5003C)        // crimson
private val CyberPinkDim = Color(0xFF880425)      // deep wine (containers)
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

class MainActivity : ComponentActivity(), ImageLoaderFactory {
    
    private val appSettings by lazy { com.flames.flamecast.data.AppSettings(this) }

    /** COVER CACHE: 250 MB of album art on disk. Because auth URLs are now
     *  stable (ServerProfile.kt change), a cover downloaded once is reused
     *  forever — including when the server is unreachable. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("covers"))
                    .maxSizeBytes(250L * 1024 * 1024)
                    .build()
            }
            .respectCacheHeaders(false)   // Subsonic serves no cache headers; force retention
            .build()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            FlamecastTheme {
                val vm: AppViewModel = viewModel()
                val state by vm.ui.collectAsState()
                val servers = ServerRepository(applicationContext)

                // Navigation survives rotation: IDs are saved, objects resurrected.
                var openAlbumId by rememberSaveable { mutableStateOf<String?>(null) }
                var openArtistId by rememberSaveable { mutableStateOf<String?>(null) }
                var showSheet by rememberSaveable { mutableStateOf(false) }

                val openAlbum = openAlbumId?.let { id -> state.albums.firstOrNull { it.id == id } }
                val openArtist = openArtistId?.let { id -> state.artists.firstOrNull { it.id == id } }

                // Tabs: 0 = Artists, 1 = Albums, 2 = Settings
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }
                var artistGridMode by rememberSaveable { mutableStateOf(true) }

                // Artist sort: persisted in AppSettings, survives app restarts
                var artistSortName by rememberSaveable { mutableStateOf(appSettings.artistSort) }

                // Back stack, manually: close topmost thing first.
                // Peel order: Now Playing sheet > Album page > Artist page > exit app.
                // (Last enabled BackHandler wins.)
                BackHandler(enabled = showSheet) { showSheet = false }
                BackHandler(enabled = openArtist != null) { openArtistId = null }
                BackHandler(enabled = openAlbum != null) { openAlbumId = null }

                // NOTE: library auto-loads via AppViewModel once the saved profile
                // arrives from DataStore (see AppViewModel v0.7.0+: offline-first).

                Scaffold(bottomBar = {
                    NowPlayingBar(
                        nowPlaying = state.nowPlaying,
                        onToggle = vm::togglePlayPause,
                        onNext = vm::next,
                        onOpen = { showSheet = true },
                    )
                }) { pad ->
                    Box(Modifier.padding(pad)) {
                        Column(Modifier.fillMaxSize()) {
                            // ALBUM detail wins the screen if set (opened from artist
                            // page or albums wall) so it renders on top of the artist.
                            openAlbum?.let { album ->
                                AlbumDetailScreen(
                                    album = album,
                                    songs = state.albumSongs,
                                    isLoading = state.albumLoading,
                                    coverUrl = state.servers.active?.let { p ->
                                        servers.coverUrl(p, album.coverArt)
                                    },
                                    playingSongId = state.nowPlaying.mediaId,
                                    downloadState = state.downloads[album.id],
                                    onDownload = { vm.downloadAlbum(album.id) },
                                    onRemoveDownload = { vm.removeDownloads(album.id) },
                                    onBack = { openAlbumId = null },
                                    onPlayTrack = { songs, startIndex ->
                                        vm.playQueue(songs, startIndex)
                                    },
                                )
                            } ?: openArtist?.let { artist ->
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
                                    totalSongs = state.artistPageAlbums.sumOf { it.songCount },
                                    isLoading = state.artistPageLoading,
                                    onBack = { openArtistId = null },
                                    onAlbumClick = { album: Album ->
                                        vm.loadAlbum(album.id)
                                        openAlbumId = album.id
                                    },
                                )
                            } ?: run {
                                // Main browsing UI: tabs only, no header row.
                                Column(Modifier.fillMaxSize()) {
                                    TabRow(
                                        selectedTabIndex = selectedTab,
                                        modifier = Modifier.padding(top = 4.dp),
                                    ) {
                                        Tab(
                                            selected = selectedTab == 0,
                                            onClick = { selectedTab = 0 },
                                            text = { Text("Artists") },
                                        )
                                        Tab(
                                            selected = selectedTab == 1,
                                            onClick = { selectedTab = 1 },
                                            text = { Text("Albums") },
                                        )
                                        Tab(
                                            selected = selectedTab == 2,
                                            onClick = {
                                                selectedTab = 2
                                                vm.clearTestMessage()
                                            },
                                            text = { Text("Settings") },
                                        )
                                    }
                                    when (selectedTab) {
                                        0 -> ArtistList(
                                            artists = state.artists,
                                            artistPlayCounts = state.artistPlayCounts,
                                            imageUrl = { artist: Artist ->
                                                artist.imageUrl?.takeIf { it.isNotBlank() }
                                                    ?: artist.coverArt?.let { art ->
                                                        state.servers.active?.let { p -> servers.coverUrl(p, art) }
                                                    }
                                            },
                                            isGridView = artistGridMode,
                                            onToggleView = { artistGridMode = !artistGridMode },
                                            sortMode = if (artistSortName == "ALPHABETICAL")
                                                com.flames.flamecast.ui.screens.SortOption.ALPHABETICAL
                                            else
                                                com.flames.flamecast.ui.screens.SortOption.TOTAL_PLAYS,
                                            onSortChange = { mode ->
                                                artistSortName = mode.name
                                                appSettings.artistSort = mode.name
                                            },
                                            onArtistClick = { artist: Artist ->
                                                vm.loadArtistPage(artist.id)
                                                openArtistId = artist.id
                                            },
                                        )
                                        1 -> LibraryScreen(
                                            state = state,
                                            coverUrl = { state.servers.active?.let { p -> servers.coverUrl(p, it) } },
                                            onAlbumClick = { album: Album ->
                                                vm.loadAlbum(album.id)
                                                openAlbumId = album.id
                                            },
                                        )
                                        2 -> SettingsScreen(
                                            servers = state.servers,
                                            testMessage = state.testMessage,
                                            onTest = { profile -> vm.testServer(profile) },
                                            onSave = { profiles, active ->
                                                vm.saveServers(profiles, active)
                                                vm.loadLibrary()
                                                selectedTab = 0
                                            },
                                            onClose = { selectedTab = 0 },
                                            cacheSizeGb = appSettings.cacheSizeGb,
                                            onCacheSizeChange = { gb -> appSettings.cacheSizeGb = gb },
                                            vaultStats = state.vaultStats,
                                        )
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
    MaterialTheme(
        colorScheme = FlamecastColors,
        typography = CyberTypography,   // ← Share Tech Mono everywhere
        content = content,
    )
}
