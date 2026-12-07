// AppViewModel.kt — v0.1.1
// v0.1.0: feature — ping test (testServer + testMessage) ... edit was lost in transit
// v0.1.1: full clean paste WITH testServer/testMessage included, no manual edits needed
package com.flames.flamecast.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.flames.flamecast.data.*
import com.flames.flamecast.playback.songToMediaItem
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

data class UiState(
    val servers: ServersState = ServersState(emptyList(), 0),
    val artists: List<Artist> = emptyList(),
    val recentAlbums: List<Album> = emptyList(),
    val searchResults: SubsonicResponse.Body.SearchResult3? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val testMessage: String? = null,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val servers = ServerRepository(app)
    private val music = MusicRepository(servers)

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    var controller: MediaController? = null
        private set

    init {
        viewModelScope.launch {
            servers.state.collect { s ->
                _ui.value = _ui.value.copy(servers = s)
            }
        }
        viewModelScope.launch { buildController() }
    }

    private suspend fun buildController() {
        val token = SessionToken(getApplication(), android.content.ComponentName(getApplication(), com.flames.flamecast.playback.PlaybackService::class.java))
        val c = MediaController.Builder(getApplication(), token).buildAsync().await()
        MoreExecutors.directExecutor()
        controller = c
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
                    "✓ Connected — Navidrome v${body.version ?: "?"}"
                } else {
                    "✗ Server says: ${body.error?.message ?: "auth failed"}"
                }
            )
        } catch (e: Exception) {
            _ui.value = _ui.value.copy(testMessage = "✗ ${e.message ?: "Connection failed"}")
        }
    }

    fun loadLibrary() = viewModelScope.launch {
        val (profile, api) = try { requireApi() } catch (e: Exception) {
            _ui.value = _ui.value.copy(error = "Add a server first"); return@launch
        }
        _ui.value = _ui.value.copy(isLoading = true, error = null)
        try {
            val artists = api.getArtists().body.artists?.index.orEmpty().flatMap { it.artist }
            val recent = api.getAlbumList2(type = "recent").body.albums?.album.orEmpty()
            _ui.value = _ui.value.copy(artists = artists, recentAlbums = recent, isLoading = false)
        } catch (e: Exception) {
            _ui.value = _ui.value.copy(isLoading = false, error = e.message)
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
    fun playQueue(profile: ServerProfile, songs: List<Song>, startIndex: Int = 0) {
        val items = songs.map { songToMediaItem(servers.streamUrl(profile, it.id), it) }
        controller?.run {
            setMediaItems(items, startIndex, 0)
            prepare()
            play()
        }
    }

    fun addToQueue(profile: ServerProfile, song: Song) {
        controller?.addMediaItem(songToMediaItem(servers.streamUrl(profile, song.id), song))
    }

    override fun onCleared() {
        controller?.release()
        super.onCleared()
    }
}
