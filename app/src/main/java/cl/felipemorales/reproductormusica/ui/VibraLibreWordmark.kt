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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.felipemorales.reproductormusica.ui.theme.VibraThemeState

/**
 * Logotipo de VibraLibre. La decoración animada se limita al tema Galaxy
 * para no alterar la identidad visual de los demás fondos.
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
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
        label = "fairy-flight"
    )
    val glow = theme.primary
    val violet = theme.accent

    Box(
        modifier = modifier.fillMaxWidth().height(fontSize.value.dp * 2.25f),
        contentAlignment = Alignment.CenterStart
    ) {
        if (galaxy) {
            Canvas(Modifier.fillMaxWidth().height(fontSize.value.dp * 2.25f)) {
                val baseline = size.height * 0.62f
                val rootPaintColor = glow.copy(alpha = 0.92f)
                val rootPaths = listOf(
                    Path().apply {
                        moveTo(size.width * 0.17f, baseline)
                        cubicTo(size.width * 0.14f, baseline + 8.dp.toPx(), size.width * 0.20f, baseline + 12.dp.toPx(), size.width * 0.16f, size.height)
                    },
                    Path().apply {
                        moveTo(size.width * 0.36f, baseline)
                        cubicTo(size.width * 0.39f, baseline + 8.dp.toPx(), size.width * 0.33f, baseline + 13.dp.toPx(), size.width * 0.37f, size.height)
                    },
                    Path().apply {
                        moveTo(size.width * 0.55f, baseline)
                        cubicTo(size.width * 0.51f, baseline + 7.dp.toPx(), size.width * 0.58f, baseline + 11.dp.toPx(), size.width * 0.54f, size.height)
                    },
                    Path().apply {
                        moveTo(size.width * 0.73f, baseline)
                        cubicTo(size.width * 0.76f, baseline + 7.dp.toPx(), size.width * 0.70f, baseline + 12.dp.toPx(), size.width * 0.75f, size.height)
                    }
                )
                rootPaths.forEachIndexed { index, path ->
                    drawPath(path, if (index % 2 == 0) glow else violet, style = Stroke(width = 1.35.dp.toPx()))
                    val branch = Path().apply {
                        val x = listOf(0.17f, 0.36f, 0.55f, 0.73f)[index]
                        moveTo(size.width * x, baseline + 7.dp.toPx())
                        cubicTo(size.width * (x - 0.035f), baseline + 9.dp.toPx(), size.width * (x - 0.045f), baseline + 13.dp.toPx(), size.width * (x - 0.06f), baseline + 15.dp.toPx())
                    }
                    drawPath(branch, rootPaintColor, style = Stroke(width = 0.8.dp.toPx()))
                }

                // Tres pequeñas hadas de luz: alas, cuerpo y estela luminosa.
                val fairyXs = listOf(0.80f, 0.91f, 0.64f)
                fairyXs.forEachIndexed { index, baseX ->
                    val phase = (flight + index * 0.29f) % 1f
                    val x = size.width * baseX + kotlin.math.sin(phase * Math.PI * 2).toFloat() * 7.dp.toPx()
                    val y = size.height * (0.22f + index * 0.12f) + kotlin.math.cos(phase * Math.PI * 2).toFloat() * 4.dp.toPx()
                    val color = if (index % 2 == 0) glow else violet
                    drawCircle(color.copy(alpha = 0.24f), 7.dp.toPx(), Offset(x, y))
                    drawCircle(Color.White, 1.5.dp.toPx(), Offset(x, y))
                    drawCircle(color, 2.8.dp.toPx(), Offset(x - 3.dp.toPx(), y - 2.dp.toPx()))
                    drawCircle(color, 2.8.dp.toPx(), Offset(x + 3.dp.toPx(), y - 2.dp.toPx()))
                    drawLine(Color.White.copy(alpha = 0.9f), Offset(x, y + 2.dp.toPx()), Offset(x, y + 6.dp.toPx()), 1.dp.toPx())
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
                brush = if (galaxy) Brush.horizontalGradient(listOf(Color.White, Color(0xFF8DEBFF), Color(0xFFB59CFF), Color.White))
                    else Brush.horizontalGradient(listOf(glow, violet))
            ),
            maxLines = 1,
            overflow = TextOverflow.Visible
        )
    }
}
