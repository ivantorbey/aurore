package com.ivantorbey.aurore.shared

/**
 * Une phase de vibration : [onMs] de vibration à l'[amplitude] donnée (1-255), puis [pauseMs] de pause.
 */
data class VibrationStep(
    val onMs: Long,
    val pauseMs: Long,
    val amplitude: Int,
)

/**
 * Séquence progressive : [intro] est jouée une fois, puis [loop] se répète jusqu'à l'arrêt.
 * Utilisée par la montre (alerte normale) et par le téléphone (mode de secours).
 */
data class VibrationPattern(
    val intro: List<VibrationStep>,
    val loop: VibrationStep,
) {
    fun stepAt(index: Int): VibrationStep = intro.getOrNull(index) ?: loop

    /** Durée totale de l'intro (montée en puissance). */
    val introDurationMs: Long get() = intro.sumOf { it.onMs + it.pauseMs }

    /** Version accélérée pour les tests manuels. */
    fun scaled(factor: Double): VibrationPattern {
        fun VibrationStep.s() = copy(
            onMs = (onMs * factor).toLong().coerceAtLeast(1),
            pauseMs = (pauseMs * factor).toLong().coerceAtLeast(1),
        )
        return VibrationPattern(intro.map { it.s() }, loop.s())
    }

    companion object {
        /**
         * Départ doux (10 s de vibration / 20 s de pause), puis sur ~2 minutes : vibrations plus
         * longues, pauses plus courtes, amplitude qui monte. Ensuite, dernier palier en boucle.
         */
        val PROGRESSIVE = VibrationPattern(
            intro = listOf(
                VibrationStep(onMs = 10_000, pauseMs = 20_000, amplitude = 70),
                VibrationStep(onMs = 12_000, pauseMs = 15_000, amplitude = 110),
                VibrationStep(onMs = 14_000, pauseMs = 10_000, amplitude = 160),
                VibrationStep(onMs = 16_000, pauseMs = 7_000, amplitude = 205),
                VibrationStep(onMs = 18_000, pauseMs = 5_000, amplitude = 255),
            ),
            loop = VibrationStep(onMs = 18_000, pauseMs = 4_000, amplitude = 255),
        )

        /**
         * Timings pour `VibrationEffect.createWaveform` quand le vibreur ne gère pas l'amplitude :
         * on simule l'intensité par un rapport cyclique (plus l'amplitude est forte, plus c'est continu).
         */
        fun fallbackTimings(step: VibrationStep): LongArray {
            if (step.amplitude >= 230) return longArrayOf(0, step.onMs)
            val on = 80L + step.amplitude          // 150..310 ms
            val off = (400L - step.amplitude).coerceAtLeast(60) // 330..170 ms
            val out = mutableListOf(0L)
            var elapsed = 0L
            while (elapsed < step.onMs) {
                val o = minOf(on, step.onMs - elapsed)
                out += o
                elapsed += o
                if (elapsed >= step.onMs) break
                val p = minOf(off, step.onMs - elapsed)
                out += p
                elapsed += p
            }
            return out.toLongArray()
        }
    }
}
