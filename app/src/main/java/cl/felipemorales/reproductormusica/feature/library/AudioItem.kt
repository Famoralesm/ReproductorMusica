package cl.felipemorales.reproductormusica.feature.library

import android.net.Uri

data class AudioItem(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val albumId: Long,
    val contentUri: Uri,
    val artworkUri: Uri?,
    val folderId: String,
    val folderName: String
)

data class AlbumItem(
    val id: Long,
    val title: String,
    val artist: String,
    val songCount: Int,
    val artworkUri: Uri?
)

data class ArtistItem(
    val id: Long,
    val name: String,
    val songCount: Int,
    val albumCount: Int
)

data class FolderItem(
    val id: String,
    val name: String,
    val songCount: Int,
    val artworkUri: Uri?
)

data class GenreItem(
    val id: Long,
    val name: String,
    val songCount: Int,
    val songIds: Set<Long> = emptySet()
)

data class LibraryUiState(
    val isLoading: Boolean = false,
    val songs: List<AudioItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val artists: List<ArtistItem> = emptyList(),
    val folders: List<FolderItem> = emptyList(),
    val genres: List<GenreItem> = emptyList(),
    val errorMessage: String? = null
)

enum class LibrarySection(val label: String) {
    SONGS("Canciones"),
    ALBUMS("Álbumes"),
    ARTISTS("Artistas"),
    FOLDERS("Carpetas"),
    GENRES("Géneros"),
    FAVORITES("Favoritos"),
    PLAYLISTS("Playlists")
}

fun Long.toTrackDuration(): String {
    val totalSeconds = (this / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
