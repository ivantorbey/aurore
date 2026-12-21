package com.ivantorbey.aurore.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ivantorbey.aurore.alert.AlertService
import com.ivantorbey.aurore.data.AlertKind
import com.ivantorbey.aurore.data.Prefs
import com.ivantorbey.aurore.ui.MainActivity
import java.time.ZonedDateTime

/**
 * Encapsule AlarmManager. Tout passe par setAlarmClock() : l'API la plus fiable pour un réveil
 * (exacte, sort du mode Doze, icône réveil dans la barre d'état).
 */
object AlarmScheduler {

    const val ACTION_ALARM = "com.ivantorbey.aurore.ALARM"
    const val ACTION_TIMER = "com.ivantorbey.aurore.TIMER"
    const val ACTION_TEST = "com.ivantorbey.aurore.TEST"

    private const val REQ_ALARM = 100
    private const val REQ_TIMER = 101
    private const val REQ_TEST = 102
    private const val REQ_SHOW = 200
    private const val TAG = "AlarmScheduler"

    /** Programme le prochain réveil du planning (ou annule s'il n'y en a aucun). */
    fun scheduleNextAlarm(context: Context): ZonedDateTime? {
        val next = nextOccurrence(Prefs(context).schedule(), ZonedDateTime.now())
        if (next == null) {
            cancel(context, ACTION_ALARM, REQ_ALARM)
        } else {
            setAlarm(context, next.toInstant().toEpochMilli(), pending(context, ACTION_ALARM, REQ_ALARM))
        }
        return next
    }

    fun startTimer(context: Context, minutes: Int = Prefs(context).timerMinutes) {
        val end = System.currentTimeMillis() + minutes * 60_000L
        Prefs(context).timerEndAt = end
        setAlarm(context, end, pending(context, ACTION_TIMER, REQ_TIMER))
    }

    fun cancelTimer(context: Context) {
        Prefs(context).timerEndAt = 0L
        cancel(context, ACTION_TIMER, REQ_TIMER)
    }

    /** Réveil de test, sans toucher au planning. */
    fun scheduleTest(context: Context, delayMs: Long) {
        setAlarm(context, System.currentTimeMillis() + delayMs, pending(context, ACTION_TEST, REQ_TEST))
    }

    /** Après redémarrage, mise à jour ou changement d'heure. */
    fun rescheduleAll(context: Context) {
        scheduleNextAlarm(context)
        val prefs = Prefs(context)
        val end = prefs.timerEndAt
        when {
            end == 0L -> Unit
            end > System.currentTimeMillis() -> setAlarm(context, end, pending(context, ACTION_TIMER, REQ_TIMER))
            else -> {
                // Minuteur échu pendant que le téléphone était éteint : il se déclenche maintenant.
                prefs.timerEndAt = 0L
                AlertService.start(context, AlertKind.TIMER)
            }
        }
    }

    private fun setAlarm(context: Context, at: Long, operation: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        val show = PendingIntent.getActivity(
            context, REQ_SHOW, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), operation)
        } catch (e: SecurityException) {
            Log.w(TAG, "Alarme exacte refusée, repli inexact", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
        }
    }

    private fun cancel(context: Context, action: String, requestCode: Int) {
        context.getSystemService(AlarmManager::class.java).cancel(pending(context, action, requestCode))
    }

    private fun pending(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode,
            Intent(context, AlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
