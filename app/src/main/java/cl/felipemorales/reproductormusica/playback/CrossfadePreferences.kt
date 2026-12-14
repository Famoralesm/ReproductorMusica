package cl.felipemorales.reproductormusica.playback

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferencia local del crossfade. No requiere red ni transmite información.
 */
object CrossfadePreferences {
    const val FILE_NAME = "vibralibre_playback"
    const val KEY_CROSSFADE_SECONDS = "crossfade_seconds"
    val OPTIONS_SECONDS = listOf(0, 2, 3, 4, 5, 6, 8, 10)

    fun read(context: Context): Int =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_CROSSFADE_SECONDS, 0)
            .coerceIn(OPTIONS_SECONDS.first(), OPTIONS_SECONDS.last())

    fun observe(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener): SharedPreferences =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE).also {
            it.registerOnSharedPreferenceChangeListener(listener)
        }
}
