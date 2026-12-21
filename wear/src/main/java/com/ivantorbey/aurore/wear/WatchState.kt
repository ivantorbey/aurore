package com.ivantorbey.aurore.wear

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class WatchStatus { IDLE, ALERT, RINGING }

/** État partagé entre le listener, le service et l'écran. */
object WatchState {
    private val _status = MutableStateFlow(WatchStatus.IDLE)
    val status: StateFlow<WatchStatus> = _status.asStateFlow()

    @Volatile
    var lastHeartbeatAt: Long = 0L

    fun set(status: WatchStatus) {
        _status.value = status
    }

    // L'identifiant de la dernière alerte arrêtée est persisté : un battement de cœur en retard
    // pour cette alerte ne doit pas la relancer.
    private const val PREFS = "aurore_watch"
    private const val KEY_STOPPED = "stopped_alert_id"

    fun markStopped(context: Context, alertId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_STOPPED, alertId).apply()
    }

    fun isStopped(context: Context, alertId: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_STOPPED, null) == alertId
}
