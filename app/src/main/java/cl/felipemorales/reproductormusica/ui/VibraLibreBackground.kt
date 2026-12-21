package cl.felipemorales.reproductormusica.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackground
import cl.felipemorales.reproductormusica.ui.theme.PlayerBackgroundViolet
import cl.felipemorales.reproductormusica.ui.theme.VibraThemeState
import kotlinx.coroutines.delay

@Composable
fun VibraLibreBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val theme = VibraThemeState.selectedTheme
    val intervalSeconds = VibraThemeState.transitionSeconds
    var imageIndex by remember(theme, intervalSeconds) { mutableIntStateOf(VibraThemeState.imageIndexAt()) }
    val images = theme.images

    LaunchedEffect(theme, intervalSeconds) {
        while (images.size > 1) {
            imageIndex = VibraThemeState.imageIndexAt()
            val intervalMs = intervalSeconds * 1_000L
            val now = System.currentTimeMillis()
            val nextBoundary = ((now / intervalMs) + 1L) * intervalMs
            delay((nextBoundary - now).coerceAtLeast(250L))
        }
    }

    Box(modifier) {
        Crossfade(
            targetState = images[imageIndex],
            animationSpec = tween(durationMillis = 2800),
            label = "vibra-background-crossfade"
        ) { imageResource ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.deep)
            ) {
                // Capa ambiental: completa el espacio sobrante sin deformar
                // la ilustración principal.
                Image(
                    painter = painterResource(imageResource),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = 0.34f,
                    filterQuality = FilterQuality.High
                )
                // Capa principal: muestra la imagen completa, sin recortar
                // sus elementos importantes ni estirar sus proporciones.
                Image(
                    painter = painterResource(imageResource),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.High
                )
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        PlayerBackground.copy(alpha = 0.30f),
                        PlayerBackgroundViolet.copy(alpha = 0.16f),
                        Color(0x33030611),
                        PlayerBackground.copy(alpha = 0.38f)
                    )
                )
            )
        )
        content()
    }
}
