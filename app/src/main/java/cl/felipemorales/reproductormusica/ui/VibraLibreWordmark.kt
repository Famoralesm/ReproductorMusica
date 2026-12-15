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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.felipemorales.reproductormusica.ui.theme.VibraThemeState
import kotlin.math.cos
import kotlin.math.sin

/**
 * Logotipo de VibraLibre. Galaxy incorpora raíces luminosas y pequeñas hadas
 * que orbitan lentamente el nombre; los demás temas conservan su degradado.
 */
@Composable
fun VibraLibreWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 20.sp
) {
    val theme = VibraThemeState.selectedTheme
    val galaxy = theme.name == "GALAXY"
    val transition = rememberInfiniteTransition(label = "vibralibre-fairies")
    val flight by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7600), RepeatMode.Restart),
        label = "fairy-orbit"
    )
    val glow = theme.primary
    val violet = theme.accent
    val logoHeight = fontSize.value.dp * 2.45f

    Box(
        modifier = modifier.fillMaxWidth().height(logoHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        if (galaxy) {
            Canvas(Modifier.fillMaxWidth().height(logoHeight)) {
                val baseline = size.height * 0.61f
                val rootPositions = listOf(0.10f, 0.27f, 0.45f, 0.63f, 0.79f)
                rootPositions.forEachIndexed { index, position ->
                    val x = size.width * position
                    val root = Path().apply {
                        moveTo(x, baseline - 1.dp.toPx())
                        cubicTo(
                            x - 2.dp.toPx(), baseline + 5.dp.toPx(),
                            x + if (index % 2 == 0) 3.dp.toPx() else -3.dp.toPx(), baseline + 11.dp.toPx(),
                            x + if (index % 2 == 0) -2.dp.toPx() else 2.dp.toPx(), size.height * 0.94f
                        )
                    }
                    drawPath(
                        root,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), glow.copy(alpha = 0.75f), violet.copy(alpha = 0.5f))),
                        style = Stroke(width = 1.15.dp.toPx())
                    )
                    val branch = Path().apply {
                        moveTo(x, baseline + 7.dp.toPx())
                        quadraticTo(x - 4.dp.toPx(), baseline + 10.dp.toPx(), x - 6.dp.toPx(), baseline + 14.dp.toPx())
                        moveTo(x, baseline + 9.dp.toPx())
                        quadraticTo(x + 4.dp.toPx(), baseline + 12.dp.toPx(), x + 6.dp.toPx(), baseline + 16.dp.toPx())
                    }
                    drawPath(branch, glow.copy(alpha = 0.82f), style = Stroke(width = 0.8.dp.toPx()))
                }

                // Tres hadas recorren órbitas elípticas alrededor del nombre.
                val logoWidth = fontSize.value * 7.3f
                val centerX = logoWidth * 0.51f
                val centerY = size.height * 0.43f
                val radiusX = logoWidth * 0.49f
                val radiusY = size.height * 0.34f
                repeat(3) { index ->
                    val angle = (flight * 2.0 * Math.PI + index * (2.0 * Math.PI / 3.0))
                    val x = centerX + radiusX * cos(angle).toFloat()
                    val y = centerY + radiusY * sin(angle).toFloat()
                    val fairyColor = if (index == 1) violet else glow
                    drawCircle(fairyColor.copy(alpha = 0.18f), 8.dp.toPx(), Offset(x, y))
                    drawCircle(fairyColor.copy(alpha = 0.72f), 3.2.dp.toPx(), Offset(x, y))
                    drawCircle(Color.White, 1.65.dp.toPx(), Offset(x, y))
                    drawOval(
                        fairyColor.copy(alpha = 0.9f),
                        topLeft = Offset(x - 5.dp.toPx(), y - 3.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(4.dp.toPx(), 2.6.dp.toPx())
                    )
                    drawOval(
                        fairyColor.copy(alpha = 0.9f),
                        topLeft = Offset(x + 1.dp.toPx(), y - 3.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(4.dp.toPx(), 2.6.dp.toPx())
                    )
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
                brush = if (galaxy) Brush.horizontalGradient(listOf(Color.White, Color(0xFFF5FCFF), Color.White))
                    else Brush.horizontalGradient(listOf(glow, violet)),
                shadow = if (galaxy) Shadow(
                    color = Color.White.copy(alpha = 0.92f),
                    offset = Offset.Zero,
                    blurRadius = 18f
                ) else null
            ),
            maxLines = 1,
            overflow = TextOverflow.Visible
        )
    }
}
