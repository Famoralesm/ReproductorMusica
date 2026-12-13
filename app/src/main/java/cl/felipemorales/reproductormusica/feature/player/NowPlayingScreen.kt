package cl.felipemorales.reproductormusica.feature.player

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import kotlinx.coroutines.delay
import cl.felipemorales.reproductormusica.ui.theme.*

@Composable
fun NowPlayingScreen(
    controller: MediaController?,
    onBack: () -> Unit
) {
    var position by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("Nada se está reproduciendo") }
    var artist by remember { mutableStateOf("Elige una canción de tu biblioteca") }
    var artworkUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var speed by remember { mutableFloatStateOf(1f) }
    var selectedSpeed by remember { mutableFloatStateOf(1f) }
    var repeatMode by remember { mutableStateOf(Player.REPEAT_MODE_OFF) }
    var shuffle by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var speedMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(controller) {
        while (true) {
            if (controller != null) {
                val metadata = controller.mediaMetadata
                title = metadata.title?.toString() ?: "Sin título"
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

    val context = LocalContext.current
    val artwork by produceState<android.graphics.Bitmap?>(null, artworkUri) {
        value = artworkUri?.let { uri ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(PlayerBackground, PlayerBackgroundBlue, PlayerBackgroundViolet, PlayerBackground)))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Text("⌄", color = PlayerTextPrimary, style = MaterialTheme.typography.headlineMedium) }
            Spacer(Modifier.weight(1f))
            Text("REPRODUCIENDO", color = PlayerPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, letterSpacing = 2.dp.value.sp)
            Spacer(Modifier.weight(1f))
            Text("♫", color = PlayerSecondary, style = MaterialTheme.typography.titleLarge)
        }

        Surface(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).padding(horizontal = 12.dp),
            shape = RoundedCornerShape(28.dp),
            color = PlayerSurfaceElevated
        ) {
            Box(Modifier.fillMaxWidth().height(270.dp), contentAlignment = Alignment.Center) {
                if (artwork != null) {
                    Image(artwork!!.asImageBitmap(), contentDescription = "Carátula de $title", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Text("♫", color = PlayerPrimary, style = MaterialTheme.typography.displayLarge)
                }
            }
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = PlayerTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, color = PlayerTextSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Slider(
            value = if (duration > 0f) position.coerceIn(0f, duration) else 0f,
            onValueChange = { dragging = true; position = it },
            onValueChangeFinished = {
                if (controller != null) controller.seekTo(position.toLong())
                dragging = false
            },
            valueRange = 0f..(duration.coerceAtLeast(1f)),
            enabled = controller != null && duration > 0f
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(position.toLong()), color = PlayerTextSecondary, style = MaterialTheme.typography.labelSmall)
            Text(formatTime(duration.toLong()), color = PlayerTextSecondary, style = MaterialTheme.typography.labelSmall)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { controller?.shuffleModeEnabled = !shuffle }) {
                Text(if (shuffle) "🔀" else "⇄", color = if (shuffle) PlayerPrimary else PlayerTextSecondary)
            }
            IconButton(onClick = { controller?.seekToPrevious() }) { Text("|◀", color = PlayerTextPrimary, style = MaterialTheme.typography.headlineSmall) }
            Button(
                onClick = {
                    if (controller?.isPlaying == true) controller.pause() else controller?.play()
                },
                modifier = Modifier.size(66.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground)
            ) { Text(if (isPlaying) "Ⅱ" else "▶", style = MaterialTheme.typography.headlineMedium) }
            IconButton(onClick = { controller?.seekToNext() }) { Text("▶|", color = PlayerTextPrimary, style = MaterialTheme.typography.headlineSmall) }
            IconButton(onClick = {
                val next = when (repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
                controller?.repeatMode = next
            }) {
                Text(when (repeatMode) { Player.REPEAT_MODE_ONE -> "↻¹"; Player.REPEAT_MODE_ALL -> "↻"; else -> "↻" },
                    color = if (repeatMode == Player.REPEAT_MODE_OFF) PlayerTextSecondary else PlayerPrimary)
            }
        }

        Box {
            Surface(
                onClick = { selectedSpeed = speed; speedMenuExpanded = true },
                enabled = controller != null,
                shape = RoundedCornerShape(18.dp),
                color = PlayerSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, PlayerOutline)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SpeedometerIcon(Modifier.size(width = 42.dp, height = 28.dp))
                    Text(formatSpeed(speed), color = PlayerPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            DropdownMenu(
                expanded = speedMenuExpanded,
                onDismissRequest = { speedMenuExpanded = false }
            ) {
                Text(
                    "VELOCIDAD DE REPRODUCCIÓN",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = PlayerTextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { rate ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (rate == 1f) "Normal · 1.0×" else formatSpeed(rate),
                                color = if (selectedSpeed == rate) PlayerPrimary else PlayerTextPrimary
                            )
                        },
                        onClick = { selectedSpeed = rate }
                    )
                }
                Button(
                    onClick = {
                        controller?.setPlaybackSpeed(selectedSpeed)
                        speedMenuExpanded = false
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    enabled = controller != null,
                    colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground)
                ) {
                    Text("Usar", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (controller == null) {
            CircularProgressIndicator(color = PlayerPrimary)
        }
    }
}

@Composable
private fun SpeedometerIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = PlayerPrimary,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            style = stroke
        )
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.88f)
        val radius = size.width * 0.36f
        val angle = Math.toRadians(135.0)
        drawLine(
            color = PlayerSecondary,
            start = center,
            end = androidx.compose.ui.geometry.Offset(
                center.x + kotlin.math.cos(angle).toFloat() * radius,
                center.y + kotlin.math.sin(angle).toFloat() * radius
            ),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(color = PlayerSecondary, radius = 2.5.dp.toPx(), center = center)
    }
}

private fun formatSpeed(speed: Float): String = when (speed) {
    1f -> "1.0×"
    2f -> "2.0×"
    else -> String.format(java.util.Locale.US, "%s×", speed)
}

private fun formatTime(milliseconds: Long): String {
    val seconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}
