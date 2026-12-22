package cl.felipemorales.reproductormusica.playback

import cl.felipemorales.reproductormusica.R
import android.media.AudioManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * Mantiene el motor de audio vivo aunque la Activity deje de estar visible.
 * La interfaz y los controles externos siempre ven una única MediaSession.
 *
 * Para el crossfade se preparan dos ExoPlayer con la misma cola. Durante la
 * transición ambos reproducen en paralelo y, al terminar, la sesión cambia al
 * reproductor entrante sin desconectar los MediaController.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private lateinit var activePlayer: ExoPlayer
    private lateinit var standbyPlayer: ExoPlayer

    private val mainHandler = Handler(Looper.getMainLooper())
    private var crossfadeDurationMs = 0L
    private var crossfadeStartPositionMs = 0L
    private var crossfadeRunDurationMs = 0L
    private var activeAudioSessionId = 0
    private var standbyAudioSessionId = 0
    private var crossfadeInProgress = false
    private var crossfadePrepared = false
    private var crossfadeReady = false
    private var preparedMediaIndex = C.INDEX_UNSET
    private var preparedQueue: List<androidx.media3.common.MediaItem> = emptyList()
    private var tickerScheduled = false
    private var outgoingMediaIndex = C.INDEX_UNSET
    private lateinit var playbackPreferences: android.content.SharedPreferences
    private lateinit var themePreferences: android.content.SharedPreferences
    private lateinit var statePreferences: android.content.SharedPreferences
    private val artworkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var notificationArtworkBaseMetadata: androidx.media3.common.MediaMetadata? = null
    private var notificationArtworkKey: String? = null
    private var manualCrossfadePending = false

    private val playbackStateTicker = object : Runnable {
        override fun run() {
            savePlaybackState()
            if (::activePlayer.isInitialized && activePlayer.isPlaying) {
                mainHandler.postDelayed(this, PLAYBACK_STATE_SAVE_INTERVAL_MS)
            }
        }
    }

    private val notificationArtworkTicker = object : Runnable {
        override fun run() {
            refreshNotificationArtwork()
            val interval = themePreferences.getInt("background_transition_seconds", 20).coerceIn(10, 120)
            val now = System.currentTimeMillis()
            val nextBoundary = ((now / (interval * 1_000L)) + 1L) * interval * 1_000L
            mainHandler.postDelayed(this, (nextBoundary - now).coerceAtLeast(250L))
        }
    }

    private val themePreferencesListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "selected_theme" || key == "background_transition_seconds") {
                notificationArtworkKey = null
                refreshNotificationArtwork()
            }
        }

    private val preferencesListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == CrossfadePreferences.KEY_CROSSFADE_SECONDS) {
                crossfadeDurationMs = CrossfadePreferences.read(this) * 1_000L
                if (crossfadeDurationMs == 0L) cancelCrossfade()
            }
        }

    private val crossfadeTicker = object : Runnable {
        override fun run() {
            tickerScheduled = false
            if (!activePlayer.isPlaying) {
                if (crossfadeInProgress) standbyPlayer.pause()
                return
            } else if (!crossfadeInProgress) {
                monitorCrossfade()
            } else {
                if (!standbyPlayer.isPlaying) standbyPlayer.play()
                val elapsed = (activePlayer.currentPosition - crossfadeStartPositionMs).coerceAtLeast(0L)
                val fraction = (elapsed.toFloat() / crossfadeRunDurationMs.coerceAtLeast(1L))
                    .coerceIn(0f, 1f)
                activePlayer.volume = 1f - fraction
                standbyPlayer.volume = fraction
                val remaining = activePlayer.duration - activePlayer.currentPosition
                if (fraction >= 1f || remaining <= TICK_INTERVAL_MS * 2L) finishCrossfade()
            }
            tickerScheduled = true
            mainHandler.postDelayed(this, TICK_INTERVAL_MS)
        }
    }

    private val standbyListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (crossfadePrepared && playbackState == Player.STATE_READY) {
                Log.d(TAG, "Standby READY; manualPending=$manualCrossfadePending")
                crossfadeReady = true
                if (manualCrossfadePending) {
                    manualCrossfadePending = false
                    beginCrossfade(crossfadeDurationMs)
                }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            cancelCrossfade()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                mainHandler.removeCallbacks(playbackStateTicker)
                mainHandler.post(playbackStateTicker)
            } else {
                mainHandler.removeCallbacks(playbackStateTicker)
                savePlaybackState()
            }
            if (crossfadeInProgress) {
                if (isPlaying) standbyPlayer.play() else standbyPlayer.pause()
            }
            if (isPlaying) {
                scheduleCrossfadeTicker()
            } else {
                mainHandler.removeCallbacks(crossfadeTicker)
                tickerScheduled = false
            }
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            savePlaybackState()
            notificationArtworkBaseMetadata = mediaItem?.mediaMetadata
            notificationArtworkKey = null
            refreshNotificationArtwork()
            if ((crossfadePrepared || crossfadeInProgress) &&
                activePlayer.currentMediaItemIndex != outgoingMediaIndex
            ) cancelCrossfade()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            savePlaybackState()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            savePlaybackState()
        }

        override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
            if (crossfadePrepared) standbyPlayer.playbackParameters = playbackParameters
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            if (crossfadePrepared) cancelCrossfade()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            if (crossfadePrepared) {
                if (repeatMode == Player.REPEAT_MODE_ONE) cancelCrossfade()
                else standbyPlayer.repeatMode = repeatMode
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if ((crossfadePrepared || crossfadeInProgress) &&
                (reason == Player.DISCONTINUITY_REASON_SEEK ||
                    reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT)
            ) {
                cancelCrossfade()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        activeAudioSessionId = audioManager.generateAudioSessionId()
        standbyAudioSessionId = audioManager.generateAudioSessionId()

        activePlayer = createPlayer(activeAudioSessionId, handleAudioFocus = true)
        standbyPlayer = createPlayer(standbyAudioSessionId, handleAudioFocus = false)
        activePlayer.addListener(playerListener)
        standbyPlayer.addListener(standbyListener)
        statePreferences = getSharedPreferences(PLAYBACK_STATE_FILE, MODE_PRIVATE)
        restorePlaybackState()
        val notificationProvider = VibraMediaNotificationProvider(this).apply {
            setSmallIcon(R.drawable.vibralibre_notification)
        }
        setMediaNotificationProvider(notificationProvider)
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, cl.felipemorales.reproductormusica.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(PlaybackSessionCommands.EXTRA_OPEN_PLAYER, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        mediaSession = MediaSession.Builder(this, createSessionPlayer())
            .setSessionActivity(sessionActivity)
            .build()
        themePreferences = getSharedPreferences("vibra_theme_preferences", MODE_PRIVATE)
        themePreferences.registerOnSharedPreferenceChangeListener(themePreferencesListener)
        mainHandler.post(notificationArtworkTicker)

        crossfadeDurationMs = CrossfadePreferences.read(this) * 1_000L
        playbackPreferences = CrossfadePreferences.observe(this, preferencesListener)
        PlaybackAudioSession.publish(activeAudioSessionId)
    }

    /**
     * Media3 controla el diseño de la notificación del sistema. Decoramos
     * tanto las carátulas reales como el fondo alternativo con la identidad
     * VibraLibre, sin alterar el audio ni la cola de reproducción.
     */
    private fun refreshNotificationArtwork() {
        if (!::themePreferences.isInitialized || !::activePlayer.isInitialized) return
        val item = activePlayer.currentMediaItem ?: return
        val baseMetadata = notificationArtworkBaseMetadata ?: item.mediaMetadata.also {
            notificationArtworkBaseMetadata = it
        }
        val themeName = themePreferences.getString("selected_theme", "GALAXY") ?: "GALAXY"
        val theme = runCatching {
            cl.felipemorales.reproductormusica.ui.theme.VibraTheme.valueOf(themeName)
        }.getOrDefault(cl.felipemorales.reproductormusica.ui.theme.VibraTheme.GALAXY)
        val interval = themePreferences.getInt("background_transition_seconds", 20).coerceIn(10, 120)
        val imageIndex = ((System.currentTimeMillis() / (interval * 1_000L)) % theme.images.size).toInt()
        val key = "${item.mediaId}:${theme.name}:$imageIndex"
        if (notificationArtworkKey == key) return
        notificationArtworkKey = key

        artworkScope.launch {
            val artworkData = runCatching {
                val originalArtwork = baseMetadata.artworkData ?: baseMetadata.artworkUri?.let { uri ->
                    runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                VibraNotificationArtwork.create(this@PlaybackService, theme, imageIndex, originalArtwork)
            }.getOrNull()
            mainHandler.post {
                if (artworkData == null) {
                    if (notificationArtworkKey == key) notificationArtworkKey = null
                    return@post
                }
                val currentItem = activePlayer.currentMediaItem
                if (currentItem?.mediaId != item.mediaId || notificationArtworkKey != key) return@post
                val decoratedMetadata = baseMetadata.buildUpon()
                    .setArtworkData(artworkData, androidx.media3.common.MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    .build()
                val decoratedItem = currentItem.buildUpon().setMediaMetadata(decoratedMetadata).build()
                val currentIndex = activePlayer.currentMediaItemIndex
                if (currentIndex != C.INDEX_UNSET) {
                    activePlayer.replaceMediaItem(currentIndex, decoratedItem)
                    // El crossfade compara la instantánea de la cola; actualizarla
                    // evita interpretar el artwork visual como un cambio de cola.
                    if (crossfadePrepared) preparedQueue = currentQueueSnapshot()
                }
            }
        }
    }

    /**
     * Conserva la cola local y el punto de reproducción para recuperar la sesión
     * cuando Android recrea el servicio o el usuario vuelve a abrir VibraLibre.
     */
    private fun savePlaybackState() {
        if (!::statePreferences.isInitialized || !::activePlayer.isInitialized) return
        if (activePlayer.mediaItemCount == 0) {
            statePreferences.edit().remove(KEY_PLAYBACK_QUEUE).remove(KEY_PLAYBACK_INDEX)
                .remove(KEY_PLAYBACK_POSITION).remove(KEY_PLAYBACK_WAS_PLAYING).commit()
            return
        }
        val queue = JSONArray()
        for (index in 0 until activePlayer.mediaItemCount) {
            val item = activePlayer.getMediaItemAt(index)
            val metadata = item.mediaMetadata
            queue.put(JSONObject().apply {
                put("id", item.mediaId)
                put("uri", item.localConfiguration?.uri?.toString().orEmpty())
                put("title", metadata.title?.toString().orEmpty())
                put("artist", metadata.artist?.toString().orEmpty())
                put("album", metadata.albumTitle?.toString().orEmpty())
                put("artwork", metadata.artworkUri?.toString().orEmpty())
            })
        }
        statePreferences.edit()
            .putString(KEY_PLAYBACK_QUEUE, queue.toString())
            .putInt(KEY_PLAYBACK_INDEX, activePlayer.currentMediaItemIndex.coerceAtLeast(0))
            .putLong(KEY_PLAYBACK_POSITION, activePlayer.currentPosition.coerceAtLeast(0L))
            .putBoolean(KEY_PLAYBACK_WAS_PLAYING, activePlayer.playWhenReady)
            .commit()
    }

    private fun restorePlaybackState() {
        val savedQueue = statePreferences.getString(KEY_PLAYBACK_QUEUE, null) ?: return
        runCatching {
            val json = JSONArray(savedQueue)
            val items = buildList {
                for (index in 0 until json.length()) {
                    val entry = json.getJSONObject(index)
                    val uri = entry.optString("uri")
                    if (uri.isBlank()) continue
                    val metadata = MediaMetadata.Builder()
                        .setTitle(entry.optString("title").ifBlank { "Sin título" })
                        .setArtist(entry.optString("artist").ifBlank { "Artista desconocido" })
                        .setAlbumTitle(entry.optString("album"))
                        .apply {
                            entry.optString("artwork").takeIf(String::isNotBlank)?.let { setArtworkUri(Uri.parse(it)) }
                        }
                        .build()
                    add(
                        MediaItem.Builder()
                            .setMediaId(entry.optString("id").ifBlank { uri })
                            .setUri(Uri.parse(uri))
                            .setMediaMetadata(metadata)
                            .build()
                    )
                }
            }
            if (items.isEmpty()) return
            val index = statePreferences.getInt(KEY_PLAYBACK_INDEX, 0).coerceIn(items.indices)
            val position = statePreferences.getLong(KEY_PLAYBACK_POSITION, 0L).coerceAtLeast(0L)
            val wasPlaying = statePreferences.getBoolean(KEY_PLAYBACK_WAS_PLAYING, false)
            activePlayer.setMediaItems(items, index, position)
            activePlayer.prepare()
            activePlayer.playWhenReady = wasPlaying
            notificationArtworkBaseMetadata = activePlayer.currentMediaItem?.mediaMetadata
        }.onFailure {
            statePreferences.edit().remove(KEY_PLAYBACK_QUEUE).remove(KEY_PLAYBACK_INDEX)
                .remove(KEY_PLAYBACK_POSITION).remove(KEY_PLAYBACK_WAS_PLAYING).apply()
        }
    }

    /**
     * Cambia de pista desde los controles de VibraLibre. Con crossfade activo
     * prepara el segundo ExoPlayer y mezcla durante la duración configurada.
     * En pausa o con crossfade desactivado conserva el salto nativo de Media3.
     */
    private fun createSessionPlayer(): Player = object : ForwardingPlayer(activePlayer) {
        override fun seekToNext() = requestManualTrackChange(next = true)

        override fun seekToNextMediaItem() = requestManualTrackChange(next = true)

        override fun seekToPrevious() = requestManualTrackChange(next = false)

        // La notificación y la interfaz deben aplicar el mismo umbral y crossfade.
        override fun seekToPreviousMediaItem() = requestManualTrackChange(next = false)
    }

    private fun requestManualTrackChange(next: Boolean) {
        if (!::activePlayer.isInitialized || activePlayer.mediaItemCount == 0) return

        if (crossfadeInProgress) finishCrossfade()

        val player = activePlayer
        Log.d(TAG, "Manual change next=$next position=${player.currentPosition} fadeMs=$crossfadeDurationMs playing=${player.isPlaying} current=${player.currentMediaItemIndex} previous=${player.previousMediaItemIndex}")
        if (!next && crossfadeDurationMs > 0L && player.currentPosition > PREVIOUS_TRACK_THRESHOLD_MS) {
            // Después de 5 segundos, ambos controles reinician la pista actual.
            player.seekTo(0L)
            return
        }

        val targetIndex = if (next) player.nextMediaItemIndex else player.previousMediaItemIndex
        if (crossfadeDurationMs <= 0L || !player.isPlaying ||
            player.repeatMode == Player.REPEAT_MODE_ONE || targetIndex == C.INDEX_UNSET
        ) {
            when {
                next -> {
                    if (targetIndex != C.INDEX_UNSET) player.seekTo(targetIndex, 0L)
                    else player.seekToNext()
                }
                else -> {
                    // Player.seekToPrevious() reinicia la pista actual cuando
                    // supera el umbral interno de Media3 (normalmente ~3 s).
                    // Con crossfade desactivado queremos cambiar siempre a la
                    // pista anterior, independientemente de la posición.
                    if (crossfadeDurationMs <= 0L && targetIndex != C.INDEX_UNSET) {
                        player.seekTo(targetIndex, 0L)
                    } else {
                        player.seekToPrevious()
                    }
                }
            }
            return
        }

        // La transición manual no depende del ticker automático: preparamos
        // explícitamente la pista destino y arrancamos la mezcla cuando el
        // reproductor de espera informa STATE_READY.
        cancelCrossfade()
        manualCrossfadePending = true
        prepareNextTrack(targetIndex)
        if (crossfadeReady && manualCrossfadePending) {
            manualCrossfadePending = false
            beginCrossfade(crossfadeDurationMs)
        }
    }

    private fun scheduleCrossfadeTicker() {
        if (activePlayer.isPlaying && !tickerScheduled) {
            tickerScheduled = true
            mainHandler.post(crossfadeTicker)
        }
    }

    private fun createPlayer(sessionId: Int, handleAudioFocus: Boolean): ExoPlayer =
        ExoPlayer.Builder(this).build().apply {
            if (sessionId > 0) setAudioSessionId(sessionId)
            setAudioAttributes(AudioAttributes.DEFAULT, handleAudioFocus)
            setHandleAudioBecomingNoisy(true)
            repeatMode = Player.REPEAT_MODE_OFF
        }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    private fun monitorCrossfade() {
        if (crossfadeDurationMs <= 0L || crossfadeInProgress || !activePlayer.isPlaying) return
        if (activePlayer.repeatMode == Player.REPEAT_MODE_ONE) {
            if (crossfadePrepared) cancelCrossfade()
            return
        }

        val duration = activePlayer.duration
        if (duration <= 0L || duration == androidx.media3.common.C.TIME_UNSET) return
        val nextIndex = activePlayer.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET || nextIndex == activePlayer.currentMediaItemIndex) {
            if (crossfadePrepared) cancelCrossfade()
            return
        }

        if (crossfadePrepared && (preparedMediaIndex != nextIndex || preparedQueue != currentQueueSnapshot())) cancelCrossfade()
        val fadeDuration = min(crossfadeDurationMs, duration / 2L)
        if (fadeDuration <= 0L) return
        val remaining = (duration - activePlayer.currentPosition).coerceAtLeast(0L)

        if (!crossfadePrepared && remaining <= fadeDuration + PRELOAD_BEFORE_FADE_MS) {
            prepareNextTrack(nextIndex)
        }
        if (crossfadePrepared && crossfadeReady && remaining <= fadeDuration) {
            beginCrossfade(min(fadeDuration, remaining.coerceAtLeast(1L)))
        }
    }

    private fun currentQueueSnapshot(): List<androidx.media3.common.MediaItem> =
        List(activePlayer.mediaItemCount) { index -> activePlayer.getMediaItemAt(index) }

    private fun prepareNextTrack(nextIndex: Int) {
        val queue = currentQueueSnapshot()
        if (queue.isEmpty() || nextIndex !in queue.indices) return

        crossfadePrepared = true
        crossfadeReady = false
        outgoingMediaIndex = activePlayer.currentMediaItemIndex
        preparedMediaIndex = nextIndex
        preparedQueue = queue.toList()

        standbyPlayer.pause()
        standbyPlayer.clearMediaItems()
        standbyPlayer.setAudioAttributes(AudioAttributes.DEFAULT, false)
        standbyPlayer.repeatMode = activePlayer.repeatMode
        standbyPlayer.shuffleModeEnabled = activePlayer.shuffleModeEnabled
        standbyPlayer.playbackParameters = activePlayer.playbackParameters
        standbyPlayer.setMediaItems(queue, nextIndex, 0L)
        if (activePlayer.shuffleModeEnabled) {
            standbyPlayer.setShuffleOrder(activePlayer.shuffleOrder)
        }
        standbyPlayer.volume = 0f
        standbyPlayer.prepare()
    }

    private fun beginCrossfade(remainingMs: Long) {
        if (!crossfadePrepared || !crossfadeReady || crossfadeInProgress) return
        Log.d(TAG, "Begin crossfade durationMs=$remainingMs from=${activePlayer.currentMediaItemIndex} to=$preparedMediaIndex")
        crossfadeInProgress = true
        crossfadeStartPositionMs = activePlayer.currentPosition
        crossfadeRunDurationMs = remainingMs.coerceAtLeast(1L)
        standbyPlayer.play()
        // Garantiza que la mezcla manual tenga ticker aunque la sesión
        // haya cambiado de estado justo antes de preparar la pista entrante.
        scheduleCrossfadeTicker()
    }

    private fun finishCrossfade() {
        if (!crossfadeInProgress) return
        val outgoing = activePlayer
        val incoming = standbyPlayer

        incoming.volume = 1f
        incoming.setAudioAttributes(AudioAttributes.DEFAULT, true)
        incoming.removeListener(standbyListener)
        outgoing.removeListener(playerListener)
        outgoing.pause()
        activePlayer = incoming
        standbyPlayer = outgoing
        activePlayer.addListener(playerListener)
        standbyPlayer.addListener(standbyListener)
        mediaSession?.setPlayer(createSessionPlayer())
        notificationArtworkBaseMetadata = activePlayer.currentMediaItem?.mediaMetadata
        notificationArtworkKey = null
        refreshNotificationArtwork()
        standbyPlayer.volume = 1f
        standbyPlayer.setAudioAttributes(AudioAttributes.DEFAULT, false)
        standbyPlayer.stop()
        standbyPlayer.clearMediaItems()

        crossfadeInProgress = false
        crossfadePrepared = false
        crossfadeReady = false
        manualCrossfadePending = false
        preparedMediaIndex = C.INDEX_UNSET
        preparedQueue = emptyList()
        outgoingMediaIndex = C.INDEX_UNSET
        crossfadeStartPositionMs = 0L
        crossfadeRunDurationMs = 0L
        val previousSessionId = activeAudioSessionId
        activeAudioSessionId = standbyAudioSessionId
        standbyAudioSessionId = previousSessionId
        PlaybackAudioSession.publish(activeAudioSessionId)
    }

    private fun cancelCrossfade() {
        if (!crossfadeInProgress && !crossfadePrepared) return
        Log.d(TAG, "Cancel crossfade prepared=$crossfadePrepared inProgress=$crossfadeInProgress manualPending=$manualCrossfadePending")
        standbyPlayer.pause()
        standbyPlayer.stop()
        standbyPlayer.clearMediaItems()
        standbyPlayer.volume = 1f
        activePlayer.volume = 1f
        crossfadeInProgress = false
        crossfadePrepared = false
        crossfadeReady = false
        manualCrossfadePending = false
        preparedMediaIndex = C.INDEX_UNSET
        preparedQueue = emptyList()
        outgoingMediaIndex = C.INDEX_UNSET
        crossfadeStartPositionMs = 0L
        crossfadeRunDurationMs = 0L
    }

    override fun onDestroy() {
        savePlaybackState()
        mainHandler.removeCallbacksAndMessages(null)
        tickerScheduled = false
        playbackPreferences.unregisterOnSharedPreferenceChangeListener(preferencesListener)
        if (::themePreferences.isInitialized) {
            themePreferences.unregisterOnSharedPreferenceChangeListener(themePreferencesListener)
        }
        mainHandler.removeCallbacks(notificationArtworkTicker)
        artworkScope.cancel()
        mediaSession?.release()
        mediaSession = null
        activePlayer.removeListener(playerListener)
        standbyPlayer.removeListener(standbyListener)
        activePlayer.release()
        standbyPlayer.release()
        PlaybackAudioSession.publish(0)
        super.onDestroy()
    }

    private companion object {
        const val TICK_INTERVAL_MS = 50L
        const val PRELOAD_BEFORE_FADE_MS = 1_500L
        const val PREVIOUS_TRACK_THRESHOLD_MS = 5_000L
        const val PLAYBACK_STATE_FILE = "vibralibre_playback_state"
        const val KEY_PLAYBACK_QUEUE = "queue"
        const val KEY_PLAYBACK_INDEX = "current_index"
        const val KEY_PLAYBACK_POSITION = "position_ms"
        const val KEY_PLAYBACK_WAS_PLAYING = "was_playing"
        const val PLAYBACK_STATE_SAVE_INTERVAL_MS = 1_500L
        const val TAG = "VibraLibreCrossfade"
    }
}


/**
 * Mantiene el título de la canción y hace visible la identidad de la app
 * en la segunda línea de la notificación multimedia.
 */
@UnstableApi
private class VibraMediaNotificationProvider(
    context: android.content.Context
) : DefaultMediaNotificationProvider(context) {

    override fun getNotificationContentText(metadata: androidx.media3.common.MediaMetadata): CharSequence {
        val artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() }
        return if (artist == null) "VibraLibre" else "VibraLibre · $artist"
    }
}


/** Extra de navegación usado por la actividad al abrir la notificación multimedia. */
object PlaybackSessionCommands {
    const val EXTRA_OPEN_PLAYER = "cl.felipemorales.reproductormusica.OPEN_PLAYER"
}
