package cl.felipemorales.reproductormusica.feature.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import cl.felipemorales.reproductormusica.data.local.FavoriteEntity
import cl.felipemorales.reproductormusica.data.local.MusicDatabase
import cl.felipemorales.reproductormusica.data.local.MusicLibraryRepository
import cl.felipemorales.reproductormusica.data.local.PlaylistEntity
import cl.felipemorales.reproductormusica.data.local.PlaylistTrackEntity

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MediaStoreAudioRepository(application)
    private val musicRepository = MusicLibraryRepository(
        MusicDatabase.getInstance(application).musicLibraryDao()
    )

    val favoriteSongs: StateFlow<List<FavoriteEntity>> =
        musicRepository.observeFavorites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> =
        musicRepository.observePlaylists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    fun refreshLibrary() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            _uiState.value = repository.loadLibrary().copy(isLoading = false)
        }
    }

    fun observePlaylistTracks(playlistId: Long) = musicRepository.observePlaylistTracks(playlistId)

    fun toggleFavorite(song: AudioItem) {
        viewModelScope.launch {
            val exists = favoriteSongs.value.any { it.songId == song.id }
            if (exists) {
                musicRepository.removeFavorite(song.id)
            } else {
                musicRepository.addFavorite(
                    FavoriteEntity(
                        songId = song.id,
                        contentUri = song.contentUri.toString(),
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        durationMs = song.durationMs,
                        artworkUri = song.artworkUri?.toString()
                    )
                )
            }
        }
    }

    fun onSongDeleted(songId: Long) {
        viewModelScope.launch {
            musicRepository.removeFavorite(songId)
            musicRepository.removeSongFromAllPlaylists(songId)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { musicRepository.createPlaylist(name) }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch { musicRepository.renamePlaylist(playlistId, name) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { musicRepository.deletePlaylist(playlistId) }
    }

    fun addSongToPlaylist(playlistId: Long, song: AudioItem, position: Int) {
        viewModelScope.launch {
            musicRepository.addTrack(
                PlaylistTrackEntity(
                    playlistId = playlistId,
                    songId = song.id,
                    position = position,
                    contentUri = song.contentUri.toString(),
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    durationMs = song.durationMs,
                    artworkUri = song.artworkUri?.toString()
                )
            )
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { musicRepository.removeTrack(playlistId, songId) }
    }

    fun movePlaylistSong(playlistId: Long, tracks: List<PlaylistTrackEntity>, from: Int, to: Int) {
        if (from !in tracks.indices || to !in tracks.indices) return
        viewModelScope.launch {
            val moved = tracks[from]
            val displaced = tracks[to]
            musicRepository.swapTrackPositions(playlistId, moved.songId, displaced.songId, from, to)
        }
    }
}
