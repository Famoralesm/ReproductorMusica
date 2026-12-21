package cl.felipemorales.reproductormusica.feature.library

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreAudioRepository(
    private val context: Context
) {
    @Suppress("DEPRECATION")
    suspend fun loadLibrary(): LibraryUiState = withContext(Dispatchers.IO) {
        val songs = mutableListOf<AudioItem>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val hasBucketColumns = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.ALBUM_ID)
            if (hasBucketColumns) {
                add(MediaStore.MediaColumns.BUCKET_ID)
                add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            } else {
                // En Android 8/9 usamos DATA solo para obtener el nombre de la carpeta.
                // Nunca abrimos ni reproducimos archivos mediante esta ruta.
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()
        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        try {
            context.contentResolver.query(
                collection, projection, selection, null, sortOrder
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val bucketIdColumn = if (hasBucketColumns) cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID) else -1
                val bucketNameColumn = if (hasBucketColumns) cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME) else -1
                val legacyPathColumn = if (!hasBucketColumns) cursor.getColumnIndex(MediaStore.Audio.Media.DATA) else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val albumId = cursor.getLong(albumIdColumn)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val artworkUri = if (albumId > 0L) {
                        android.net.Uri.parse("content://media/external/audio/albumart/$albumId")
                    } else null

                    val legacyParent = if (legacyPathColumn >= 0 && !cursor.isNull(legacyPathColumn)) {
                        File(cursor.getString(legacyPathColumn)).parentFile
                    } else null
                    val folderId = if (hasBucketColumns && bucketIdColumn >= 0 && !cursor.isNull(bucketIdColumn)) {
                        cursor.getLong(bucketIdColumn).toString()
                    } else {
                        legacyParent?.absolutePath ?: "unknown"
                    }
                    val folderName = if (hasBucketColumns && bucketNameColumn >= 0 && !cursor.isNull(bucketNameColumn)) {
                        cursor.getString(bucketNameColumn)
                    } else {
                        legacyParent?.name ?: "Carpeta no identificada"
                    }

                    songs += AudioItem(
                        id = id,
                        title = cursor.getString(titleColumn)?.takeIf(String::isNotBlank)
                            ?: "Título desconocido",
                        artist = cursor.getString(artistColumn)?.takeIf(String::isNotBlank)
                            ?.takeUnless { it == "<unknown>" } ?: "Artista desconocido",
                        album = cursor.getString(albumColumn)?.takeIf(String::isNotBlank)
                            ?.takeUnless { it == "<unknown>" } ?: "Álbum desconocido",
                        durationMs = cursor.getLong(durationColumn),
                        albumId = albumId,
                        contentUri = contentUri,
                        artworkUri = artworkUri,
                        folderId = folderId,
                        folderName = folderName
                    )
                }
            }

            val albums = songs.filter { it.albumId > 0L }
                .groupBy { it.albumId }
                .map { (id, tracks) ->
                    AlbumItem(id, tracks.first().album, tracks.first().artist, tracks.size, tracks.first().artworkUri)
                }
                .sortedBy { it.title.lowercase() }

            val artists = songs.groupBy { it.artist.lowercase() }
                .map { (_, tracks) ->
                    ArtistItem(
                        id = tracks.first().id,
                        name = tracks.first().artist,
                        songCount = tracks.size,
                        albumCount = tracks.map { it.albumId }.filter { it > 0L }.distinct().size
                    )
                }
                .sortedBy { it.name.lowercase() }

            val folders = songs.groupBy { it.folderId }
                .map { (id, tracks) ->
                    FolderItem(id, tracks.first().folderName, tracks.size, tracks.first().artworkUri)
                }
                .sortedBy { it.name.lowercase() }

            LibraryUiState(
                songs = songs,
                albums = albums,
                artists = artists,
                folders = folders,
                // Un fallo al consultar géneros no debe dejar inutilizable el resto de la biblioteca.
                genres = runCatching { loadGenres() }.getOrDefault(emptyList())
            )
        } catch (securityException: SecurityException) {
            LibraryUiState(errorMessage = "No tenemos permiso para leer tu música. Puedes habilitarlo desde los ajustes de la aplicación.")
        } catch (exception: Exception) {
            LibraryUiState(errorMessage = "No pudimos leer la biblioteca de audio. Intenta actualizarla.")
        }
    }

    private fun loadGenres(): List<GenreItem> {
        val genres = mutableListOf<GenreItem>()
        val collection = MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME)

        context.contentResolver.query(
            collection, projection, null, null,
            "${MediaStore.Audio.Genres.NAME} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)

            while (cursor.moveToNext()) {
                val genreId = cursor.getLong(idColumn)
                val genreName = cursor.getString(nameColumn)?.takeIf(String::isNotBlank)
                    ?: "Género desconocido"
                val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                val songIds = linkedSetOf<Long>()

                context.contentResolver.query(
                    membersUri,
                    arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                    null, null, null
                )?.use { members ->
                    val audioIdColumn = members.getColumnIndexOrThrow(MediaStore.Audio.Genres.Members.AUDIO_ID)
                    while (members.moveToNext()) {
                        songIds += members.getLong(audioIdColumn)
                    }
                }

                if (songIds.isNotEmpty()) {
                    genres += GenreItem(genreId, genreName, songIds.size, songIds)
                }
            }
        }
        return genres
    }
}
