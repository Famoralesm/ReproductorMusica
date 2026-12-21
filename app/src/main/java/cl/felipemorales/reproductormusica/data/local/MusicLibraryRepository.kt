package cl.felipemorales.reproductormusica.data.local

import kotlinx.coroutines.flow.Flow

class MusicLibraryRepository(
    private val dao: MusicLibraryDao
) {
    fun observeFavorites(): Flow<List<FavoriteEntity>> = dao.observeFavorites()
    fun observePlaylists(): Flow<List<PlaylistEntity>> = dao.observePlaylists()
    fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrackEntity>> =
        dao.observePlaylistTracks(playlistId)
    fun observeIsFavorite(songId: Long): Flow<Boolean> = dao.observeIsFavorite(songId)

    suspend fun addFavorite(song: FavoriteEntity) = dao.addFavorite(song)
    suspend fun removeFavorite(songId: Long) = dao.removeFavorite(songId)
    suspend fun removeSongFromAllPlaylists(songId: Long) = dao.removeSongFromAllPlaylists(songId)

    suspend fun createPlaylist(name: String): Long {
        require(name.isNotBlank()) { "El nombre de la playlist no puede estar vacío." }
        return dao.createPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        require(name.isNotBlank()) { "El nombre de la playlist no puede estar vacío." }
        dao.renamePlaylist(playlistId, name.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) = dao.deletePlaylist(playlistId)
    suspend fun addTrack(track: PlaylistTrackEntity) = dao.addTrack(track)
    suspend fun removeTrack(playlistId: Long, songId: Long) = dao.removeTrack(playlistId, songId)
    suspend fun swapTrackPositions(
        playlistId: Long,
        firstSongId: Long,
        secondSongId: Long,
        firstPosition: Int,
        secondPosition: Int
    ) = dao.swapTrackPositions(playlistId, firstSongId, secondSongId, firstPosition, secondPosition)
}
