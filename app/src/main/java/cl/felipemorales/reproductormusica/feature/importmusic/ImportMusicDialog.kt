package cl.felipemorales.reproductormusica.feature.importmusic

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackground
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ImportMusicDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var youtubeUrl by remember { mutableStateOf("") }
    var pendingSource by remember { mutableStateOf<Uri?>(null) }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/mpeg")
    ) { destination ->
        val source = pendingSource
        if (source != null && destination != null) {
            scope.launch {
                val result = runCatching { copyToUri(context, source, destination) }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        if (result.isSuccess) "Audio importado correctamente" else "No se pudo importar el audio",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
        pendingSource = null
    }

    val openAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(source, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                scope.launch {
                    val result = runCatching { copyToMusicFolder(context, source) }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context,
                            if (result.isSuccess) "Guardado en Música/VibraLibre/Importadas" else "No se pudo importar el audio",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } else {
                pendingSource = source
                createDocument.launch(displayName(context, source))
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir música", color = PlayerTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Enlace de YouTube", color = PlayerTextPrimary, fontWeight = FontWeight.SemiBold)
                TextField(
                    value = youtubeUrl,
                    onValueChange = { youtubeUrl = it.trim() },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("https://youtu.be/...") }
                )
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(youtubeUrl)))
                        }.onFailure {
                            Toast.makeText(context, "No se pudo abrir el enlace", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = youtubeUrl.startsWith("https://www.youtube.com/") ||
                        youtubeUrl.startsWith("https://youtube.com/") ||
                        youtubeUrl.startsWith("https://youtu.be/"),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground)
                ) { Text("Abrir en YouTube", fontWeight = FontWeight.Bold) }
                Text(
                    "VibraLibre no extrae ni convierte audio desde videos de YouTube. Para incorporar música, importa archivos de audio que tengas derecho a utilizar.",
                    color = PlayerTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Importar archivo de audio", color = PlayerTextPrimary, fontWeight = FontWeight.SemiBold)
                Button(
                    onClick = { openAudio.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PlayerPrimary, contentColor = PlayerBackground)
                ) { Text("Seleccionar MP3 / audio") }
                Text(
                    "Destino en Android 10 o superior: Música/VibraLibre/Importadas. En versiones anteriores podrás elegir dónde guardar el archivo.",
                    color = PlayerTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar", color = PlayerPrimary) } },
        containerColor = PlayerBackground,
        shape = RoundedCornerShape(24.dp)
    )
}

private suspend fun copyToMusicFolder(context: Context, source: Uri): Uri = withContext(Dispatchers.IO) {
    val name = displayName(context, source)
    val mimeType = context.contentResolver.getType(source) ?: "audio/mpeg"
    val values = ContentValues().apply {
        put(MediaStore.Audio.Media.DISPLAY_NAME, name)
        put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/VibraLibre/Importadas")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val destination = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("No se pudo crear el archivo de destino")
    try {
        context.contentResolver.openInputStream(source).use { input ->
            requireNotNull(input) { "No se pudo leer el archivo seleccionado" }
            context.contentResolver.openOutputStream(destination, "w").use { output ->
                requireNotNull(output) { "No se pudo escribir el archivo" }
                input.copyTo(output)
            }
        }
        context.contentResolver.update(destination, ContentValues().apply {
            put(MediaStore.Audio.Media.IS_PENDING, 0)
        }, null, null)
        destination
    } catch (error: Exception) {
        context.contentResolver.delete(destination, null, null)
        throw error
    }
}

private suspend fun copyToUri(context: Context, source: Uri, destination: Uri) = withContext(Dispatchers.IO) {
    context.contentResolver.openInputStream(source).use { input ->
        requireNotNull(input) { "No se pudo leer el archivo seleccionado" }
        context.contentResolver.openOutputStream(destination, "w").use { output ->
            requireNotNull(output) { "No se pudo escribir el archivo" }
            input.copyTo(output)
        }
    }
}

private fun displayName(context: Context, uri: Uri): String {
    val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
    return cursor?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }?.takeIf { it.isNotBlank() } ?: "audio_importado.mp3"
}
