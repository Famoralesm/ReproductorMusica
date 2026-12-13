package cl.felipemorales.reproductormusica.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PlayerDarkColorScheme = darkColorScheme(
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

private val ColorOnPrimary = androidx.compose.ui.graphics.Color(0xFF17200D)

@Composable
fun ReproductorMusicaAndroidTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PlayerDarkColorScheme,
        typography = Typography,
        content = content
    )
}
