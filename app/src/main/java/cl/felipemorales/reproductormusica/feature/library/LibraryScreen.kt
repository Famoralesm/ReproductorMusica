package cl.felipemorales.reproductormusica.feature.library

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackground
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackgroundBlue
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackgroundViolet
import cl.felipemorales.reproductormusica.ui.theme.PlayerOutline
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerSurface
import cl.felipemorales.reproductormusica.ui.theme.PlayerSurfaceElevated
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    modifier: Modifier = Modifier,
    onPlaySong: (AudioItem) -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    var selectedSection by remember { mutableStateOf(LibrarySection.SONGS) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(hasPermission) {
        if (hasPermission) viewModel.refreshLibrary()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(PlayerBackground, PlayerBackgroundBlue, PlayerBackgroundViolet, PlayerBackground)
                )
            )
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
                    Text(
                        text = "VIBRALIBRE",
                        color = PlayerPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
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
                            style = MaterialTheme.typography.headlineSmall,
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

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .background(PlayerSurface, RoundedCornerShape(16.dp)).padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    LibrarySection.entries.forEach { section ->
                        val selected = selectedSection == section
                        Button(
                            onClick = { selectedSection = section },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) PlayerSurfaceElevated else PlayerSurface,
                                contentColor = if (selected) PlayerPrimary else PlayerTextSecondary
                            ),
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)
                        ) {
                            Text(section.label, maxLines = 1, style = MaterialTheme.typography.labelLarge)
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
                        if (uiState.songs.isEmpty()) {
                            item { EmptyState("Todavía no hay canciones", "No encontramos archivos de audio compatibles en la biblioteca multimedia del dispositivo.") }
                        } else {
                            items(uiState.songs, key = { it.id }) { song ->
                                AudioRow(song.title, "${song.artist} · ${song.album}", song.artworkUri, song.durationMs.toTrackDuration(), onClick = { onPlaySong(song) })
                            }
                        }
                    }
                    LibrarySection.ALBUMS -> {
                        if (uiState.albums.isEmpty()) item { EmptyState("No encontramos álbumes", "Los álbumes aparecerán cuando los archivos tengan metadatos disponibles.") }
                        else items(uiState.albums, key = { it.id }) { album ->
                            AudioRow(album.title, "${album.artist} · ${album.songCount} canciones", album.artworkUri)
                        }
                    }
                    LibrarySection.ARTISTS -> {
                        if (uiState.artists.isEmpty()) item { EmptyState("No encontramos artistas", "Los artistas aparecerán cuando los archivos tengan metadatos disponibles.") }
                        else items(uiState.artists, key = { it.id }) { artist ->
                            AudioRow(artist.name, "${artist.albumCount} álbumes · ${artist.songCount} canciones", null)
                        }
                    }
                    LibrarySection.FOLDERS -> {
                        if (uiState.folders.isEmpty()) item { EmptyState("No encontramos carpetas", "Las carpetas aparecerán cuando haya canciones disponibles en el almacenamiento multimedia.") }
                        else items(uiState.folders, key = { it.id }) { folder ->
                            AudioRow(folder.name, "${folder.songCount} canciones", folder.artworkUri, leadingSymbol = "▰")
                        }
                    }
                    LibrarySection.GENRES -> {
                        if (uiState.genres.isEmpty()) item { EmptyState("No encontramos géneros", "Los géneros dependen de las etiquetas de los archivos y de la información que Android tenga indexada.") }
                        else items(uiState.genres, key = { it.id }) { genre ->
                            AudioRow(genre.name, "${genre.songCount} canciones", null, leadingSymbol = "♫")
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
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(PlayerSurface, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AlbumArtwork(artworkUri, leadingSymbol)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = PlayerTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = PlayerTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
        }
        if (duration != null) Text(duration, color = PlayerTextSecondary, style = MaterialTheme.typography.labelSmall)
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
                Text(fallbackSymbol, color = PlayerPrimary, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}

private fun requiredAudioPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

private fun hasAudioPermission(context: android.content.Context): Boolean =
    ContextCompat.checkSelfPermission(context, requiredAudioPermission()) == PackageManager.PERMISSION_GRANTED
