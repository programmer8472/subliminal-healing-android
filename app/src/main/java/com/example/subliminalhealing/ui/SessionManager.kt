package com.example.subliminalhealing.ui

import android.content.Context
import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.max

/**
 * SessionManager manages a crossfade session between affirmation and background audio.
 * Uses MediaPlayer like the existing code to keep the dependency surface small.
 */
class SessionManager(private val context: Context) {
    private val mutex = Mutex()
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var affirmPlayer: MediaPlayer? = null
    private var bgPlayer: MediaPlayer? = null

    private var sessionJob: Job? = null

    // Observable state exposed to UI via simple public vars (Compose will read them via recomposition when accessed from remember/state holders)
    @Volatile
    var currentAffVolume: Float = 0f
        private set
    @Volatile
    var currentBgVolume: Float = 0f
        private set

    @Volatile
    var elapsedMillis: Long = 0L
        private set

    @Volatile
    var repetitionCount: Int = 0
        private set

    @Volatile
    var isRunning: Boolean = false
        private set

    fun startSession(
        config: SessionConfig,
        affirmResId: Int?,
        bgResId: Int?
    ) {
        if (isRunning) return
        val cfg = config.clamped()
        scope.launch {
            mutex.withLock {
                // init players
                affirmPlayer?.run { stop(); release() }
                bgPlayer?.run { stop(); release() }

                currentAffVolume = cfg.initialAffVolume.coerceIn(0f, 1f)
                currentBgVolume = cfg.initialBgVolume.coerceIn(0f, 1f)

                repetitionCount = 0

                affirmResId?.let { id ->
                    val mp = MediaPlayer.create(context, id)
                    mp?.isLooping = false
                    mp?.setVolume(currentAffVolume, currentAffVolume)
                    affirmPlayer = mp
                    mp?.start()
                    mp?.setOnCompletionListener {
                        repetitionCount += 1
                        it.seekTo(0)
                        it.start()
                    }
                }

                bgResId?.let { id ->
                    val mp = MediaPlayer.create(context, id)
                    mp?.isLooping = true
                    mp?.setVolume(currentBgVolume, currentBgVolume)
                    bgPlayer = mp
                    mp?.start()
                }

                isRunning = true
                elapsedMillis = 0L
            }

            // Start session timing/crossfade manager
            sessionJob = scope.launch {
                val startAfterReps = cfg.startAfterRepetitions
                val total = cfg.sessionDurationMillis
                val crossfadeLen = cfg.crossfadeDurationMillis

                var crossfadeStarted = false
                var crossfadeStartTime = 0L

                val tickMs = 200L // update interval
                while (isActive && elapsedMillis < total) {
                    delay(tickMs)
                    elapsedMillis += tickMs

                    // Check if we should start crossfade by repetition
                    if (!crossfadeStarted && repetitionCount >= startAfterReps) {
                        crossfadeStarted = true
                        crossfadeStartTime = elapsedMillis
                    }

                    // If crossfade started (either by reps or by elapsed time), update volumes
                    if (crossfadeStarted) {
                        val sinceStart = elapsedMillis - crossfadeStartTime
                        val t = (sinceStart.toFloat() / max(1f, crossfadeLen.toFloat())).coerceIn(0f, 1f)
                        val aff = lerp(cfg.initialAffVolume, cfg.endAffVolume, t)
                        val bg = lerp(cfg.initialBgVolume, cfg.endBgVolume, t)
                        setVolumes(aff, bg)
                    }
                }

                // session end: ensure final volumes set
                setVolumes(cfg.endAffVolume.coerceIn(0f, 1f), cfg.endBgVolume.coerceIn(0f, 1f))

                // stop players
                mutex.withLock {
                    affirmPlayer?.run { stop(); release() }
                    bgPlayer?.run { stop(); release() }
                    affirmPlayer = null
                    bgPlayer = null
                    isRunning = false
                }
            }
        }
    }

    fun stopSession() {
        scope.launch {
            mutex.withLock {
                sessionJob?.cancel()
                sessionJob = null
                affirmPlayer?.run { stop(); release() }
                bgPlayer?.run { stop(); release() }
                affirmPlayer = null
                bgPlayer = null
                isRunning = false
                elapsedMillis = 0L
                repetitionCount = 0
            }
        }
    }

    private fun setVolumes(aff: Float, bg: Float) {
        currentAffVolume = aff.coerceIn(0f, 1f)
        currentBgVolume = bg.coerceIn(0f, 1f)
        affirmPlayer?.setVolume(currentAffVolume, currentAffVolume)
        bgPlayer?.setVolume(currentBgVolume, currentBgVolume)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float {
        return a + (b - a) * t
    }

    fun close() {
        stopSession()
        scope.cancel()
    }
}
