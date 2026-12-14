package cl.felipemorales.reproductormusica

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import cl.felipemorales.reproductormusica.feature.library.AudioItem
import cl.felipemorales.reproductormusica.feature.library.LibraryScreen
import cl.felipemorales.reproductormusica.feature.library.LibraryViewModel
import cl.felipemorales.reproductormusica.playback.PlaybackService
import cl.felipemorales.reproductormusica.feature.player.NowPlayingScreen
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackground
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackgroundBlue
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackgroundViolet
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerSurface
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextSecondary
import cl.felipemorales.reproductormusica.ui.theme.ReproductorMusicaAndroidTheme
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : ComponentActivity() {
    private lateinit var libraryViewModel: LibraryViewModel
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var mediaControllerState by mutableStateOf<MediaController?>(null)
    private var pendingSong: AudioItem? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        libraryViewModel = ViewModelProvider(this)[LibraryViewModel::class.java]

        setContent {
            ReproductorMusicaAndroidTheme {
                SonoraRoot(libraryViewModel, mediaControllerState, onPlaySong = ::playSong)
            }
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
                pendingSong?.let { song ->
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
            return
        }
        startPlayback(controller, song)
    }

    private fun startPlayback(controller: MediaController, song: AudioItem) {
        val songs = libraryViewModel.uiState.value.songs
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
        val selectedIndex = songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        if (queue.isEmpty()) return
        controller.setMediaItems(queue, selectedIndex, 0L)
        controller.prepare()
        controller.play()
    }
}

@Composable
private fun SonoraRoot(
    viewModel: LibraryViewModel,
    controller: MediaController?,
    onPlaySong: (AudioItem) -> Unit
) {
    var selectedDestination by rememberSaveable { mutableStateOf("home") }

    Scaffold(
        containerColor = PlayerBackground,
        bottomBar = {
            NavigationBar(containerColor = PlayerSurface) {
                NavigationBarItem(
                    selected = selectedDestination == "home",
                    onClick = { selectedDestination = "home" },
                    icon = { Text("⌂") },
                    label = { Text("Inicio") }
                )
                NavigationBarItem(
                    selected = selectedDestination == "player",
                    onClick = { selectedDestination = "player" },
                    icon = { Text("♫") },
                    label = { Text("Ahora") }
                )
                NavigationBarItem(
                    selected = selectedDestination == "library",
                    onClick = { selectedDestination = "library" },
                    icon = { Text("♫") },
                    label = { Text("Biblioteca") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedDestination) {
            "library" -> LibraryScreen(
                viewModel,
                Modifier.padding(innerPadding),
                onPlaySong = { song ->
                    onPlaySong(song)
                    selectedDestination = "player"
                }
            )
            "player" -> NowPlayingScreen(controller, onBack = { selectedDestination = "library" })
            else -> {
            HomeScreen(
                modifier = Modifier.padding(innerPadding),
                onOpenLibrary = { selectedDestination = "library" }
            )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier = Modifier,
    onOpenLibrary: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(PlayerBackground, PlayerBackgroundBlue, PlayerBackgroundViolet, PlayerBackground)))
            .drawBehind {
                val stars = listOf(
                    0.07f to 0.09f, 0.19f to 0.17f, 0.36f to 0.10f, 0.78f to 0.08f,
                    0.91f to 0.18f, 0.84f to 0.31f, 0.12f to 0.37f, 0.29f to 0.45f,
                    0.72f to 0.43f, 0.95f to 0.55f, 0.06f to 0.65f, 0.45f to 0.60f,
                    0.81f to 0.72f, 0.23f to 0.84f, 0.58f to 0.91f
                )
                stars.forEachIndexed { index, point ->
                    drawCircle(
                        color = if (index % 3 == 0) Color(0xFFD6C7FF).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.38f),
                        radius = if (index % 4 == 0) 1.8.dp.toPx() else 1.dp.toPx(),
                        center = androidx.compose.ui.geometry.Offset(size.width * point.first, size.height * point.second)
                    )
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("VIBRALIBRE", color = PlayerPrimary, fontWeight = FontWeight.Bold)
        Text("Tu música.\nA tu manera.", color = PlayerTextPrimary, style = androidx.compose.material3.MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(
            "Tu música, libre y a tu manera. Sin anuncios, sin cuentas y sin depender de internet.",
            color = PlayerTextSecondary,
            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.weight(1f))
        Column(
            modifier = Modifier.fillMaxWidth()
                .background(PlayerSurface.copy(alpha = 0.48f), RoundedCornerShape(24.dp))
                .then(Modifier)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Tu biblioteca musical", color = PlayerTextPrimary, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Explora canciones, álbumes, artistas, carpetas y géneros guardados en tu dispositivo.", color = PlayerTextSecondary)
            Button(
                onClick = onOpenLibrary,
                colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text("Abrir biblioteca", fontWeight = FontWeight.Bold)
            }
        }
    }
}
