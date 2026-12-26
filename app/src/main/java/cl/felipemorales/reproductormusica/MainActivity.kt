package cl.felipemorales.reproductormusica

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import cl.felipemorales.reproductormusica.feature.library.AudioItem
import cl.felipemorales.reproductormusica.feature.library.LibraryScreen
import cl.felipemorales.reproductormusica.feature.library.LibraryViewModel
import cl.felipemorales.reproductormusica.feature.importmusic.ImportMusicDialog
import cl.felipemorales.reproductormusica.playback.PlaybackService
import cl.felipemorales.reproductormusica.playback.PlaybackSessionCommands
import cl.felipemorales.reproductormusica.feature.player.NowPlayingScreen
import cl.felipemorales.reproductormusica.ui.VibraLibreBackground
import cl.felipemorales.reproductormusica.ui.SupportDialog
import cl.felipemorales.reproductormusica.ui.vibraMenuSurface
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackground
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackgroundBlue
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackgroundViolet
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerSurface
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextSecondary
import cl.felipemorales.reproductormusica.ui.theme.ReproductorMusicaAndroidTheme
import cl.felipemorales.reproductormusica.ui.theme.VibraThemeState
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : ComponentActivity() {
    private lateinit var libraryViewModel: LibraryViewModel
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var mediaControllerState by mutableStateOf<MediaController?>(null)
    private var openPlayerRequest by mutableStateOf(0)
    private var pendingSong: AudioItem? = null
    private var pendingQueue: Pair<List<AudioItem>, Int>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        libraryViewModel = ViewModelProvider(this)[LibraryViewModel::class.java]
        if (intent.getBooleanExtra(PlaybackSessionCommands.EXTRA_OPEN_PLAYER, false)) {
            openPlayerRequest++
            intent.removeExtra(PlaybackSessionCommands.EXTRA_OPEN_PLAYER)
        }

        setContent {
            ReproductorMusicaAndroidTheme {
                SonoraRoot(libraryViewModel, mediaControllerState, openPlayerRequest, onPlaySong = ::playSong, onPlayQueue = ::playQueue)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(PlaybackSessionCommands.EXTRA_OPEN_PLAYER, false)) {
            openPlayerRequest++
            intent.removeExtra(PlaybackSessionCommands.EXTRA_OPEN_PLAYER)
        }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { controller ->
                mediaController = controller
                mediaControllerState = controller
                pendingQueue?.let { (queue, index) ->
                    pendingQueue = null
                    startPlaybackQueue(controller, queue, index)
                } ?: pendingSong?.let { song ->
                    pendingSong = null
                    startPlayback(controller, song)
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        mediaController = null
        mediaControllerState = null
        super.onStop()
    }

    private fun playSong(song: AudioItem) {
        val controller = mediaController
        if (controller == null) {
            pendingSong = song
            pendingQueue = null
            return
        }
        startPlayback(controller, song)
    }

    private fun playQueue(songs: List<AudioItem>, selectedIndex: Int) {
        val controller = mediaController
        if (controller == null) {
            pendingQueue = songs to selectedIndex
            pendingSong = null
            return
        }
        startPlaybackQueue(controller, songs, selectedIndex)
    }

    private fun startPlayback(controller: MediaController, song: AudioItem) {
        val songs = libraryViewModel.uiState.value.songs
        val selectedIndex = songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        startPlaybackQueue(controller, songs, selectedIndex)
    }

    private fun startPlaybackQueue(controller: MediaController, songs: List<AudioItem>, selectedIndex: Int) {
        val queue = songs.map { item ->
            val metadata = MediaMetadata.Builder()
                .setTitle(item.title)
                .setArtist(item.artist)
                .setAlbumTitle(item.album)
                .apply { item.artworkUri?.let(::setArtworkUri) }
                .build()
            MediaItem.Builder()
                .setMediaId(item.id.toString())
                .setUri(item.contentUri)
                .setMediaMetadata(metadata)
                .build()
        }
        if (queue.isEmpty()) return
        controller.setMediaItems(queue, selectedIndex.coerceIn(queue.indices), 0L)
        controller.prepare()
        controller.play()
    }
}

@Composable
private fun SonoraRoot(
    viewModel: LibraryViewModel,
    controller: MediaController?,
    openPlayerRequest: Int,
    onPlaySong: (AudioItem) -> Unit,
    onPlayQueue: (List<AudioItem>, Int) -> Unit
) {
    var selectedDestination by rememberSaveable { mutableStateOf("home") }
    var focusedSongId by rememberSaveable { mutableStateOf<Long?>(null) }
    val screenStateHolder = rememberSaveableStateHolder()

    LaunchedEffect(openPlayerRequest) {
        if (openPlayerRequest > 0) selectedDestination = "player"
    }

    LaunchedEffect(controller) {
        // Si el servicio restauró una sesión anterior, entrar directamente al reproductor.
        if (controller != null && controller.mediaItemCount > 0) {
            selectedDestination = "player"
        }
    }

    Scaffold(
        containerColor = PlayerBackground,
        bottomBar = {
            val theme = VibraThemeState.selectedTheme
            val neonBrush = Brush.linearGradient(listOf(theme.primary, theme.accent))
            val softNeonBrush = Brush.linearGradient(
                listOf(theme.primary.copy(alpha = 0.72f), theme.accent.copy(alpha = 0.72f))
            )
            NavigationBar(
                modifier = Modifier.vibraMenuSurface(
                    primary = theme.primary,
                    accent = theme.accent,
                    backgroundAlpha = 0.70f
                ),
                containerColor = Color.Transparent
            ) {
                NavigationBarItem(
                    selected = selectedDestination == "home",
                    onClick = { selectedDestination = "home" },
                    icon = {
                        Text(
                            "⌂",
                            style = androidx.compose.ui.text.TextStyle(
                                brush = if (selectedDestination == "home") neonBrush else softNeonBrush,
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = theme.primary.copy(alpha = 0.95f),
                                    offset = Offset.Zero,
                                    blurRadius = if (selectedDestination == "home") 18f else 10f
                                ),
                                fontSize = 25.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    },
                    label = {
                        Text(
                            "Inicio",
                            style = androidx.compose.ui.text.TextStyle(
                                brush = if (selectedDestination == "home") neonBrush else softNeonBrush,
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = theme.accent.copy(alpha = 0.9f),
                                    offset = Offset.Zero,
                                    blurRadius = if (selectedDestination == "home") 12f else 6f
                                ),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                )
                NavigationBarItem(
                    selected = selectedDestination == "player",
                    onClick = { selectedDestination = "player" },
                    icon = {
                        Text(
                            "♫",
                            style = androidx.compose.ui.text.TextStyle(
                                brush = if (selectedDestination == "player") neonBrush else softNeonBrush,
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = theme.primary.copy(alpha = 0.95f),
                                    offset = Offset.Zero,
                                    blurRadius = if (selectedDestination == "player") 18f else 10f
                                ),
                                fontSize = 25.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    },
                    label = {
                        Text(
                            "Ahora",
                            style = androidx.compose.ui.text.TextStyle(
                                brush = if (selectedDestination == "player") neonBrush else softNeonBrush,
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = theme.accent.copy(alpha = 0.9f),
                                    offset = Offset.Zero,
                                    blurRadius = if (selectedDestination == "player") 12f else 6f
                                ),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                )
                NavigationBarItem(
                    selected = selectedDestination == "library",
                    onClick = { selectedDestination = "library" },
                    icon = {
                        Text(
                            "♫",
                            style = androidx.compose.ui.text.TextStyle(
                                brush = if (selectedDestination == "library") neonBrush else softNeonBrush,
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = theme.primary.copy(alpha = 0.95f),
                                    offset = Offset.Zero,
                                    blurRadius = if (selectedDestination == "library") 18f else 10f
                                ),
                                fontSize = 25.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    },
                    label = {
                        Text(
                            "Biblioteca",
                            style = androidx.compose.ui.text.TextStyle(
                                brush = if (selectedDestination == "library") neonBrush else softNeonBrush,
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = theme.accent.copy(alpha = 0.9f),
                                    offset = Offset.Zero,
                                    blurRadius = if (selectedDestination == "library") 12f else 6f
                                ),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                )
            }
        }
    ) { innerPadding ->
        when (selectedDestination) {
            "library" -> screenStateHolder.SaveableStateProvider("library") {
                LibraryScreen(
                    viewModel,
                    Modifier.padding(innerPadding),
                    onPlaySong = { song ->
                        onPlaySong(song)
                        selectedDestination = "player"
                    },
                    onPlayQueue = { queue, index ->
                        onPlayQueue(queue, index)
                        selectedDestination = "player"
                    },
                    focusSongId = focusedSongId
                )
            }
            "player" -> screenStateHolder.SaveableStateProvider("player") {
                NowPlayingScreen(controller, viewModel, onBack = { selectedDestination = "library" }, onOpenLibraryAtSong = { songId -> focusedSongId = songId; selectedDestination = "library" })
            }
            else -> screenStateHolder.SaveableStateProvider("home") {
                HomeScreen(
                    modifier = Modifier.padding(innerPadding),
                    onOpenLibrary = { selectedDestination = "library" }
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier, onOpenLibrary: () -> Unit) {
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showSupportDialog by rememberSaveable { mutableStateOf(false) }
    VibraLibreBackground(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            cl.felipemorales.reproductormusica.ui.VibraLibreWordmark(fontSize = 24.sp)
            Text("Tu música.\nA tu manera.", color = PlayerTextPrimary, style = androidx.compose.material3.MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Tu música, libre y a tu manera. Sin anuncios, sin cuentas y sin depender de internet.", color = PlayerTextSecondary, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
            Column(
                modifier = Modifier.fillMaxWidth().background(PlayerSurface.copy(alpha = 0.38f), RoundedCornerShape(24.dp)).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Tu biblioteca musical", color = PlayerTextPrimary, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Explora canciones, álbumes, artistas, carpetas y géneros guardados en tu dispositivo.", color = PlayerTextSecondary)
                Button(onClick = onOpenLibrary, colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)) {
                    Text("Abrir biblioteca", fontWeight = FontWeight.Bold)
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().background(PlayerSurface.copy(alpha = 0.38f), RoundedCornerShape(24.dp)).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Añadir música", color = PlayerTextPrimary, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Importa archivos de audio propios y guárdalos en tu carpeta musical de VibraLibre.", color = PlayerTextSecondary)
                Button(onClick = { showImportDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)) {
                    Text("Importar música", fontWeight = FontWeight.Bold)
                }
            }
            if (BuildConfig.DONATION_RUT.isNotBlank()) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(PlayerSurface.copy(alpha = 0.38f), RoundedCornerShape(24.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Apoya a VibraLibre 💜",
                        color = PlayerTextPrimary,
                        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Si te gusta el reproductor, puedes apoyar voluntariamente su desarrollo. VibraLibre seguirá siendo gratuito y sin anuncios.",
                        color = PlayerTextSecondary
                    )
                    Button(
                        onClick = { showSupportDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Text("Ver datos para aportar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    if (showImportDialog) ImportMusicDialog(onDismiss = { showImportDialog = false })
    if (showSupportDialog) {
        SupportDialog(
            holder = BuildConfig.DONATION_HOLDER,
            rut = BuildConfig.DONATION_RUT,
            accountNumber = BuildConfig.DONATION_ACCOUNT_NUMBER,
            onDismiss = { showSupportDialog = false }
        )
    }
}
