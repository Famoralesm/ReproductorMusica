package cl.felipemorales.reproductormusica.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

private val ColorOnPrimary = androidx.compose.ui.graphics.Color(0xFF071323)

@Composable
fun ReproductorMusicaAndroidTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(context) { VibraThemeState.load(context) }
    val colorScheme = darkColorScheme(
        primary = PlayerPrimary,
        onPrimary = ColorOnPrimary,
        secondary = PlayerSecondary,
        background = PlayerBackground,
        onBackground = PlayerTextPrimary,
        surface = PlayerSurface,
        onSurface = PlayerTextPrimary,
        surfaceVariant = PlayerSurfaceElevated,
        onSurfaceVariant = PlayerTextSecondary,
        outline = PlayerOutline
    )
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
