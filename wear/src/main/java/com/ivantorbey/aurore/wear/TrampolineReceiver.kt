package com.ivantorbey.aurore.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reçoit l'alarme exacte « tremplin » et démarre le service, ce qui est alors autorisé. */
class TrampolineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        context.startForegroundService(Intent(context, WatchAlertService::class.java).setAction(action))
    }
}
