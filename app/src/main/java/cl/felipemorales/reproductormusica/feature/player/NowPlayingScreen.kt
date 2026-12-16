package cl.felipemorales.reproductormusica.feature.player

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.os.Build
import android.provider.MediaStore
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.SideEffect
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import android.os.Bundle
import kotlinx.coroutines.delay
import cl.felipemorales.reproductormusica.ui.theme.*
import cl.felipemorales.reproductormusica.ui.ThemeSettingsDialog
import cl.felipemorales.reproductormusica.ui.VibraLibreBackground
import cl.felipemorales.reproductormusica.ui.vibraMenuSurface
import cl.felipemorales.reproductormusica.playback.PlaybackAudioSession
import cl.felipemorales.reproductormusica.playback.CrossfadePreferences
import cl.felipemorales.reproductormusica.playback.PlaybackSessionCommands
import cl.felipemorales.reproductormusica.feature.library.LibraryViewModel
import cl.felipemorales.reproductormusica.feature.library.AudioItem
import kotlin.math.hypot

private val VibraGradient
    get() = Brush.linearGradient(listOf(PlayerPrimary, PlayerAccentViolet))

@Composable
fun NowPlayingScreen(controller: MediaController?, viewModel: LibraryViewModel, onBack: () -> Unit, onOpenLibraryAtSong: (Long) -> Unit) {
    val libraryState by viewModel.uiState.collectAsState()
    val favoriteSongs by viewModel.favoriteSongs.collectAsState()
    var position by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("Nada se está reproduciendo") }
    var currentSongId by remember { mutableStateOf<Long?>(null) }
    var artist by remember { mutableStateOf("Elige una canción de tu biblioteca") }
    var artworkUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var speed by remember { mutableFloatStateOf(1f) }
    var selectedSpeed by remember { mutableFloatStateOf(1f) }
    var repeatMode by remember { mutableStateOf(Player.REPEAT_MODE_OFF) }
    var shuffle by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var speedMenuExpanded by remember { mutableStateOf(false) }
    var crossfadeMenuExpanded by remember { mutableStateOf(false) }
    var showThemeSettings by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var pendingDeleteSong by remember { mutableStateOf<AudioItem?>(null) }
    val currentMediaUri = controller?.currentMediaItem?.localConfiguration?.uri
    val currentSong = libraryState.songs.firstOrNull { it.id == currentSongId }
        ?: libraryState.songs.firstOrNull { it.contentUri == currentMediaUri }

    val context = LocalContext.current
    fun finishSongDeletion(song: AudioItem) {
        controller?.let { player ->
            val index = (0 until player.mediaItemCount).firstOrNull {
                player.getMediaItemAt(it).mediaId == song.id.toString()
            }
            if (index != null) player.removeMediaItem(index)
        }
        viewModel.onSongDeleted(song.id)
        viewModel.refreshLibrary()
        pendingDeleteSong = null
    }
    val deleteRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val song = pendingDeleteSong
        if (result.resultCode == Activity.RESULT_OK && song != null) finishSongDeletion(song)
        else pendingDeleteSong = null
    }
    val legacyDeletePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val song = pendingDeleteSong
        if (granted && song != null) {
            val deleted = runCatching { context.contentResolver.delete(song.contentUri, null, null) }.getOrDefault(0)
            if (deleted > 0) finishSongDeletion(song) else pendingDeleteSong = null
        } else pendingDeleteSong = null
    }
    fun deleteLegacySong(song: AudioItem) {
        runCatching { context.contentResolver.delete(song.contentUri, null, null) }
            .onSuccess { deleted -> if (deleted > 0) finishSongDeletion(song) else pendingDeleteSong = null }
            .onFailure { error ->
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && error is RecoverableSecurityException) {
                    pendingDeleteSong = song
                    deleteRequestLauncher.launch(IntentSenderRequest.Builder(error.userAction.actionIntent.intentSender).build())
                } else {
                    pendingDeleteSong = null
                }
            }
    }
    fun requestSongDeletion(song: AudioItem) {
        pendingDeleteSong = song
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val request = MediaStore.createDeleteRequest(context.contentResolver, listOf(song.contentUri))
            deleteRequestLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            legacyDeletePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            deleteLegacySong(song)
        }
    }
    var crossfadeSeconds by remember { mutableStateOf(CrossfadePreferences.read(context)) }
    val playbackPreferences = remember(context) {
        context.getSharedPreferences(CrossfadePreferences.FILE_NAME, android.content.Context.MODE_PRIVATE)
    }
    val audioSessionId by PlaybackAudioSession.audioSessionId.collectAsState()
    var visualizerEnabled by rememberSaveable { mutableStateOf(false) }
    var hasRecordPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var visualizerBars by rememberSaveable { mutableStateOf(List(32) { 0.04f }) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasRecordPermission = granted
        visualizerEnabled = granted
    }

    LaunchedEffect(controller) {
        while (true) {
            if (controller != null) {
                val metadata = controller.mediaMetadata
                title = metadata.title?.toString() ?: "Sin título"
                currentSongId = controller.currentMediaItem?.mediaId?.toLongOrNull()
                artist = metadata.artist?.toString() ?: "Artista desconocido"
                artworkUri = metadata.artworkUri
                isPlaying = controller.isPlaying
                val total = controller.duration
                duration = if (total == C.TIME_UNSET || total <= 0L) 0f else total.toFloat()
                if (!dragging) position = controller.currentPosition.coerceAtLeast(0L).toFloat()
                speed = controller.playbackParameters.speed
                if (!speedMenuExpanded) selectedSpeed = speed
                repeatMode = controller.repeatMode
                shuffle = controller.shuffleModeEnabled
            }
            delay(400)
        }
    }

    val artwork by produceState<android.graphics.Bitmap?>(null, artworkUri) {
        value = artworkUri?.let { uri ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream) } }.getOrNull()
            }
        }
    }

    DisposableEffect(visualizerEnabled, hasRecordPermission, audioSessionId) {
        var visualizer: Visualizer? = null
        if (visualizerEnabled && hasRecordPermission && audioSessionId > 0) {
            visualizer = runCatching {
                Visualizer(audioSessionId).apply {
                    captureSize = Visualizer.getCaptureSizeRange()[1]
                    setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(visualizer: Visualizer?, waveform: ByteArray?, samplingRate: Int) = Unit
                        override fun onFftDataCapture(visualizer: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                            val data = fft ?: return
                            val count = 32
                            val available = (data.size - 2).coerceAtLeast(2)
                            val bars = List(count) { band ->
                                val startIndex = 2 + (band * band / (count * count.toFloat()) * available).toInt()
                                val endIndex = (2 + ((band + 1) * (band + 1) / (count * count.toFloat()) * available).toInt()).coerceAtMost(data.size - 1)
                                var peak = 0f
                                var index = startIndex
                                while (index < endIndex) {
                                    val real = data[index].toInt()
                                    val imaginary = if (index + 1 < data.size) data[index + 1].toInt() else 0
                                    peak = maxOf(peak, hypot(real.toFloat(), imaginary.toFloat()))
                                    index += 2
                                }
                                (peak / 110f).coerceIn(0.035f, 1f)
                            }
                            Handler(Looper.getMainLooper()).post { visualizerBars = bars }
                        }
                    }, (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(1), false, true)
                    enabled = true
                }
            }.getOrNull()
            if (visualizer == null) visualizerEnabled = false
        }
        onDispose {
            visualizer?.let {
                runCatching { it.enabled = false }
                runCatching { it.release() }
            }
        }
    }

    VibraLibreBackground(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Text("⌄", color = PlayerTextPrimary, style = MaterialTheme.typography.headlineMedium) }
                Spacer(Modifier.weight(1f))
                Text("REPRODUCIENDO", color = PlayerPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, letterSpacing = 2.dp.value.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showThemeSettings = true }) { Text("◈", color = PlayerPrimary, style = MaterialTheme.typography.titleLarge) }
            }

            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                shape = RoundedCornerShape(28.dp),
                color = PlayerSurfaceElevated.copy(alpha = 0.58f)
            ) {
                Box(Modifier.fillMaxWidth().height(238.dp), contentAlignment = Alignment.Center) {
                    if (artwork != null) Image(artwork!!.asImageBitmap(), "Carátula de $title", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text("♫", color = PlayerPrimary, style = MaterialTheme.typography.displayLarge)
                }
            }

            if (visualizerEnabled) VisualizerBars(visualizerBars)

            val isFavorite = currentSongId != null && favoriteSongs.any { it.songId == currentSongId }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        title,
                        color = PlayerTextPrimary,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (MaterialTheme.typography.titleMedium.fontSize.value + 2f).sp,
                            shadow = Shadow(PlayerPrimary.copy(alpha = 0.82f), Offset.Zero, 13f)
                        ),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        artist,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { currentSong?.let(viewModel::toggleFavorite) },
                    enabled = currentSong != null,
                    modifier = Modifier.size(44.dp)
                ) {
                    HeartGlyph(selected = isFavorite, modifier = Modifier.size(24.dp))
                }
                IconButton(
                    onClick = { showDeleteConfirmation = true },
                    enabled = currentSong != null,
                    modifier = Modifier.size(44.dp)
                ) {
                    TrashGlyph(Modifier.size(20.dp))
                }
            }

            NeonProgressSlider(
                value = if (duration > 0f) position.coerceIn(0f, duration) else 0f,
                duration = duration,
                onValueChange = { dragging = true; position = it },
                onValueChangeFinished = { if (controller != null) controller.seekTo(position.toLong()); dragging = false },
                enabled = controller != null && duration > 0f
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(position.toLong()), color = PlayerTextSecondary, style = MaterialTheme.typography.labelSmall)
                Text(formatTime(duration.toLong()), color = PlayerTextSecondary, style = MaterialTheme.typography.labelSmall)
            }

            Row(Modifier.fillMaxWidth().offset(y = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(modifier = Modifier.size(52.dp), onClick = { controller?.shuffleModeEnabled = !shuffle }) {
                    Surface(
                        modifier = Modifier.size(42.dp),
                        shape = CircleShape,
                        color = if (shuffle) PlayerPrimary.copy(alpha = 0.22f) else PlayerSurface.copy(alpha = 0.28f),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, VibraGradient)
                    ) {
                        Box(Modifier.fillMaxSize().offset(y = (-3).dp), contentAlignment = Alignment.Center) {
                            Text("⇄", color = if (shuffle) PlayerPrimary else PlayerTextSecondary, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                IconButton(onClick = {
                    controller?.sendCustomCommand(
                        SessionCommand(PlaybackSessionCommands.ACTION_PREVIOUS_WITH_CROSSFADE, Bundle.EMPTY),
                        Bundle.EMPTY
                    )
                }, modifier = Modifier.size(52.dp)) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = PlayerSurface.copy(alpha = 0.30f),
                        border = androidx.compose.foundation.BorderStroke(1.8.dp, VibraGradient)
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            TransportGlyph(previous = true)
                        }
                    }
                }
                Box(Modifier.size(68.dp).clickable { if (controller?.isPlaying == true) controller.pause() else controller?.play() }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) { drawCircle(VibraGradient, style = Stroke(width = 2.5.dp.toPx())) }
                    Canvas(Modifier.size(27.dp)) {
                        if (isPlaying) {
                            val w = size.width * 0.22f
                            val h = size.height * 0.68f
                            drawRoundRect(Color.White, androidx.compose.ui.geometry.Offset(size.width * 0.22f, size.height * 0.16f), androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
                            drawRoundRect(Color.White, androidx.compose.ui.geometry.Offset(size.width * 0.56f, size.height * 0.16f), androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
                        } else {
                            val triangle = Path().apply {
                                moveTo(size.width * 0.29f, size.height * 0.14f)
                                lineTo(size.width * 0.29f, size.height * 0.86f)
                                lineTo(size.width * 0.86f, size.height * 0.50f)
                                close()
                            }
                            drawPath(triangle, Color.White)
                        }
                    }
                }
                IconButton(onClick = {
                    controller?.sendCustomCommand(
                        SessionCommand(PlaybackSessionCommands.ACTION_NEXT_WITH_CROSSFADE, Bundle.EMPTY),
                        Bundle.EMPTY
                    )
                }, modifier = Modifier.size(52.dp)) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = PlayerSurface.copy(alpha = 0.30f),
                        border = androidx.compose.foundation.BorderStroke(1.8.dp, VibraGradient)
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            TransportGlyph(previous = false)
                        }
                    }
                }
                IconButton(onClick = {
                    val next = when (repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    controller?.repeatMode = next
                }, modifier = Modifier.size(52.dp)) {
                    Surface(
                        modifier = Modifier.size(42.dp),
                        shape = CircleShape,
                        color = if (repeatMode == Player.REPEAT_MODE_OFF) PlayerSurface.copy(alpha = 0.28f) else PlayerPrimary.copy(alpha = 0.20f),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, VibraGradient)
                    ) {
                        Box(Modifier.fillMaxSize().offset(y = (-3).dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (repeatMode == Player.REPEAT_MODE_ONE) "↻¹" else "↻",
                                color = if (repeatMode == Player.REPEAT_MODE_OFF) PlayerTextSecondary else PlayerPrimary,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth().offset(y = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Surface(
                        onClick = { selectedSpeed = speed; speedMenuExpanded = true },
                        enabled = controller != null,
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, VibraGradient)
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                SpeedometerIcon(Modifier.size(27.dp, 18.dp))
                                Text(formatSpeed(speed), color = PlayerTextSecondary, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    DropdownMenu(
                        expanded = speedMenuExpanded,
                        onDismissRequest = { speedMenuExpanded = false },
                        modifier = Modifier.vibraMenuSurface(),
                        containerColor = Color.Transparent,
                        tonalElevation = 0.dp,
                        shadowElevation = 10.dp,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text("VELOCIDAD DE REPRODUCCIÓN", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = PlayerTextSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { rate ->
                            DropdownMenuItem(
                                text = { Text(if (rate == 1f) "Normal · 1.0×" else formatSpeed(rate), color = if (selectedSpeed == rate) PlayerPrimary else PlayerTextPrimary) },
                                onClick = { selectedSpeed = rate }
                            )
                        }
                        Button(
                            onClick = { controller?.setPlaybackSpeed(selectedSpeed); speedMenuExpanded = false },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            enabled = controller != null,
                            colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground)
                        ) { Text("Usar", fontWeight = FontWeight.Bold) }
                    }
                }
                Box {
                    GradientActionIcon(
                        contentDescription = "Crossfade: ${if (crossfadeSeconds == 0) "desactivado" else "$crossfadeSeconds segundos"}",
                        onClick = { crossfadeMenuExpanded = true },
                        kind = GradientIconKind.CROSSFADE,
                        selected = crossfadeSeconds > 0
                    )
                    DropdownMenu(
                        expanded = crossfadeMenuExpanded,
                        onDismissRequest = { crossfadeMenuExpanded = false },
                        modifier = Modifier.vibraMenuSurface(),
                        containerColor = Color.Transparent,
                        tonalElevation = 0.dp,
                        shadowElevation = 10.dp,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            "CROSSFADE",
                            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            color = PlayerPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        CrossfadePreferences.OPTIONS_SECONDS.forEach { seconds ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (seconds == 0) "Desactivado" else "$seconds segundos",
                                        color = if (crossfadeSeconds == seconds) PlayerPrimary else PlayerTextPrimary,
                                        fontWeight = if (crossfadeSeconds == seconds) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    crossfadeSeconds = seconds
                                    playbackPreferences.edit()
                                        .putInt(CrossfadePreferences.KEY_CROSSFADE_SECONDS, seconds)
                                        .apply()
                                    crossfadeMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                GradientActionIcon(
                    contentDescription = if (visualizerEnabled) "Desactivar visualizador" else "Activar visualizador",
                    onClick = {
                        if (visualizerEnabled) visualizerEnabled = false
                        else if (hasRecordPermission) visualizerEnabled = true
                        else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    kind = GradientIconKind.EQUALIZER,
                    selected = visualizerEnabled
                )
                GradientActionIcon(
                    "Ir a la biblioteca y destacar la canción actual",
                    { currentSongId?.let(onOpenLibraryAtSong) ?: onBack() },
                    GradientIconKind.QUEUE
                )
            }
            if (controller == null) CircularProgressIndicator(color = PlayerPrimary)
        }
    }
    if (showThemeSettings) ThemeSettingsDialog(onDismiss = { showThemeSettings = false })
    if (showDeleteConfirmation && currentSong != null) {
        Dialog(onDismissRequest = { showDeleteConfirmation = false }) {
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                // Elimina el drawable de ventana del tema (que mostraba el icono
                // de audífonos) para que se vea el fondo real de VibraLibre.
                dialogWindow?.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = PlayerSurface.copy(alpha = 0.48f),
                border = androidx.compose.foundation.BorderStroke(1.dp, VibraGradient),
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        "Eliminar archivo del teléfono",
                        color = PlayerTextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Se eliminará \"" + currentSong.title + "\" del almacenamiento del dispositivo. No solo se quitará de VibraLibre. Android solicitará autorización antes de borrar el archivo.",
                        color = PlayerTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showDeleteConfirmation = false }) {
                            Text("Cancelar", color = PlayerTextSecondary)
                        }
                        TextButton(onClick = {
                            showDeleteConfirmation = false
                            requestSongDeletion(currentSong)
                        }) {
                            Text("Eliminar archivo", color = PlayerPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrashGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val color = PlayerTextSecondary
        val stroke = 1.9.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.24f, size.height * 0.30f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.52f, size.height * 0.60f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
            style = Stroke(width = stroke)
        )
        drawLine(color, androidx.compose.ui.geometry.Offset(size.width * 0.16f, size.height * 0.24f), androidx.compose.ui.geometry.Offset(size.width * 0.84f, size.height * 0.24f), stroke, StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(size.width * 0.40f, size.height * 0.14f), androidx.compose.ui.geometry.Offset(size.width * 0.60f, size.height * 0.14f), stroke, StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(size.width * 0.43f, size.height * 0.42f), androidx.compose.ui.geometry.Offset(size.width * 0.43f, size.height * 0.76f), stroke, StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(size.width * 0.57f, size.height * 0.42f), androidx.compose.ui.geometry.Offset(size.width * 0.57f, size.height * 0.76f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun HeartGlyph(selected: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val inset = if (selected) size.minDimension * 0.08f else 0f
        val w = size.width - inset * 2f
        val h = size.height - inset * 2f
        val heart = Path().apply {
            moveTo(inset + w * 0.5f, inset + h * 0.88f)
            cubicTo(inset + w * 0.40f, inset + h * 0.80f, inset + w * 0.08f, inset + h * 0.57f, inset + w * 0.08f, inset + h * 0.32f)
            cubicTo(inset + w * 0.08f, inset + h * 0.08f, inset + w * 0.37f, inset + h * 0.02f, inset + w * 0.5f, inset + h * 0.25f)
            cubicTo(inset + w * 0.63f, inset + h * 0.02f, inset + w * 0.92f, inset + h * 0.08f, inset + w * 0.92f, inset + h * 0.32f)
            cubicTo(inset + w * 0.92f, inset + h * 0.57f, inset + w * 0.60f, inset + h * 0.80f, inset + w * 0.5f, inset + h * 0.88f)
            close()
        }
        if (selected) {
            // Mismo tratamiento que la barra: halo difuminado, núcleo degradado y filo blanco.
            drawPath(heart, VibraGradient)
            drawIntoCanvas { canvas ->
                val glowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = PlayerPrimary.toArgb()
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 10.dp.toPx()
                    strokeCap = android.graphics.Paint.Cap.ROUND
                    strokeJoin = android.graphics.Paint.Join.ROUND
                    maskFilter = android.graphics.BlurMaskFilter(
                        8.dp.toPx(),
                        android.graphics.BlurMaskFilter.Blur.NORMAL
                    )
                }
                canvas.nativeCanvas.drawPath(heart.asAndroidPath(), glowPaint)
                glowPaint.maskFilter = null
                glowPaint.strokeWidth = 3.6.dp.toPx()
                glowPaint.shader = android.graphics.LinearGradient(
                    0f, 0f, size.width, size.height,
                    intArrayOf(PlayerPrimary.toArgb(), PlayerAccentViolet.toArgb()),
                    null,
                    android.graphics.Shader.TileMode.CLAMP
                )
                canvas.nativeCanvas.drawPath(heart.asAndroidPath(), glowPaint)
                glowPaint.shader = null
                glowPaint.color = android.graphics.Color.WHITE
                glowPaint.strokeWidth = 1.1.dp.toPx()
                canvas.nativeCanvas.drawPath(heart.asAndroidPath(), glowPaint)
            }
        } else {
            drawPath(heart, PlayerTextSecondary, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

@Composable
private fun TransportGlyph(previous: Boolean) {
    Canvas(Modifier.size(23.dp)) {
        val barX = if (previous) size.width * 0.22f else size.width * 0.78f
        val triangle = Path().apply {
            if (previous) {
                moveTo(size.width * 0.76f, size.height * 0.12f)
                lineTo(size.width * 0.76f, size.height * 0.88f)
                lineTo(size.width * 0.30f, size.height * 0.50f)
            } else {
                moveTo(size.width * 0.24f, size.height * 0.12f)
                lineTo(size.width * 0.24f, size.height * 0.88f)
                lineTo(size.width * 0.70f, size.height * 0.50f)
            }
            close()
        }
        drawPath(triangle, Color.White)
        drawLine(
            color = Color.White,
            start = androidx.compose.ui.geometry.Offset(barX, size.height * 0.12f),
            end = androidx.compose.ui.geometry.Offset(barX, size.height * 0.88f),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun NeonProgressSlider(
    value: Float,
    duration: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    enabled: Boolean
) {
    val fraction = if (duration > 0f) (value / duration).coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            val inset = 12.dp.toPx()
            val centerY = size.height / 2f
            val startX = inset
            val endX = size.width - inset
            val progressX = startX + (endX - startX) * fraction

            // Rail de fondo: una sola línea discreta, sin capas ni transparencias.
            drawLine(
                color = Color(0xFF26334D),
                start = androidx.compose.ui.geometry.Offset(startX, centerY),
                end = androidx.compose.ui.geometry.Offset(endX, centerY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )

            if (fraction > 0f) {
                val beamStart = androidx.compose.ui.geometry.Offset(startX, centerY)
                val beamEnd = androidx.compose.ui.geometry.Offset(progressX, centerY)

                // Un único halo difuminado detrás del núcleo, como una espada de luz.
                drawIntoCanvas { canvas ->
                    val glowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = PlayerPrimary.toArgb()
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 10.dp.toPx()
                        strokeCap = android.graphics.Paint.Cap.ROUND
                        maskFilter = android.graphics.BlurMaskFilter(
                            8.dp.toPx(),
                            android.graphics.BlurMaskFilter.Blur.NORMAL
                        )
                    }
                    canvas.nativeCanvas.drawLine(
                        beamStart.x,
                        beamStart.y,
                        beamEnd.x,
                        beamEnd.y,
                        glowPaint
                    )
                    glowPaint.maskFilter = null
                    glowPaint.strokeWidth = 4.dp.toPx()
                    glowPaint.shader = android.graphics.LinearGradient(
                        beamStart.x,
                        beamStart.y,
                        beamEnd.x.coerceAtLeast(beamStart.x + 1f),
                        beamEnd.y,
                        intArrayOf(
                            PlayerPrimary.toArgb(),
                            PlayerAccentViolet.toArgb()
                        ),
                        null,
                        android.graphics.Shader.TileMode.CLAMP
                    )
                    canvas.nativeCanvas.drawLine(
                        beamStart.x,
                        beamStart.y,
                        beamEnd.x,
                        beamEnd.y,
                        glowPaint
                    )
                    glowPaint.shader = null
                    glowPaint.color = android.graphics.Color.WHITE
                    glowPaint.strokeWidth = 1.15.dp.toPx()
                    canvas.nativeCanvas.drawLine(
                        beamStart.x,
                        beamStart.y,
                        beamEnd.x,
                        beamEnd.y,
                        glowPaint
                    )
                }

                // Punta blanca compacta: el extremo de la luz, no un thumb voluminoso.
                drawCircle(
                    color = Color.White,
                    radius = 3.dp.toPx(),
                    center = beamEnd
                )
            }
        }

        // Slider transparente: conserva gesto, teclado y semántica accesible.
        Slider(
            value = value.coerceIn(0f, duration.coerceAtLeast(1f)),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 0f..duration.coerceAtLeast(1f),
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
                disabledThumbColor = Color.Transparent,
                disabledActiveTrackColor = Color.Transparent,
                disabledInactiveTrackColor = Color.Transparent,
                disabledActiveTickColor = Color.Transparent,
                disabledInactiveTickColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun VisualizerBars(values: List<Float>) {
    Canvas(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 8.dp)) {
        val count = values.size.coerceAtLeast(1)
        val gap = 3.dp.toPx()
        val width = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        val glowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = PlayerPrimary.toArgb()
            style = android.graphics.Paint.Style.FILL
            maskFilter = android.graphics.BlurMaskFilter(
                7.dp.toPx(),
                android.graphics.BlurMaskFilter.Blur.NORMAL
            )
        }
        val beamPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
        }
        val highlightPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            strokeWidth = 1.dp.toPx()
            strokeCap = android.graphics.Paint.Cap.ROUND
        }

        drawIntoCanvas { canvas ->
            val nativeCanvas = canvas.nativeCanvas
            values.forEachIndexed { index, value ->
                val barHeight = (size.height * value.coerceIn(0.04f, 1f))
                    .coerceAtLeast(2.dp.toPx())
                val left = index * (width + gap)
                val top = (size.height - barHeight) / 2f
                val right = left + width
                val bottom = top + barHeight
                val radius = width / 2f
                val rect = android.graphics.RectF(left, top, right, bottom)

                // Halo cian difuminado: el mismo principio visual que la espada de luz.
                nativeCanvas.drawRoundRect(
                    rect,
                    radius,
                    radius,
                    glowPaint
                )

                // Núcleo sólido degradado, sin capas translúcidas superpuestas.
                beamPaint.shader = android.graphics.LinearGradient(
                    left,
                    bottom,
                    right,
                    top,
                    intArrayOf(
                        PlayerPrimary.toArgb(),
                        PlayerAccentViolet.toArgb()
                    ),
                    null,
                    android.graphics.Shader.TileMode.CLAMP
                )
                nativeCanvas.drawRoundRect(rect, radius, radius, beamPaint)
                beamPaint.shader = null

                // Filo blanco central muy fino para dar sensación de luz intensa.
                val centerX = left + width / 2f
                nativeCanvas.drawLine(
                    centerX,
                    top + radius.coerceAtMost(barHeight / 2f),
                    centerX,
                    bottom - radius.coerceAtMost(barHeight / 2f),
                    highlightPaint
                )
            }
        }
        glowPaint.maskFilter = null
        beamPaint.shader = null
    }
}

private enum class GradientIconKind { EQUALIZER, QUEUE, CROSSFADE }

@Composable
private fun GradientActionIcon(
    contentDescription: String,
    onClick: () -> Unit,
    kind: GradientIconKind,
    enabled: Boolean = true,
    selected: Boolean = false
) {
    Box(
        Modifier.size(44.dp).border(androidx.compose.foundation.BorderStroke(1.5.dp, VibraGradient), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(22.dp)) {
            val alpha = if (enabled) 1f else 0.42f
            if (kind == GradientIconKind.EQUALIZER) {
                val heights = if (selected) listOf(0.82f, 0.48f, 0.70f, 0.56f) else listOf(0.48f, 0.82f, 0.56f, 0.70f)
                heights.forEachIndexed { index, fraction ->
                    val h = size.height * fraction
                    drawRoundRect(VibraGradient, androidx.compose.ui.geometry.Offset(size.width * (0.10f + index * 0.24f), (size.height - h) / 2f), androidx.compose.ui.geometry.Size(size.width * 0.17f, h), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), alpha = alpha)
                }
            } else if (kind == GradientIconKind.QUEUE) {
                for (index in 0..2) {
                    val y = size.height * (0.24f + index * 0.27f)
                    drawLine(VibraGradient, androidx.compose.ui.geometry.Offset(size.width * 0.28f, y), androidx.compose.ui.geometry.Offset(size.width * 0.88f, y), 2.dp.toPx(), StrokeCap.Round, alpha = alpha)
                    drawCircle(PlayerPrimary.copy(alpha = alpha), 1.6.dp.toPx(), androidx.compose.ui.geometry.Offset(size.width * 0.12f, y))
                }
            } else {
                val stroke = 2.2.dp.toPx()
                val upperStart = androidx.compose.ui.geometry.Offset(size.width * 0.16f, size.height * 0.34f)
                val upperEnd = androidx.compose.ui.geometry.Offset(size.width * 0.84f, size.height * 0.34f)
                val lowerStart = androidx.compose.ui.geometry.Offset(size.width * 0.84f, size.height * 0.68f)
                val lowerEnd = androidx.compose.ui.geometry.Offset(size.width * 0.16f, size.height * 0.68f)
                drawLine(VibraGradient, upperStart, upperEnd, stroke, StrokeCap.Round, alpha = alpha)
                drawLine(VibraGradient, upperEnd, androidx.compose.ui.geometry.Offset(size.width * 0.66f, size.height * 0.16f), stroke, StrokeCap.Round, alpha = alpha)
                drawLine(VibraGradient, upperEnd, androidx.compose.ui.geometry.Offset(size.width * 0.66f, size.height * 0.52f), stroke, StrokeCap.Round, alpha = alpha)
                drawLine(VibraGradient, lowerStart, lowerEnd, stroke, StrokeCap.Round, alpha = alpha)
                drawLine(VibraGradient, lowerEnd, androidx.compose.ui.geometry.Offset(size.width * 0.34f, size.height * 0.50f), stroke, StrokeCap.Round, alpha = alpha)
                drawLine(VibraGradient, lowerEnd, androidx.compose.ui.geometry.Offset(size.width * 0.34f, size.height * 0.86f), stroke, StrokeCap.Round, alpha = alpha)
            }
        }
    }
}


@Composable
private fun SpeedometerIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawArc(VibraGradient, 180f, 180f, false, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.90f)
        val angle = Math.toRadians(245.0)
        val radius = size.width * 0.39f
        val tip = androidx.compose.ui.geometry.Offset(center.x + kotlin.math.cos(angle).toFloat() * radius, center.y + kotlin.math.sin(angle).toFloat() * radius)
        drawLine(VibraGradient, center, tip, 2.dp.toPx(), StrokeCap.Round)
        val dx = tip.x - center.x
        val dy = tip.y - center.y
        val length = hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / length
        val uy = dy / length
        val tipLength = 2.dp.toPx()
        val halfWidth = 1.35.dp.toPx()
        val baseX = tip.x - ux * tipLength
        val baseY = tip.y - uy * tipLength
        val px = -uy * halfWidth
        val py = ux * halfWidth
        val needleTip = Path().apply {
            moveTo(tip.x + ux * tipLength, tip.y + uy * tipLength)
            lineTo(baseX + px, baseY + py)
            lineTo(baseX - px, baseY - py)
            close()
        }
        drawPath(needleTip, VibraGradient)
        drawCircle(PlayerPrimary, 1.8.dp.toPx(), center)
    }
}

private fun formatSpeed(speed: Float): String = when (speed) {
    1f -> "1.0×"
    2f -> "2.0×"
    else -> String.format(java.util.Locale.US, "%.2f×", speed)
}

private fun formatTime(milliseconds: Long): String {
    val seconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}


@Composable
private fun PlaybackQueueDialog(
    controller: MediaController,
    onDismiss: () -> Unit
) {
    var queueRevision by remember { mutableIntStateOf(0) }
    // La revisión local fuerza la lectura de la cola actual tras reordenar o quitar elementos.
    val queue = remember(controller, queueRevision) {
        List(controller.mediaItemCount) { index -> controller.getMediaItemAt(index) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Cola de reproducción", color = PlayerTextPrimary, fontWeight = FontWeight.Bold)
                Text(
                    "${queue.size} canciones",
                    color = PlayerTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        text = {
            if (queue.isEmpty()) {
                Text("No hay canciones en la cola.", color = PlayerTextSecondary)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    queue.forEachIndexed { index, item ->
                        val metadata = item.mediaMetadata
                        val selected = index == controller.currentMediaItemIndex
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) PlayerPrimary.copy(alpha = 0.14f) else PlayerSurface.copy(alpha = 0.55f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Sin título",
                                        color = if (selected) PlayerPrimary else PlayerTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Text(
                                        metadata.artist?.toString() ?: "Artista desconocido",
                                        color = PlayerTextSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = {
                                    controller.seekTo(index, 0L)
                                    controller.play()
                                    onDismiss()
                                }) { Text(if (selected) "Sonando" else "Reproducir", color = PlayerPrimary) }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    enabled = index > 0,
                                    onClick = {
                                        controller.moveMediaItem(index, index - 1)
                                        queueRevision++
                                    }
                                ) { Text("Subir", color = PlayerTextPrimary) }
                                TextButton(
                                    enabled = index < queue.lastIndex,
                                    onClick = {
                                        controller.moveMediaItem(index, index + 1)
                                        queueRevision++
                                    }
                                ) { Text("Bajar", color = PlayerTextPrimary) }
                                TextButton(
                                    onClick = {
                                        controller.removeMediaItem(index)
                                        queueRevision++
                                    }
                                ) { Text("Quitar", color = PlayerTextSecondary) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = PlayerPrimary) }
        },
        containerColor = PlayerBackground,
        shape = RoundedCornerShape(24.dp)
    )
}
