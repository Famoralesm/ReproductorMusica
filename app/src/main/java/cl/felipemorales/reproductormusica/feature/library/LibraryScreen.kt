package cl.felipemorales.reproductormusica.feature.library

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackground
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackgroundViolet
import cl.felipemorales.reproductormusica.ui.theme.PlayerAccentViolet
import cl.felipemorales.reproductormusica.ui.theme.PlayerOutline
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerSurface
import cl.felipemorales.reproductormusica.ui.theme.PlayerSurfaceElevated
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextSecondary
import cl.felipemorales.reproductormusica.ui.VibraLibreBackground
import cl.felipemorales.reproductormusica.ui.vibraMenuSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import cl.felipemorales.reproductormusica.data.local.FavoriteEntity
import cl.felipemorales.reproductormusica.data.local.PlaylistEntity
import cl.felipemorales.reproductormusica.data.local.PlaylistTrackEntity
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    modifier: Modifier = Modifier,
    onPlaySong: (AudioItem) -> Unit = {},
    onPlayQueue: (List<AudioItem>, Int) -> Unit = { queue, index ->
        queue.getOrNull(index)?.let(onPlaySong)
    },
    focusSongId: Long? = null
) {
    val context = LocalContext.current
    val libraryPreferences = remember(context) {
        context.getSharedPreferences("vibralibre_library_state", android.content.Context.MODE_PRIVATE)
    }
    val listState = rememberLazyListState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val uiState by viewModel.uiState.collectAsState()
    val favoriteSongs by viewModel.favoriteSongs.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    var selectedPlaylistId by rememberSaveable {
        mutableStateOf(libraryPreferences.getLong("selected_playlist_id", -1L).takeIf { it > 0L })
    }
    var addingSongs by rememberSaveable { mutableStateOf(false) }
    var showPlaylistEditor by rememberSaveable { mutableStateOf(false) }
    var editingPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var playlistName by rememberSaveable { mutableStateOf("") }
    var playlistToDelete by remember { mutableStateOf<PlaylistEntity?>(null) }
    val playlistTracksFlow = remember(selectedPlaylistId) {
        selectedPlaylistId?.let(viewModel::observePlaylistTracks) ?: flowOf<List<PlaylistTrackEntity>>(emptyList())
    }
    val playlistTracks by playlistTracksFlow.collectAsState(initial = emptyList())
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    var selectedSection by rememberSaveable {
        mutableStateOf(
            runCatching {
                LibrarySection.valueOf(libraryPreferences.getString("selected_section", LibrarySection.SONGS.name) ?: LibrarySection.SONGS.name)
            }.getOrDefault(LibrarySection.SONGS)
        )
    }
    LaunchedEffect(selectedPlaylistId) {
        libraryPreferences.edit().putLong("selected_playlist_id", selectedPlaylistId ?: -1L).apply()
    }
    LaunchedEffect(selectedSection) {
        libraryPreferences.edit().putString("selected_section", selectedSection.name).apply()
    }
    LaunchedEffect(playlists, selectedPlaylistId) {
        if (selectedPlaylistId != null && playlists.isNotEmpty() && playlists.none { it.playlistId == selectedPlaylistId }) {
            selectedPlaylistId = null
        }
    }
    var selectedArtistName by rememberSaveable { mutableStateOf<String?>(null) }
    var songSearchQuery by rememberSaveable { mutableStateOf("") }
    val visibleSongs = remember(uiState.songs, songSearchQuery) {
        val query = songSearchQuery.trim()
        if (query.isEmpty()) uiState.songs else uiState.songs.filter { song ->
            song.title.contains(query, ignoreCase = true) ||
                song.artist.contains(query, ignoreCase = true) ||
                song.album.contains(query, ignoreCase = true)
        }
    }
    var selectedArtistAlbum by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAlbumId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedGenreId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(focusSongId, uiState.songs, uiState.isLoading, hasPermission) {
        if (focusSongId == null || !hasPermission || uiState.isLoading) return@LaunchedEffect

        if (selectedSection != LibrarySection.SONGS) {
            selectedSection = LibrarySection.SONGS
            snapshotFlow { selectedSection }.first { it == LibrarySection.SONGS }
        }

        val targetIndex = uiState.songs.indexOfFirst { it.id == focusSongId }
        if (targetIndex < 0) return@LaunchedEffect

        if (songSearchQuery.isNotEmpty()) {
            songSearchQuery = ""
            snapshotFlow { visibleSongs.any { it.id == focusSongId } }.first { it }
        }

        snapshotFlow { listState.layoutInfo.totalItemsCount }
            .first { itemCount -> itemCount >= uiState.songs.size + 3 }

        val targetLazyIndex = (3 + targetIndex).coerceAtMost(listState.layoutInfo.totalItemsCount - 1)
        val viewportHeight = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset
        val estimatedSongHeight = with(density) { 84.dp.roundToPx() }
        val centerOffset = ((viewportHeight - estimatedSongHeight) / 2).coerceAtLeast(0)
        listState.scrollToItem(targetLazyIndex, scrollOffset = -centerOffset)
    }
    LaunchedEffect(selectedSection) {
        selectedArtistName = null
        selectedArtistAlbum = null
        selectedAlbumId = null
        selectedFolderId = null
        selectedGenreId = null
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(hasPermission) {
        if (hasPermission) viewModel.refreshLibrary()
    }

    VibraLibreBackground(modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    cl.felipemorales.reproductormusica.ui.VibraLibreWordmark(
                        fontSize = 18.sp
                    )
                    Text(
                        text = "Tu biblioteca",
                        color = PlayerTextPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    color = PlayerSurfaceElevated,
                    border = androidx.compose.foundation.BorderStroke(1.dp, PlayerOutline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("♫", color = PlayerPrimary, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }

        if (!hasPermission) {
            item {
                PermissionCard {
                    permissionLauncher.launch(requiredAudioPermission())
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TU MÚSICA. SIN INTERRUPCIONES.",
                            color = PlayerTextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${uiState.songs.size} canciones en tu dispositivo",
                            color = PlayerTextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    TextButton(onClick = viewModel::refreshLibrary) {
                        Text("Actualizar", color = PlayerPrimary)
                    }
                }
            }

            stickyHeader {
                val menuShape = RoundedCornerShape(18.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PlayerBackground.copy(alpha = 0.97f), menuShape)
                        .clip(menuShape)
                        .padding(bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .vibraMenuSurface()
                            .clip(menuShape)
                            .padding(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LibrarySection.entries.forEach { section ->
                                val selected = selectedSection == section
                                Button(
                                    onClick = { selectedSection = section },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (selected) PlayerSurfaceElevated.copy(alpha = 0.92f) else PlayerSurface.copy(alpha = 0.72f),
                                        contentColor = if (selected) PlayerPrimary else PlayerTextSecondary
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(
                                        if (selected) 1.6.dp else 1.dp,
                                        Brush.linearGradient(
                                            listOf(PlayerPrimary.copy(alpha = if (selected) 1f else 0.72f), PlayerBackgroundViolet, PlayerAccentViolet, PlayerPrimary.copy(alpha = if (selected) 1f else 0.72f))
                                        )
                                    ),
                                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)
                                ) {
                                    Text(section.label, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    if (selectedSection == LibrarySection.SONGS) {
                        val searchShape = RoundedCornerShape(16.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .drawBehind {
                                    drawIntoCanvas { canvas ->
                                        val glowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                            color = PlayerPrimary.toArgb()
                                            style = android.graphics.Paint.Style.STROKE
                                            strokeWidth = 7.dp.toPx()
                                            maskFilter = android.graphics.BlurMaskFilter(
                                                9.dp.toPx(),
                                                android.graphics.BlurMaskFilter.Blur.NORMAL
                                            )
                                        }
                                        val inset = 4.dp.toPx()
                                        canvas.nativeCanvas.drawRoundRect(
                                            inset,
                                            inset,
                                            size.width - inset,
                                            size.height - inset,
                                            16.dp.toPx(),
                                            16.dp.toPx(),
                                            glowPaint
                                        )
                                    }
                                }
                                .clip(searchShape)
                                .background(PlayerBackground.copy(alpha = 0.98f), searchShape)
                                .border(
                                    androidx.compose.foundation.BorderStroke(
                                        1.6.dp,
                                        Brush.linearGradient(listOf(PlayerPrimary, PlayerBackgroundViolet, PlayerAccentViolet, PlayerPrimary))
                                    ),
                                    searchShape
                                )
                                .padding(2.dp)
                        ) {
                            BasicTextField(
                                value = songSearchQuery,
                                onValueChange = { songSearchQuery = it },
                                modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = PlayerTextPrimary),
                                cursorBrush = SolidColor(PlayerPrimary),
                                decorationBox = { innerTextField ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text("⌕", color = PlayerPrimary, style = MaterialTheme.typography.titleLarge)
                                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                            if (songSearchQuery.isEmpty()) {
                                                Text(
                                                    "Buscar canciones, artistas o álbumes",
                                                    color = PlayerTextSecondary,
                                                    maxLines = 1,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                            innerTextField()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
            if (uiState.isLoading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PlayerPrimary)
                    }
                }
            } else if (uiState.errorMessage != null) {
                item {
                    EmptyState(
                        "No pudimos cargar tu música",
                        uiState.errorMessage ?: "",
                        "Reintentar",
                        viewModel::refreshLibrary
                    )
                }
            } else {
                when (selectedSection) {
                    LibrarySection.SONGS -> {
                        if (visibleSongs.isEmpty()) {
                            item {
                                if (uiState.songs.isEmpty()) {
                                    EmptyState("Todavía no hay canciones", "No encontramos archivos de audio compatibles en la biblioteca multimedia del dispositivo.")
                                } else {
                                    EmptyState("No encontramos coincidencias", "Prueba con otro título, artista o álbum.")
                                }
                            }
                        } else {
                            items(visibleSongs, key = { it.id }) { song ->
                                val isFavorite = favoriteSongs.any { it.songId == song.id }
                                AudioRow(
                                    song.title, "${song.artist} · ${song.album}", song.artworkUri,
                                    song.durationMs.toTrackDuration(), onClick = { onPlaySong(song) },
                                    selected = song.id == focusSongId,
                                    trailingContent = {
                                        TextButton(onClick = { viewModel.toggleFavorite(song) }) {
                                            Text(if (isFavorite) "★" else "☆", color = if (isFavorite) PlayerPrimary else PlayerTextSecondary)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    LibrarySection.ALBUMS -> {
                        val albumId = selectedAlbumId
                        if (albumId == null) {
                            if (uiState.albums.isEmpty()) {
                                item { EmptyState("No encontramos álbumes", "Los álbumes aparecerán cuando los archivos tengan metadatos disponibles.") }
                            } else {
                                items(uiState.albums, key = { it.id }) { album ->
                                    AudioRow(
                                        album.title,
                                        "${album.artist} · ${album.songCount} canciones",
                                        album.artworkUri,
                                        onClick = { selectedAlbumId = album.id }
                                    )
                                }
                            }
                        } else {
                            val album = uiState.albums.firstOrNull { it.id == albumId }
                            val albumSongs = uiState.songs.filter { it.albumId == albumId }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { selectedAlbumId = null }) {
                                        Text("← Todos los álbumes", color = PlayerPrimary)
                                    }
                                    Text(
                                        album?.title ?: "Álbum",
                                        color = PlayerTextPrimary,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${albumSongs.size} canciones · ${album?.artist ?: "Artista desconocido"}",
                                        color = PlayerTextSecondary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (albumSongs.isNotEmpty()) {
                                        TextButton(onClick = { onPlayQueue(albumSongs, 0) }) {
                                            Text("▶ Reproducir álbum completo", color = PlayerPrimary)
                                        }
                                    }
                                }
                            }
                            if (albumSongs.isEmpty()) {
                                item { EmptyState("Álbum sin canciones", "No encontramos canciones disponibles para este álbum. Actualiza la biblioteca e inténtalo nuevamente.", "Actualizar", viewModel::refreshLibrary) }
                            } else {
                                items(albumSongs, key = { it.id }) { song ->
                                    AudioRow(
                                        song.title,
                                        song.artist,
                                        song.artworkUri,
                                        song.durationMs.toTrackDuration(),
                                        onClick = {
                                            val index = albumSongs.indexOfFirst { it.id == song.id }
                                            onPlayQueue(albumSongs, index)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    LibrarySection.ARTISTS -> {
                        val artistName = selectedArtistName
                        val albumName = selectedArtistAlbum
                        if (artistName == null) {
                            if (uiState.artists.isEmpty()) item { EmptyState("No encontramos artistas", "Los artistas aparecerán cuando los archivos tengan metadatos disponibles.") }
                            else items(uiState.artists, key = { it.id }) { artist ->
                                AudioRow(
                                    artist.name,
                                    "${artist.albumCount} álbumes · ${artist.songCount} canciones",
                                    null,
                                    onClick = { selectedArtistName = artist.name }
                                )
                            }
                        } else {
                            val artistSongs = uiState.songs.filter { it.artist.equals(artistName, ignoreCase = true) }
                            val albums = artistSongs.groupBy { it.album.ifBlank { "Sin álbum" } }.toList()
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = {
                                        if (albumName != null) selectedArtistAlbum = null
                                        else selectedArtistName = null
                                    }) {
                                        Text(if (albumName != null) "← Álbumes de $artistName" else "← Todos los artistas", color = PlayerPrimary)
                                    }
                                    Text(
                                        text = if (albumName == null) artistName else albumName,
                                        color = PlayerTextPrimary,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (albumName == null) "${albums.size} álbumes · ${artistSongs.size} canciones" else "Canciones del álbum",
                                        color = PlayerTextSecondary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            if (albumName == null) {
                                items(albums, key = { it.first }) { (album, songs) ->
                                    AudioRow(
                                        album,
                                        "${songs.size} canciones",
                                        songs.firstOrNull()?.artworkUri,
                                        onClick = { selectedArtistAlbum = album }
                                    )
                                }
                            } else {
                                val albumSongs = artistSongs.filter { (it.album.ifBlank { "Sin álbum" }) == albumName }
                                items(albumSongs, key = { it.id }) { song ->
                                    AudioRow(
                                        song.title,
                                        song.artist,
                                        song.artworkUri,
                                        song.durationMs.toTrackDuration(),
                                        onClick = {
                                            val index = albumSongs.indexOfFirst { it.id == song.id }
                                            onPlayQueue(albumSongs, index)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    LibrarySection.FOLDERS -> {
                        val folderId = selectedFolderId
                        if (folderId == null) {
                            if (uiState.folders.isEmpty()) {
                                item { EmptyState("No encontramos carpetas", "Las carpetas aparecerán cuando haya canciones disponibles en el almacenamiento multimedia.") }
                            } else {
                                items(uiState.folders, key = { it.id }) { folder ->
                                    AudioRow(
                                        folder.name,
                                        "${folder.songCount} canciones",
                                        folder.artworkUri,
                                        leadingSymbol = "▰",
                                        onClick = { selectedFolderId = folder.id }
                                    )
                                }
                            }
                        } else {
                            val folder = uiState.folders.firstOrNull { it.id == folderId }
                            val folderSongs = uiState.songs.filter { it.folderId == folderId }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { selectedFolderId = null }) {
                                        Text("← Todas las carpetas", color = PlayerPrimary)
                                    }
                                    Text(
                                        folder?.name ?: "Carpeta",
                                        color = PlayerTextPrimary,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("${folderSongs.size} canciones", color = PlayerTextSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (folderSongs.isEmpty()) {
                                item { EmptyState("Carpeta vacía", "No encontramos canciones disponibles en esta carpeta.") }
                            } else {
                                items(folderSongs, key = { it.id }) { song ->
                                    AudioRow(
                                        song.title,
                                        "${song.artist} · ${song.album}",
                                        song.artworkUri,
                                        song.durationMs.toTrackDuration(),
                                        onClick = {
                                            val index = folderSongs.indexOfFirst { it.id == song.id }
                                            onPlayQueue(folderSongs, index)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    LibrarySection.GENRES -> {
                        val genreId = selectedGenreId
                        if (genreId == null) {
                            if (uiState.genres.isEmpty()) {
                                item { EmptyState("No encontramos géneros", "Los géneros dependen de las etiquetas de los archivos y de la información que Android tenga indexada.") }
                            } else {
                                items(uiState.genres, key = { it.id }) { genre ->
                                    AudioRow(
                                        genre.name,
                                        "${genre.songCount} canciones",
                                        null,
                                        leadingSymbol = "♫",
                                        onClick = { selectedGenreId = genre.id }
                                    )
                                }
                            }
                        } else {
                            val genre = uiState.genres.firstOrNull { it.id == genreId }
                            val genreSongs = genre?.let { selected ->
                                uiState.songs.filter { it.id in selected.songIds }
                            }.orEmpty()
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { selectedGenreId = null }) {
                                        Text("← Todos los géneros", color = PlayerPrimary)
                                    }
                                    Text(
                                        genre?.name ?: "Género",
                                        color = PlayerTextPrimary,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("${genreSongs.size} canciones", color = PlayerTextSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (genreSongs.isEmpty()) {
                                item { EmptyState("No hay canciones disponibles", "Android reconoce este género, pero sus canciones ya no están disponibles en la biblioteca. Actualiza la biblioteca e inténtalo nuevamente.", "Actualizar", viewModel::refreshLibrary) }
                            } else {
                                items(genreSongs, key = { it.id }) { song ->
                                    AudioRow(
                                        song.title,
                                        "${song.artist} · ${song.album}",
                                        song.artworkUri,
                                        song.durationMs.toTrackDuration(),
                                        onClick = {
                                            val index = genreSongs.indexOfFirst { it.id == song.id }
                                            onPlayQueue(genreSongs, index)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    LibrarySection.FAVORITES -> {
                        if (favoriteSongs.isEmpty()) {
                            item { EmptyState("Todavía no tienes favoritos", "Marca una canción con la estrella para encontrarla rápidamente aquí.") }
                        } else {
                            items(favoriteSongs, key = { it.songId }) { favorite ->
                                val song = favorite.toAudioItem()
                                AudioRow(
                                    favorite.title, "${favorite.artist} · ${favorite.album}",
                                    favorite.artworkUri?.let { Uri.parse(it) }, favorite.durationMs.toTrackDuration(),
                                    onClick = {
                                        val index = favoriteSongs.indexOfFirst { it.songId == favorite.songId }
                                        onPlayQueue(favoriteSongs.map { it.toAudioItem() }, index)
                                    },
                                    trailingContent = {
                                        TextButton(onClick = { viewModel.toggleFavorite(song) }) {
                                            Text("★", color = PlayerPrimary)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    LibrarySection.PLAYLISTS -> {
                        if (selectedPlaylistId == null) {
                            item {
                                Button(
                                    onClick = { editingPlaylistId = null; playlistName = ""; showPlaylistEditor = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground)
                                ) { Text("＋ Nueva playlist", fontWeight = FontWeight.Bold) }
                            }
                            if (playlists.isEmpty()) {
                                item { EmptyState("Todavía no tienes playlists", "Crea una lista y agrega las canciones que quieras escuchar.") }
                            } else {
                                items(playlists, key = { it.playlistId }) { playlist ->
                                    AudioRow(
                                        playlist.name, "Lista personal",
                                        null, leadingSymbol = "♫",
                                        onClick = { selectedPlaylistId = playlist.playlistId; addingSongs = false },
                                        trailingContent = {
                                            Row {
                                                TextButton(onClick = {
                                                    editingPlaylistId = playlist.playlistId
                                                    playlistName = playlist.name
                                                    showPlaylistEditor = true
                                                }) { Text("Editar", color = PlayerPrimary) }
                                                TextButton(onClick = { playlistToDelete = playlist }) { Text("Eliminar", color = PlayerTextSecondary) }
                                            }
                                        }
                                    )
                                }
                            }
                        } else {
                            val selectedPlaylist = playlists.firstOrNull { it.playlistId == selectedPlaylistId }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { selectedPlaylistId = null; addingSongs = false }) { Text("← Todas las playlists", color = PlayerPrimary) }
                                    Text(selectedPlaylist?.name ?: "Playlist", color = PlayerTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { addingSongs = !addingSongs },
                                            colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground)
                                        ) { Text(if (addingSongs) "Terminar" else "＋ Agregar canciones") }
                                        TextButton(onClick = {
                                            selectedPlaylist?.let {
                                                editingPlaylistId = it.playlistId
                                                playlistName = it.name
                                                showPlaylistEditor = true
                                            }
                                        }) { Text("Renombrar", color = PlayerPrimary) }
                                        TextButton(onClick = { selectedPlaylist?.let { playlistToDelete = it } }) { Text("Eliminar", color = PlayerTextSecondary) }
                                    }
                                }
                            }
                            if (addingSongs) {
                                val availableSongs = uiState.songs.filterNot { song -> playlistTracks.any { it.songId == song.id } }
                                if (availableSongs.isEmpty()) item { EmptyState("No hay canciones nuevas", "Todas las canciones disponibles ya están en esta playlist.") }
                                else items(availableSongs, key = { it.id }) { song ->
                                    AudioRow(
                                        song.title, "${song.artist} · ${song.album}", song.artworkUri,
                                        song.durationMs.toTrackDuration(),
                                        onClick = {
                                            selectedPlaylistId?.let { viewModel.addSongToPlaylist(it, song, playlistTracks.size) }
                                            addingSongs = false
                                        },
                                        trailingContent = { Text("＋", color = PlayerPrimary, style = MaterialTheme.typography.titleLarge) }
                                    )
                                }
                            } else {
                                if (playlistTracks.isEmpty()) item { EmptyState("Playlist vacía", "Usa «Agregar canciones» para empezar a llenarla.") }
                                else items(playlistTracks, key = { it.songId }) { track ->
                                    val song = track.toAudioItem()
                                    val index = playlistTracks.indexOfFirst { it.songId == track.songId }
                                    AudioRow(
                                        track.title, "${track.artist} · ${track.album}",
                                        track.artworkUri?.let(Uri::parse), track.durationMs.toTrackDuration(),
                                        onClick = { onPlayQueue(playlistTracks.map { it.toAudioItem() }, index) },
                                        trailingContent = {
                                            Row {
                                                TextButton(onClick = { selectedPlaylistId?.let { viewModel.movePlaylistSong(it, playlistTracks, index, index - 1) } }, enabled = index > 0) { Text("↑", color = PlayerPrimary) }
                                                TextButton(onClick = { selectedPlaylistId?.let { viewModel.movePlaylistSong(it, playlistTracks, index, index + 1) } }, enabled = index < playlistTracks.lastIndex) { Text("↓", color = PlayerPrimary) }
                                                TextButton(onClick = { selectedPlaylistId?.let { viewModel.removeSongFromPlaylist(it, track.songId) } }) { Text("×", color = PlayerTextSecondary) }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "SIN ANUNCIOS · PRIVADO · TODO LOCAL",
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                color = PlayerTextSecondary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
    }

    if (showPlaylistEditor) {
        AlertDialog(
            onDismissRequest = { showPlaylistEditor = false },
            title = { Text(if (editingPlaylistId == null) "Crear playlist" else "Renombrar playlist") },
            text = {
                TextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    singleLine = true,
                    label = { Text("Nombre de la playlist") }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = playlistName.isNotBlank(),
                    onClick = {
                        val editingId = editingPlaylistId
                        if (editingId == null) viewModel.createPlaylist(playlistName)
                        else viewModel.renamePlaylist(editingId, playlistName)
                        showPlaylistEditor = false
                    }
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showPlaylistEditor = false }) { Text("Cancelar") } }
        )
    }

    playlistToDelete?.let { playlist ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text("Eliminar playlist") },
            text = { Text("¿Quieres eliminar «${playlist.name}»? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePlaylist(playlist.playlistId)
                    if (selectedPlaylistId == playlist.playlistId) selectedPlaylistId = null
                    playlistToDelete = null
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { playlistToDelete = null }) { Text("Cancelar") } }
        )
    }

}

@Composable
private fun PermissionCard(onRequestPermission: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = PlayerSurfaceElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, PlayerOutline)
    ) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("♫", color = PlayerPrimary, style = MaterialTheme.typography.displayMedium)
            Spacer(Modifier.height(14.dp))
            Text("Tu música comienza aquí", color = PlayerTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "VibraLibre necesita permiso para leer los archivos de audio de tu dispositivo. No copiamos ni enviamos tu música a ningún servidor.",
                color = PlayerTextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground)
            ) {
                Text("Permitir acceso a mi música", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmptyState(
    title: String,
    detail: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = PlayerSurfaceElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, PlayerOutline)
    ) {
        Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = PlayerTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(detail, color = PlayerTextSecondary, style = MaterialTheme.typography.bodyMedium)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onAction) { Text(actionLabel, color = PlayerPrimary) }
            }
        }
    }
}

@Composable
private fun AudioRow(
    title: String,
    subtitle: String,
    artworkUri: android.net.Uri?,
    duration: String? = null,
    leadingSymbol: String = "♫",
    onClick: () -> Unit = {},
    trailingContent: (@Composable () -> Unit)? = null,
    selected: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(if (selected) PlayerPrimary.copy(alpha = 0.22f) else PlayerSurface.copy(alpha = 0.66f), RoundedCornerShape(18.dp))
            .border(
                androidx.compose.foundation.BorderStroke(
                    if (selected) 2.2.dp else 1.dp,
                    Brush.linearGradient(listOf(PlayerPrimary, PlayerBackgroundViolet, PlayerAccentViolet, PlayerPrimary))
                ),
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AlbumArtwork(artworkUri, leadingSymbol)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = if (selected) PlayerPrimary else PlayerTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
            Text(subtitle, color = PlayerTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
        }
        if (duration != null) Text(duration, color = PlayerTextSecondary, style = MaterialTheme.typography.labelSmall)
        trailingContent?.invoke()
    }
}

@Composable
private fun AlbumArtwork(uri: android.net.Uri?, fallbackSymbol: String) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, uri) {
        value = if (uri == null) null else withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(stream, null, bounds)
                    val largestDimension = maxOf(bounds.outWidth, bounds.outHeight)
                    val sampleSize = if (largestDimension > 512) {
                        maxOf(1, largestDimension / 256)
                    } else 1
                    context.contentResolver.openInputStream(uri)?.use { imageStream ->
                        BitmapFactory.decodeStream(
                            imageStream,
                            null,
                            BitmapFactory.Options().apply { inSampleSize = sampleSize }
                        )
                    }
                }
            }.getOrNull()
        }
    }

    Surface(Modifier.size(58.dp), shape = RoundedCornerShape(12.dp), color = PlayerSurfaceElevated) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Carátula de álbum",
                contentScale = ContentScale.Crop
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                if (fallbackSymbol == "▰") {
                    androidx.compose.foundation.Canvas(Modifier.size(31.dp)) {
                        val folder = androidx.compose.ui.graphics.Path().apply {
                            moveTo(size.width * 0.08f, size.height * 0.28f)
                            lineTo(size.width * 0.40f, size.height * 0.28f)
                            lineTo(size.width * 0.52f, size.height * 0.42f)
                            lineTo(size.width * 0.92f, size.height * 0.42f)
                            quadraticTo(size.width * 0.98f, size.height * 0.42f, size.width * 0.96f, size.height * 0.52f)
                            lineTo(size.width * 0.88f, size.height * 0.84f)
                            quadraticTo(size.width * 0.87f, size.height * 0.92f, size.width * 0.78f, size.height * 0.92f)
                            lineTo(size.width * 0.13f, size.height * 0.92f)
                            quadraticTo(size.width * 0.04f, size.height * 0.92f, size.width * 0.05f, size.height * 0.82f)
                            close()
                        }
                        drawPath(folder, Brush.linearGradient(listOf(PlayerPrimary, PlayerAccentViolet)))
                        drawRoundRect(
                            Brush.linearGradient(listOf(PlayerPrimary, PlayerAccentViolet)),
                            topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.08f, size.height * 0.18f),
                            size = androidx.compose.ui.geometry.Size(size.width * 0.38f, size.height * 0.20f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                        )
                    }
                } else {
                    Text(fallbackSymbol, color = PlayerPrimary, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}

private fun requiredAudioPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

private fun hasAudioPermission(context: android.content.Context): Boolean =
    ContextCompat.checkSelfPermission(context, requiredAudioPermission()) == PackageManager.PERMISSION_GRANTED

private fun FavoriteEntity.toAudioItem() = AudioItem(
    id = songId,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    albumId = 0L,
    contentUri = Uri.parse(contentUri),
    artworkUri = artworkUri?.let(Uri::parse),
    folderId = "",
    folderName = ""
)

private fun PlaylistTrackEntity.toAudioItem() = AudioItem(
    id = songId,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    albumId = 0L,
    contentUri = Uri.parse(contentUri),
    artworkUri = artworkUri?.let(Uri::parse),
    folderId = "",
    folderName = ""
)
