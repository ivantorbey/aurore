package com.ivantorbey.aurore.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ivantorbey.aurore.alert.AlertService
import com.ivantorbey.aurore.data.Prefs

/**
 * AlarmManager oublie tout au redémarrage : on reprogramme. Une alerte non résolue au moment
 * du redémarrage reprend (on ne s'échappe pas du défi en rebootant).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        AlarmScheduler.rescheduleAll(context)
        if (Prefs(context).activeAlert != null) AlertService.resume(context)
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
