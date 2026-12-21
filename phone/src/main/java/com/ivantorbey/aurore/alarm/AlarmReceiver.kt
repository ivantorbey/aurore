package com.ivantorbey.aurore.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ivantorbey.aurore.alert.AlertService
import com.ivantorbey.aurore.data.AlertKind
import com.ivantorbey.aurore.data.Prefs

/** Déclenchement d'un réveil, du minuteur ou d'un test. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AlarmScheduler.ACTION_ALARM -> {
                AlertService.start(context, AlertKind.ALARM)
                AlarmScheduler.scheduleNextAlarm(context) // occurrence suivante
            }
            AlarmScheduler.ACTION_TIMER -> {
                Prefs(context).timerEndAt = 0L
                AlertService.start(context, AlertKind.TIMER)
            }
            AlarmScheduler.ACTION_TEST -> AlertService.start(context, AlertKind.ALARM)
        }
    }
}
