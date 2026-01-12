package com.example.subliminalhealing.ui

import kotlin.math.max

/**
 * Configuration for a crossfade session.
 */
data class SessionConfig(
    val initialAffVolume: Float = 0.5f,
    val initialBgVolume: Float = 0.5f,
    val endAffVolume: Float = 0.0f,
    val endBgVolume: Float = 1.0f,
    val startAfterRepetitions: Int = 3,
    /** crossfade duration in milliseconds */
    val crossfadeDurationMillis: Long = 2 * 60 * 1000,
    /** session duration in milliseconds */
    val sessionDurationMillis: Long = 8 * 60 * 60 * 1000
) {
    init {
        require(initialAffVolume in 0f..1f) { "initialAffVolume must be 0..1" }
        require(initialBgVolume in 0f..1f) { "initialBgVolume must be 0..1" }
        require(endAffVolume in 0f..1f) { "endAffVolume must be 0..1" }
        require(endBgVolume in 0f..1f) { "endBgVolume must be 0..1" }
        require(startAfterRepetitions >= 0) { "startAfterRepetitions must be >= 0" }
        require(crossfadeDurationMillis >= 0) { "crossfadeDurationMillis must be >= 0" }
        require(sessionDurationMillis > 0) { "sessionDurationMillis must be > 0" }
    }

    fun clamped(): SessionConfig {
        // Ensure crossfade doesn't exceed session
        val cf = max(0L, crossfadeDurationMillis.coerceAtMost(sessionDurationMillis))
        return copy(crossfadeDurationMillis = cf)
    }
}

