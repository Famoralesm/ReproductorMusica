package cl.felipemorales.reproductormusica.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class VibraTheme(
    val label: String,
    val primary: Color,
    val accent: Color,
    val deep: Color,
    val images: List<Int>
) {
    GALAXY(
        "Galaxia",
        Color(0xFF55C8FF),
        Color(0xFF9B6BFF),
        Color(0xFF17103A),
        listOf(
            cl.felipemorales.reproductormusica.R.drawable.universo,
            cl.felipemorales.reproductormusica.R.drawable.universo2,
            cl.felipemorales.reproductormusica.R.drawable.universo3,
            cl.felipemorales.reproductormusica.R.drawable.universo4,
            cl.felipemorales.reproductormusica.R.drawable.universo5,
            cl.felipemorales.reproductormusica.R.drawable.universo6
        )
    ),
    FOREST("Bosque eléctrico", Color(0xFF75F06A), Color(0xFF00D6A3), Color(0xFF082B27), listOf(cl.felipemorales.reproductormusica.R.drawable.vibra_bosque, cl.felipemorales.reproductormusica.R.drawable.vibra_bosque2, cl.felipemorales.reproductormusica.R.drawable.vibra_bosque3)),
    DESERT("Desierto", Color(0xFFFFC46B), Color(0xFFFF7A45), Color(0xFF382014), listOf(cl.felipemorales.reproductormusica.R.drawable.vibra_desierto, cl.felipemorales.reproductormusica.R.drawable.vibra_desierto2, cl.felipemorales.reproductormusica.R.drawable.vibra_desierto3)),
    RIVER("Río", Color(0xFF55F0D0), Color(0xFF398DFF), Color(0xFF082B39), listOf(cl.felipemorales.reproductormusica.R.drawable.vibra_rio, cl.felipemorales.reproductormusica.R.drawable.vibra_rio2, cl.felipemorales.reproductormusica.R.drawable.vibra_rio3)),
    OCEAN("Océano", Color(0xFF48CFFF), Color(0xFF176BFF), Color(0xFF061D43), listOf(cl.felipemorales.reproductormusica.R.drawable.vibra_mar, cl.felipemorales.reproductormusica.R.drawable.vibra_mar2, cl.felipemorales.reproductormusica.R.drawable.vibra_mar3))
}

object VibraThemeState {
    private const val PREFS = "vibra_theme_preferences"
    private const val KEY_THEME = "selected_theme"
    private const val KEY_INTERVAL = "background_transition_seconds"

    var selectedTheme by mutableStateOf(VibraTheme.GALAXY)
        private set
    var transitionSeconds by mutableIntStateOf(20)
        private set

    fun load(context: Context) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        selectedTheme = runCatching {
            VibraTheme.valueOf(preferences.getString(KEY_THEME, VibraTheme.GALAXY.name) ?: VibraTheme.GALAXY.name)
        }.getOrDefault(VibraTheme.GALAXY)
        transitionSeconds = preferences.getInt(KEY_INTERVAL, 20).coerceIn(10, 120)
    }

    fun select(context: Context, theme: VibraTheme) {
        selectedTheme = theme
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_THEME, theme.name).apply()
    }

    /**
     * Índice sincronizado con el reloj para que el fondo de la UI y el
     * artwork alternativo de la notificación compartan la misma secuencia.
     */
    fun imageIndexAt(nowMillis: Long = System.currentTimeMillis()): Int {
        val intervalMs = transitionSeconds.coerceIn(10, 120) * 1_000L
        return ((nowMillis / intervalMs) % selectedTheme.images.size).toInt()
    }

    fun setTransitionSeconds(context: Context, seconds: Int) {
        transitionSeconds = seconds.coerceIn(10, 120)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_INTERVAL, transitionSeconds).apply()
    }
}
