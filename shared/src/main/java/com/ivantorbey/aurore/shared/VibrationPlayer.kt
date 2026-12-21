package com.ivantorbey.aurore.shared

import android.content.Context
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Joue un [VibrationPattern] jusqu'à [stop]. Usage ALARM : passe le mode Ne pas déranger
 * (téléphone) et le mode Coucher (montre). L'appelant doit tenir un wake lock partiel.
 */
class VibrationPlayer(context: Context) {

    private val vibrator: Vibrator =
        context.getSystemService(VibratorManager::class.java).defaultVibrator

    private val hasAmplitudeControl = vibrator.hasAmplitudeControl()
    private val attributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)
    private var job: Job? = null

    val isRunning: Boolean get() = job?.isActive == true

    fun start(scope: CoroutineScope, pattern: VibrationPattern) {
        if (isRunning) return
        job = scope.launch {
            var index = 0
            try {
                while (isActive) {
                    val step = pattern.stepAt(index++)
                    play(step)
                    delay(step.onMs)
                    vibrator.cancel()
                    delay(step.pauseMs)
                }
            } finally {
                vibrator.cancel()
            }
        }
    }

    /** Vibration unique, par exemple pour le test de la montre. */
    fun once(durationMs: Long, amplitude: Int = 200) {
        play(VibrationStep(durationMs, 0, amplitude))
    }

    fun stop() {
        job?.cancel()
        job = null
        vibrator.cancel()
    }

    private fun play(step: VibrationStep) {
        val effect = if (hasAmplitudeControl) {
            VibrationEffect.createOneShot(step.onMs, step.amplitude.coerceIn(1, 255))
        } else {
            VibrationEffect.createWaveform(VibrationPattern.fallbackTimings(step), -1)
        }
        vibrator.vibrate(effect, attributes)
    }
}
