package com.example.domain

import kotlin.math.PI
import kotlin.math.cos

/** Six cycles with a four-second rise and a six-second release. */
data class Breath(val elapsedMs: Long) {
    val cycle = (elapsedMs / 10000).toInt()
    private val phase = elapsedMs % 10000
    val inhale = phase < 4000
    val remaining = 60 - elapsedMs / 1000
    val amplitude: Float
        get() {
            val t = if (inhale) phase / 4000.0 else (10000 - phase) / 6000.0
            return (0.5 - 0.5 * cos(PI * t)).toFloat()
        }

    // Just intervals over the specimen's fundamental, returning home on the final release.
    val pitch: Float
        get() = if (inhale) rising[cycle] else falling[cycle]

    companion object {
        const val DURATION = 60000L
        private val rising = floatArrayOf(1f, 1.25f, 1.5f, 2f, 1.5f, 1.25f)
        private val falling = floatArrayOf(0.75f, 1f, 1.25f, 1.5f, 1f, 1f)
    }
}
