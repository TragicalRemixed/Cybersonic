package com.flames.flamecast.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.flames.flamecast.data.*
import com.flames.flamecast.playback.DownloadState
import com.flames.flamecast.playback.DownloadTracker
import com.flames.flamecast.playback.VaultStats
import com.flames.flamecast.playback.songToMediaItem
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

data class NowPlaying(
    val title: String = "Nothing playing",
    val artist: String? = null,
    val isPlaying: Boolean = false,
    val coverUrl: String? = null,
    val mediaId: String? = null,
)

data class UiState(
    val servers: ServersState = ServersState(emptyList(), 0),
    val artists: List<Artist> = emptyList(),
    val recentAlbums: List<Album> = emptyList(),
    val albums: List<Album> = emptyList(),                     // FULL library wall
    val artistPlayCounts: Map<String, Long> = emptyMap(),      // artistId -> summed album plays
    val searchResults: SubsonicResponse.Body.SearchResult3? = null,
    val albumSongs: List<Song> = emptyList(),
    val albumLoading: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val testMessage: String? = null,
    val nowPlaying: NowPlaying = NowPlaying(),
    // ArtistPage
    val artistPageAlbums: List<Album> = emptyList(),
    val artistPageInfo: ArtistInfo2? = null,
    val artistPageLoading: Boolean = false,
    // Downloads: albumId -> state (tracks downloaded / queued / overall)
    val downloads: Map<String, DownloadState> = emptyMap(),
    // Permanent download totals for the settings row (albums + bytes)
    val vaultStats: VaultStats = VaultStats(albums = 0, bytes = 0L),
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val servers = ServerRepository(app)
    private val music = MusicRepository(servers)

    /** THE NOTEBOOK — offline library storage. */
    private val db by lazy { CybersonicDatabase.get(app) }

    /** mediaId -> authenticated cover URL, built when a queue is enqueued */
    private val coverMap = mutableMapOf<String, String>()

    /** Guards against re-loading the library on every DataStore emission */
    private var libraryLoadedForProfile: ServerProfile? = null

    /** DOWNLOADS — the foreman. App-wide singleton by lazy init. */
    private val downloads by lazy { DownloadTracker(getApplication()) }

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    var controller: MediaController? = null
        private set

    init {
        viewModelScope.launch {
            servers.state.collect { s ->
                _ui.value = _ui.value.copy(servers = s)

                val active = s.active
                if (active != null && active.baseUrl.isNotBlank() &&
                    active != libraryLoadedForProfile) {
                    libraryLoadedForProfile = active

                    // STEP 1: show whatever is saved on disk, RIGHT NOW.
                    loadFromNotebook(active)

                    // STEP 2: try the server for fresh data.
                    //         Offline? It fails silently — Step 1's data stays on screen.
                    loadLibrary()
                }
            }
        }
        viewModelScope.launch { buildController() }

        // Flush any scrobbles queued while offline (best-effort, background thread).
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.flames.flamecast.playback.ScrobbleFlusher.flush(getApplication())
        }

        // Subscribe to download progress -> UiState.downloads
        downloads.addListener { states ->
            _ui.value = _ui.value.copy(downloads = states.associateBy { it.id })
            // Also refresh the vault totals for the settings row (album count + bytes).
            _ui.value = _ui.value.copy(vaultStats = downloads.vaultStats())
        }
    }

    /** Read the saved library from the phone's disk into the screen state. Instant. */
    private suspend fun loadFromNotebook(profile: ServerProfile) {
        val sk = serverKeyOf(profile)
        val dao = db.libraryDao()
        if (dao.countAlbums(sk) == 0) return   // cold install — nothing saved yet

        val savedArtists = dao.loadArtists(sk).map { it.toModel() }
        val savedAlbums = dao.loadAlbums(sk).map { it.toModel() }

        // Artist play counts, derived the same way the online path does it
        val playCounts = mutableMapOf<String, Long>()
        savedAlbums.forEach { album ->
            val aid = album.artistId ?: return@forEach
            playCounts[aid] = (playCounts[aid] ?: 0L) + (album.playCount ?: 0L)
        }

        _ui.value = _ui.value.copy(
            artists = savedArtists,
            albums = savedAlbums,
            artistPlayCounts = playCounts,
            isLoading = false,
            error = null,
        )
    }

    private suspend fun buildController() {
        val token = SessionToken(getApplication(), android.content.ComponentName(getApplication(), com.flames.flamecast.playback.PlaybackService::class.java))
        val c = MediaController.Builder(getApplication(), token).buildAsync().await()
        MoreExecutors.directExecutor()
        controller = c

        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                updateNowPlaying(mediaItem)
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _ui.value = _ui.value.copy(nowPlaying = _ui.value.nowPlaying.copy(isPlaying = isPlaying))
            }
        }
        c.addListener(listener)
        updateNowPlaying(c.currentMediaItem)
    }

    private fun updateNowPlaying(item: MediaItem?) {
        val md: MediaMetadata? = item?.mediaMetadata
        _ui.value = _ui.value.copy(
            nowPlaying = NowPlaying(
                title = md?.title?.toString() ?: "Nothing playing",
                artist = md?.artist?.toString(),
                isPlaying = controller?.isPlaying ?: false,
                coverUrl = item?.mediaId?.let { coverMap[it] },
                mediaId = item?.mediaId,
            )
        )
    }

    private fun requireApi(): Pair<ServerProfile, SubsonicApi> {
        val p = _ui.value.servers.active ?: throw IllegalStateException("No active server profile")
        return p to music.api(p)
    }

    fun saveServers(profiles: List<ServerProfile>, active: Int) = viewModelScope.launch {
        servers.save(profiles, active)
    }

    fun testServer(profile: ServerProfile) = viewModelScope.launch {
        _ui.value = _ui.value.copy(testMessage = "Testing ${profile.name}...")
        try {
            val body = music.api(profile).ping().body
            _ui.value = _ui.value.copy(
                testMessage = if (body.status == "ok") {
                    "✓ Connected (Subsonic API v${body.version ?: "?"})"
                } else {
                    "✗ Server says: ${body.error?.message ?: "auth failed"}"
                }
            )
        } catch (e: Exception) {
            _ui.value = _ui.value.copy(testMessage = "✗ ${e.message ?: "Connection failed"}")
        }
    }

    /** Reset stale ping text when the Settings tab is (re)opened. */
    fun clearTestMessage() {
        _ui.value = _ui.value.copy(testMessage = null)
    }

    fun loadLibrary() = viewModelScope.launch {
        val (profile, api) = try { requireApi() } catch (e: Exception) {
            _ui.value = _ui.value.copy(error = "Add a server first"); return@launch
        }
        _ui.value = _ui.value.copy(isLoading = true, error = null)
        try {
            val artists = api.getArtists().body.artists?.index.orEmpty().flatMap { it.artist }
            val recent = api.getAlbumList2(type = "recent").body.albums?.album.orEmpty()

            // Full library wall: page through getAlbumList2 until the server stops serving.
            val pageSize = 500
            val all = mutableListOf<Album>()
            var offset = 0
            while (true) {
                val page = api.getAlbumList2(
                    type = "alphabeticalByName",
                    size = pageSize,
                    offset = offset,
                ).body.albums?.album.orEmpty()
                if (page.isEmpty()) break
                all += page
                if (page.size < pageSize) break
                offset += pageSize
            }

            // Derive artist play counts from album play counts (artist index doesn't send them).
            val playCounts = mutableMapOf<String, Long>()
            all.forEach { album ->
                val aid = album.artistId ?: return@forEach
                val plays = album.playCount ?: 0L
                playCounts[aid] = (playCounts[aid] ?: 0L) + plays
            }

            _ui.value = _ui.value.copy(
                artists = artists,
                recentAlbums = recent,
                albums = all,
                artistPlayCounts = playCounts,
                isLoading = false,
            )

            // WRITE TO THE NOTEBOOK: save this fresh copy for next offline open.
            runCatching {
                val sk = serverKeyOf(profile)
                val dao = db.libraryDao()
                dao.clearArtists(sk)
                dao.clearAlbums(sk)
                dao.saveArtists(artists.map { it.toEntity(sk) })
                dao.saveAlbums(all.map { it.toEntity(sk) })
            }

            // Server's reachable again — flush any scrobbles queued while offline.
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.flames.flamecast.playback.ScrobbleFlusher.flush(getApplication())
            }

        } catch (e: Exception) {
            _ui.value = _ui.value.copy(isLoading = false, error = e.message)
        }
    }

    /**
     * Load an artist's page. NEW STRATEGY:
     *   1. INSTANTLY derive the discography from the saved album table
     *      (works 100% offline, covers every artist in your library)
     *   2. Then try the server for fresh info/bio; save the bio to the notebook.
     */
    fun loadArtistPage(artistId: String) = viewModelScope.launch {
        val profile = _ui.value.servers.active ?: return@launch

        // --- STEP 1: derive from notebook. Always runs, even offline. ---
        val sk = serverKeyOf(profile)
        val dao = db.libraryDao()
        val derived = dao.loadAlbumsByArtist(sk, artistId).map { it.toModel() }
        val savedBio = dao.loadBio(sk, artistId)?.let {
            ArtistInfo2(biography = it.biography, musicBrainzId = it.musicBrainzId, lastFmUrl = it.lastFmUrl)
        }
        if (derived.isNotEmpty()) {
            _ui.value = _ui.value.copy(
                artistPageAlbums = derived,
                artistPageInfo = savedBio,
                artistPageLoading = false,
            )
        } else {
            _ui.value = _ui.value.copy(artistPageLoading = true, artistPageAlbums = emptyList(), artistPageInfo = null)
        }

        // --- STEP 2: refresh from the server. Fails silently offline;
        //             the derived page from Step 1 stays on screen. ---
        try {
            val (_, api) = requireApi()
            val artistResp = api.getArtist(artistId)
            val infoResp = api.getArtistInfo2(artistId)
            val freshAlbums = artistResp.body.artist?.album.orEmpty()
            val info = infoResp.body.artistInfo

            _ui.value = _ui.value.copy(
                artistPageAlbums = freshAlbums,
                artistPageInfo = info,
                artistPageLoading = false,
            )

            // Save bio to the notebook (if the server gave us one)
            info?.let {
                runCatching {
                    dao.saveBio(
                        ArtistBioEntity(
                            key = "$sk|$artistId",
                            serverKey = sk,
                            artistId = artistId,
                            biography = it.biography,
                            lastFmUrl = it.lastFmUrl,
                            musicBrainzId = it.musicBrainzId,
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Offline or server hiccup: keep whatever Step 1 showed.
            _ui.value = _ui.value.copy(artistPageLoading = false)
        }
    }

    /**
     * Load an album's tracklist. NEW STRATEGY:
     *   1. Show saved tracklist from the notebook instantly (offline-safe)
     *   2. Fetch fresh from the server; save to the notebook on success.
     */
    fun loadAlbum(albumId: String) = viewModelScope.launch {
        val profile = _ui.value.servers.active ?: return@launch

        // --- STEP 1: notebook-first ---
        val sk = serverKeyOf(profile)
        val dao = db.libraryDao()
        val saved = dao.loadSongs(sk, albumId).map { it.toModel() }
        if (saved.isNotEmpty()) {
            _ui.value = _ui.value.copy(albumSongs = saved, albumLoading = false)
        } else {
            _ui.value = _ui.value.copy(albumLoading = true, albumSongs = emptyList())
        }

        // --- STEP 2: fresh fetch + write-behind ---
        try {
            val (_, api) = requireApi()
            val songs = api.getAlbum(albumId).body.album?.song.orEmpty()
            _ui.value = _ui.value.copy(albumSongs = songs, albumLoading = false)

            if (songs.isNotEmpty()) {
                runCatching {
                    dao.clearSongs(sk, albumId)
                    dao.saveSongs(songs.map { it.toEntity(sk, albumId) })
                }
            }
        } catch (_: Exception) {
            // Offline: keep the saved tracklist on screen.
            _ui.value = _ui.value.copy(albumLoading = false)
        }
    }

    fun search(query: String) = viewModelScope.launch {
        if (query.isBlank()) { _ui.value = _ui.value.copy(searchResults = null); return@launch }
        val (_, api) = try { requireApi() } catch (e: Exception) { return@launch }
        try {
            val r = api.search3(query).body.searchResult3
            _ui.value = _ui.value.copy(searchResults = r)
        } catch (_: Exception) {}
    }

    /** Play a list of songs starting at index startIndex. Gapless by default. */
    fun playQueue(songs: List<Song>, startIndex: Int = 0) {
        val profile = _ui.value.servers.active ?: return
        coverMap.clear()
        // Prefer the ALBUM-level cover id for every song's cover: that's the URL
        // the album page renders (so what Coil has cached and prefetched at vault
        // time). Fall back to the song's own coverArt if the album id is unknown.
        val albumCoverByAlbum = _ui.value.albums.associate { it.id to it.coverArt }
        songs.forEach { song ->
            val albumArt = albumCoverByAlbum[song.parent ?: ""]  // Song.parent = album id on Navidrome
            val art = albumArt ?: song.coverArt
            art?.let { a -> servers.coverUrl(profile, a)?.let { coverMap[song.id] = it } }
        }
        val items = songs.map { songToMediaItem(servers.streamUrl(profile, it.id), servers.scrobbleUrl(profile, it.id), it) }
        controller?.run {
            setMediaItems(items, startIndex, 0)
            prepare()
            play()
        }
    }

    fun togglePlayPause() {
        controller?.run { if (isPlaying) pause() else play() }
    }

    /** Download every track of an album into the pinned vault (offline forever). */
    fun downloadAlbum(albumId: String) {
        val profile = _ui.value.servers.active ?: return
        val songs = _ui.value.albumSongs
        if (songs.isEmpty()) return
        val items = songs.map { songToMediaItem(servers.streamUrl(profile, it.id), servers.scrobbleUrl(profile, it.id), it) }
        downloads.downloadAlbum(albumId, items)

        // VAULT = tracks + cover. Prefetch the album cover into Coil's disk cache
        // now (while we likely still have network), so it renders offline later.
        // Without this, the cover is only cached if the user happened to view it.
        val album = _ui.value.albums.firstOrNull { it.id == albumId }
        val coverUrls = buildList {
            album?.coverArt?.let { servers.coverUrl(profile, it) }?.let { add(it) }
            songs.mapNotNull { s -> s.coverArt?.let { servers.coverUrl(profile, it) } }.let { addAll(it) }
        }.distinct()
        if (coverUrls.isNotEmpty()) {
            val ctx = getApplication<Application>()
            coverUrls.forEach { url ->
                coil.request.ImageRequest.Builder(ctx)
                    .data(url)
                    .build()
                    .let { req -> coil.Coil.imageLoader(ctx).enqueue(req) }
            }
        }
    }

    /** Remove an album's downloads (free the vault space). */
    fun removeDownloads(albumId: String) {
        downloads.removeAlbum(albumId)
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        controller?.seekToPreviousMediaItem()
    }

    override fun onCleared() {
        controller?.release()
        super.onCleared()
    }
}
