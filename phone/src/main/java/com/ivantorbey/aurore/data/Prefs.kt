package com.ivantorbey.aurore.data

import android.content.Context
import com.ivantorbey.aurore.alarm.DayAlarm
import com.ivantorbey.aurore.challenge.ChallengeConfig
import com.ivantorbey.aurore.challenge.Stage
import java.time.DayOfWeek
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AlertKind { ALARM, TIMER }

/** Comportement du téléphone quand la montre ne répond pas. */
enum class FallbackMode {
    /** L'écran s'allume, puis le téléphone vibre progressivement. */
    LIGHT_VIBRATE,

    /** Comme [LIGHT_VIBRATE], puis sonnerie forte au bout d'une minute. */
    LIGHT_VIBRATE_RING,
}

/** Alerte en cours, persistée pour survivre à la mort du processus. */
data class ActiveAlert(val id: String, val kind: AlertKind, val startedAt: Long)

/**
 * Réglages et état, en SharedPreferences : lecture synchrone possible depuis les receivers
 * (démarrage, alarme) sans coroutine. Les écrans observent [changes].
 */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("aurore", Context.MODE_PRIVATE)

    // --- Planning ---

    fun dayAlarm(day: DayOfWeek) = DayAlarm(
        day = day,
        enabled = sp.getBoolean("day_${day.value}_on", false),
        minuteOfDay = sp.getInt("day_${day.value}_min", 7 * 60),
    )

    fun schedule(): List<DayAlarm> = DayOfWeek.entries.map(::dayAlarm)

    fun setDayAlarm(alarm: DayAlarm) {
        sp.edit()
            .putBoolean("day_${alarm.day.value}_on", alarm.enabled)
            .putInt("day_${alarm.day.value}_min", alarm.minuteOfDay)
            .apply()
        bump()
    }

    // --- Minuteur ---

    var timerMinutes: Int
        get() = sp.getInt("timer_minutes", 25)
        set(v) { sp.edit().putInt("timer_minutes", v).apply(); bump() }

    var timerEndAt: Long
        get() = sp.getLong("timer_end", 0L)
        set(v) { sp.edit().putLong("timer_end", v).apply(); bump() }

    // --- Réglages ---

    var fallbackMode: FallbackMode
        get() = runCatching { FallbackMode.valueOf(sp.getString("fallback", null)!!) }
            .getOrDefault(FallbackMode.LIGHT_VIBRATE)
        set(v) { sp.edit().putString("fallback", v.name).apply(); bump() }

    /** Étapes du défi (réveil et minuteur). */
    var challengeConfig: ChallengeConfig
        get() {
            val names = sp.getStringSet("challenge_stages", null) ?: return ChallengeConfig.DEFAULT
            return ChallengeConfig(names.mapNotNull { n -> Stage.entries.firstOrNull { it.name == n } }.toSet())
        }
        set(v) { sp.edit().putStringSet("challenge_stages", v.ordered.map { it.name }.toSet()).apply(); bump() }

    var simulatedSteps: Boolean
        get() = sp.getBoolean("debug_steps", false)
        set(v) { sp.edit().putBoolean("debug_steps", v).apply(); bump() }

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) { sp.edit().putBoolean("onboarded", v).apply(); bump() }

    // --- Alerte en cours ---

    var activeAlert: ActiveAlert?
        get() {
            val id = sp.getString("alert_id", null) ?: return null
            val kind = runCatching { AlertKind.valueOf(sp.getString("alert_kind", null)!!) }.getOrNull() ?: return null
            return ActiveAlert(id, kind, sp.getLong("alert_started", 0L))
        }
        set(v) {
            val e = sp.edit()
            if (v == null) {
                e.remove("alert_id").remove("alert_kind").remove("alert_started")
            } else {
                e.putString("alert_id", v.id).putString("alert_kind", v.kind.name).putLong("alert_started", v.startedAt)
            }
            e.commit() // synchrone : l'état doit être sur disque avant un éventuel kill
        }

    private fun bump() {
        _changes.value++
    }

    companion object {
        private val _changes = MutableStateFlow(0)

        /** Incrémenté à chaque modification de réglage : les écrans s'y abonnent pour se rafraîchir. */
        val changes: StateFlow<Int> = _changes.asStateFlow()
    }
}
