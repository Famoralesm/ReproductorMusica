package cl.felipemorales.reproductormusica.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import cl.felipemorales.reproductormusica.ui.theme.VibraTheme
import java.io.ByteArrayOutputStream

/** Carátula alternativa local para la notificación multimedia. */
internal object VibraNotificationArtwork {
    private const val SIZE = 512

    fun create(context: Context, theme: VibraTheme, imageIndex: Int, originalArtwork: ByteArray? = null): ByteArray {
        val source = originalArtwork?.takeIf { it.isNotEmpty() }?.let {
            BitmapFactory.decodeByteArray(it, 0, it.size)
        } ?: run {
            val resourceId = theme.images[imageIndex.coerceIn(theme.images.indices)]
            BitmapFactory.decodeResource(context.resources, resourceId)
        } ?: error("No se pudo decodificar la carátula ni el fondo del tema")
        val output = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val scale = maxOf(SIZE.toFloat() / source.width, SIZE.toFloat() / source.height)
        val scaledWidth = (source.width * scale).toInt()
        val scaledHeight = (source.height * scale).toInt()
        val left = (SIZE - scaledWidth) / 2
        val top = (SIZE - scaledHeight) / 2
        canvas.drawBitmap(
            source, null, Rect(left, top, left + scaledWidth, top + scaledHeight),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        source.recycle()

        val overlay = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, SIZE * 0.55f, 0f, SIZE.toFloat(),
                intArrayOf(0x00000000, 0xCC050713.toInt()), null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), overlay)

        val border = RectF(18f, 18f, SIZE - 18f, SIZE - 18f)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 16f
            shader = LinearGradient(
                0f, 0f, SIZE.toFloat(), SIZE.toFloat(),
                theme.primary.toArgb(), theme.accent.toArgb(), Shader.TileMode.CLAMP
            )
            setShadowLayer(24f, 0f, 0f, theme.primary.toArgb())
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 30f
            alpha = 92
            shader = LinearGradient(
                0f, 0f, SIZE.toFloat(), SIZE.toFloat(),
                theme.primary.toArgb(), theme.accent.toArgb(), Shader.TileMode.CLAMP
            )
            setShadowLayer(30f, 0f, 0f, theme.accent.toArgb())
        }
        canvas.drawRoundRect(border, 54f, 54f, glowPaint)
        canvas.drawRoundRect(border, 54f, 54f, borderPaint)

        // Franja oscura para que el nombre de la app siga legible al reducirse
        // la carátula dentro de la notificación multimedia.
        val namePanel = RectF(42f, 326f, SIZE - 42f, 456f)
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCC050713.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(namePanel, 30f, 30f, panelPaint)
        val panelBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.primary.toArgb()
            style = Paint.Style.STROKE
            strokeWidth = 3f
            setShadowLayer(14f, 0f, 0f, theme.primary.toArgb())
        }
        canvas.drawRoundRect(namePanel, 30f, 30f, panelBorder)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 68f
            typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
            setShadowLayer(14f, 0f, 0f, theme.accent.toArgb())
        }
        val title = "VibraLibre"
        val titleX = (SIZE - titlePaint.measureText(title)) / 2f
        val titleY = 408f
        val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 0f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            setShadowLayer(16f, 0f, 0f, theme.primary.toArgb())
        }
        canvas.drawText(title, titleX, titleY, titlePaint)

        if (theme.name == "GALAXY") {
            val rootPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), theme.primary.toArgb(), theme.accent.toArgb(), Shader.TileMode.CLAMP)
                setShadowLayer(14f, 0f, 0f, theme.primary.toArgb())
            }
            val roots = listOf(0.23f, 0.39f, 0.56f, 0.73f).map { x ->
                android.graphics.Path().apply {
                    moveTo(SIZE * x, titleY + 5f)
                    cubicTo(SIZE * (x - 0.025f), titleY + 20f, SIZE * (x + 0.025f), titleY + 29f, SIZE * (x - 0.01f), 452f)
                    lineTo(SIZE * (x - 0.06f), 466f)
                    moveTo(SIZE * (x - 0.01f), 452f)
                    lineTo(SIZE * (x + 0.035f), 466f)
                }
            }
            roots.forEach { canvas.drawPath(it, rootPaint) }

            val fairyGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.primary.toArgb()
                setShadowLayer(18f, 0f, 0f, theme.accent.toArgb())
            }
            val fairyCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
            listOf(86f to 310f, 420f to 290f, 368f to 330f).forEachIndexed { index, point ->
                val (x, y) = point
                fairyGlow.color = if (index % 2 == 0) theme.primary.toArgb() else theme.accent.toArgb()
                canvas.drawCircle(x, y, 8f, fairyGlow)
                canvas.drawCircle(x - 9f, y - 5f, 6f, fairyGlow)
                canvas.drawCircle(x + 9f, y - 5f, 6f, fairyGlow)
                canvas.drawCircle(x, y, 3.5f, fairyCore)
                canvas.drawLine(x, y + 5f, x - 3f, y + 18f, fairyCore)
            }
        }

        return ByteArrayOutputStream().use { stream ->
            output.compress(Bitmap.CompressFormat.JPEG, 88, stream)
            output.recycle()
            stream.toByteArray()
        }
    }
}
