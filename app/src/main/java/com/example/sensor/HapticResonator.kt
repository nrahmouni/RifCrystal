package com.example.sensor

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Tactile haptic engine translating mineral Mohs hardness and crystal fracture
 * into crisp, differentiated vibration impulses.
 */
class HapticResonator(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.applicationContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun pulseStrike(mohsHardness: Float, intensity: Float = 0.85f) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        // Harder minerals give shorter, sharper clicks; softer minerals feel slightly broader
        val durationMs = (28L - ((mohsHardness - 3.8f) * 2.2f).toLong()).coerceIn(10L, 30L)
        val amplitude = ((110 + intensity * 125).toInt()).coerceIn(40, 240)
        triggerOneShot(v, durationMs, amplitude)
    }

    fun pulseFracture() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0L, 18L, 28L, 34L)
                val amplitudes = intArrayOf(0, 230, 0, 170)
                v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(45L)
            }
        } catch (_: Throwable) {
            // Safe fallback on emulators without vibration hardware
        }
    }

    fun pulseForgeComplete() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0L, 24L, 40L, 48L)
                val amplitudes = intArrayOf(0, 140, 0, 245)
                v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(60L)
            }
        } catch (_: Throwable) {
            // Safe fallback
        }
    }

    private fun triggerOneShot(v: Vibrator, durationMs: Long, amplitude: Int) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Throwable) {
            // Ignore when device lacks vibrator
        }
    }
}
