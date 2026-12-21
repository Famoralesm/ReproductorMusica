package cl.felipemorales.reproductormusica.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerAccentViolet

/**
 * Superficie translúcida de menús con borde en el degradado del tema activo.
 */
fun Modifier.vibraMenuSurface(
    primary: Color = PlayerPrimary,
    accent: Color = PlayerAccentViolet,
    backgroundAlpha: Float = 0.70f
): Modifier {
    val shape = RoundedCornerShape(18.dp)
    val gradient = Brush.linearGradient(listOf(primary, accent))
    return this
        .background(Color(0xFF101830).copy(alpha = backgroundAlpha.coerceIn(0f, 1f)), shape)
        .border(1.dp, gradient, shape)
}
