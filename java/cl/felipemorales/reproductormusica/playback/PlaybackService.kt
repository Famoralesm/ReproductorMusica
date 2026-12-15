package cl.felipemorales.reproductormusica.playback

import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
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
                crossfadeReady = true
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            cancelCrossfade()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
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
            if ((crossfadePrepared || crossfadeInProgress) &&
                activePlayer.currentMediaItemIndex != outgoingMediaIndex
            ) cancelCrossfade()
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
        mediaSession = MediaSession.Builder(this, activePlayer).build()

        crossfadeDurationMs = CrossfadePreferences.read(this) * 1_000L
        playbackPreferences = CrossfadePreferences.observe(this, preferencesListener)
        PlaybackAudioSession.publish(activeAudioSessionId)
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
        crossfadeInProgress = true
        crossfadeStartPositionMs = activePlayer.currentPosition
        crossfadeRunDurationMs = remainingMs.coerceAtLeast(1L)
        standbyPlayer.play()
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
        mediaSession?.setPlayer(activePlayer)
        standbyPlayer.volume = 1f
        standbyPlayer.setAudioAttributes(AudioAttributes.DEFAULT, false)
        standbyPlayer.stop()
        standbyPlayer.clearMediaItems()

        crossfadeInProgress = false
        crossfadePrepared = false
        crossfadeReady = false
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
        standbyPlayer.pause()
        standbyPlayer.stop()
        standbyPlayer.clearMediaItems()
        standbyPlayer.volume = 1f
        activePlayer.volume = 1f
        crossfadeInProgress = false
        crossfadePrepared = false
        crossfadeReady = false
        preparedMediaIndex = C.INDEX_UNSET
        preparedQueue = emptyList()
        outgoingMediaIndex = C.INDEX_UNSET
        crossfadeStartPositionMs = 0L
        crossfadeRunDurationMs = 0L
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        tickerScheduled = false
        playbackPreferences.unregisterOnSharedPreferenceChangeListener(preferencesListener)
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
    }
}
