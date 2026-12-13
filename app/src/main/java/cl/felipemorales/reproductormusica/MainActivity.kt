package cl.felipemorales.reproductormusica

import android.content.ComponentName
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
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
    private var pendingSong: AudioItem? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        libraryViewModel = ViewModelProvider(this)[LibraryViewModel::class.java]

        setContent {
            ReproductorMusicaAndroidTheme {
                SonoraRoot(libraryViewModel, onPlaySong = ::playSong)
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
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .apply { song.artworkUri?.let(::setArtworkUri) }
            .build()
        val mediaItem = MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.contentUri)
            .setMediaMetadata(metadata)
            .build()

        controller.setMediaItem(mediaItem)
        controller.prepare()
        controller.play()
    }
}

@Composable
private fun SonoraRoot(
    viewModel: LibraryViewModel,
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
                    selected = selectedDestination == "library",
                    onClick = { selectedDestination = "library" },
                    icon = { Text("♫") },
                    label = { Text("Biblioteca") }
                )
            }
        }
    ) { innerPadding ->
        if (selectedDestination == "library") {
            LibraryScreen(viewModel, Modifier.padding(innerPadding), onPlaySong)
        } else {
            HomeScreen(
                modifier = Modifier.padding(innerPadding),
                onOpenLibrary = { selectedDestination = "library" }
            )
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
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier.fillMaxWidth().background(PlayerSurface, RoundedCornerShape(24.dp)).padding(22.dp),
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
