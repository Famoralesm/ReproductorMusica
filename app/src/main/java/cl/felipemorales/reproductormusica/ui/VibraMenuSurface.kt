package cl.felipemorales.reproductormusica.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import cl.felipemorales.reproductormusica.ui.theme.PlayerPrimary
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackgroundViolet
import cl.felipemorales.reproductormusica.ui.theme.PlayerAccentViolet

/**
 * Superficie estándar de menús de VibraLibre: oscura, translúcida y con borde neón.
 */
fun Modifier.vibraMenuSurface() : Modifier {
    val shape = RoundedCornerShape(18.dp)
    val gradient = Brush.linearGradient(
        listOf(PlayerPrimary, PlayerBackgroundViolet, PlayerAccentViolet, PlayerPrimary)
    )
    return this
        .background(Color(0xE6101830), shape)
        .border(1.dp, gradient, shape)
}
