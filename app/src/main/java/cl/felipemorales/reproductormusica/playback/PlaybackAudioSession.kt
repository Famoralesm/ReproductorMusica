package cl.felipemorales.reproductormusica.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Solo publica el identificador de AudioTrack; nunca contiene ni almacena audio. */
object PlaybackAudioSession {
    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    internal fun publish(sessionId: Int) {
        _audioSessionId.value = sessionId.takeIf { it > 0 } ?: 0
    }
}
