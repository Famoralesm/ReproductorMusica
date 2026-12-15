package cl.felipemorales.reproductormusica.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.felipemorales.reproductormusica.ui.theme.VibraThemeState
import kotlin.math.cos
import kotlin.math.sin

/**
 * Identidad animada de VibraLibre. Las mariposas revolotean suavemente
 * alrededor del nombre en todos los temas; Galaxy conserva su brillo blanco.
 */
@Composable
fun VibraLibreWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 20.sp
) {
    val theme = VibraThemeState.selectedTheme
    val galaxy = theme.name == "GALAXY"
    val transition = rememberInfiniteTransition(label = "vibralibre-butterflies")
    val flight by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9200), RepeatMode.Restart),
        label = "butterfly-flight"
    )
    val primary = theme.primary
    val accent = theme.accent
    val logoHeight = fontSize.value.dp * 2.15f

    Box(
        modifier = modifier.fillMaxWidth().height(logoHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(Modifier.fillMaxWidth().height(logoHeight)) {
            val logoWidth = fontSize.value * 7.4f
            val centerX = logoWidth * 0.52f
            val centerY = size.height * 0.48f
            val radiusX = logoWidth * 0.47f
            val radiusY = size.height * 0.34f

            repeat(3) { index ->
                val angle = flight * 2.0 * Math.PI + index * (2.0 * Math.PI / 3.0)
                val drift = sin(angle * 2.0).toFloat() * 2.2.dp.toPx()
                val x = centerX + radiusX * cos(angle).toFloat()
                val y = centerY + radiusY * sin(angle).toFloat() + drift
                val butterflyColor = when (index) {
                    0 -> primary
                    1 -> accent
                    else -> if (galaxy) Color(0xFFB9E8FF) else primary.copy(alpha = 0.86f)
                }
                val wingWidth = 5.2.dp.toPx()
                val wingHeight = 7.0.dp.toPx()

                // Halo tenue para que se distingan sin tapar el nombre.
                drawCircle(butterflyColor.copy(alpha = 0.14f), 10.dp.toPx(), Offset(x, y))

                rotate(-24f + sin(angle).toFloat() * 18f, pivot = Offset(x, y)) {
                    drawOval(
                        butterflyColor.copy(alpha = 0.92f),
                        topLeft = Offset(x - wingWidth - 0.7.dp.toPx(), y - wingHeight / 2f),
                        size = Size(wingWidth, wingHeight)
                    )
                    drawOval(
                        butterflyColor.copy(alpha = 0.92f),
                        topLeft = Offset(x + 0.7.dp.toPx(), y - wingHeight / 2f),
                        size = Size(wingWidth, wingHeight)
                    )
                    drawLine(
                        Color.White.copy(alpha = 0.95f),
                        Offset(x, y - 4.dp.toPx()),
                        Offset(x, y + 4.dp.toPx()),
                        strokeWidth = 1.35.dp.toPx()
                    )
                    drawCircle(Color.White, 1.25.dp.toPx(), Offset(x, y - 4.dp.toPx()))
                }
            }
        }

        Text(
            text = "VibraLibre",
            modifier = Modifier.align(Alignment.CenterStart),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = fontSize,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                brush = if (galaxy) {
                    Brush.horizontalGradient(listOf(Color.White, Color(0xFFF5FCFF), Color.White))
                } else {
                    Brush.horizontalGradient(listOf(primary, accent))
                },
                shadow = if (galaxy) {
                    Shadow(
                        color = Color.White.copy(alpha = 0.92f),
                        offset = Offset.Zero,
                        blurRadius = 18f
                    )
                } else {
                    Shadow(
                        color = primary.copy(alpha = 0.48f),
                        offset = Offset.Zero,
                        blurRadius = 12f
                    )
                }
            ),
            maxLines = 1,
            overflow = TextOverflow.Visible
        )
    }
}
