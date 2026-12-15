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
        val namePanel = RectF(54f, 414f, SIZE - 54f, 486f)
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
            textSize = 54f
            typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
            setShadowLayer(14f, 0f, 0f, theme.accent.toArgb())
        }
        val title = "VibraLibre"
        val titleX = (SIZE - titlePaint.measureText(title)) / 2f + 20f
        val titleY = 465f
        val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 58f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            setShadowLayer(16f, 0f, 0f, theme.primary.toArgb())
        }
        canvas.drawText("♫", titleX - 62f, titleY, markPaint)
        canvas.drawText(title, titleX, titleY, titlePaint)

        return ByteArrayOutputStream().use { stream ->
            output.compress(Bitmap.CompressFormat.JPEG, 88, stream)
            output.recycle()
            stream.toByteArray()
        }
    }
}
