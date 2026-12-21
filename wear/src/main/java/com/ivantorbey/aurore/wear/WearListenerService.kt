package com.ivantorbey.aurore.wear

import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.ivantorbey.aurore.shared.AurorePayload
import com.ivantorbey.aurore.shared.AuroreProtocol
import com.ivantorbey.aurore.shared.VibrationPlayer

/**
 * Point d'entrée des ordres du téléphone. Répond toujours d'abord par un accusé de réception,
 * puis délègue à [WatchAlertService]. Aucune logique métier ici.
 */
class WearListenerService : WearableListenerService() {

    override fun onMessageReceived(event: MessageEvent) {
        val payload = AurorePayload.decode(event.data)
        if (payload == null) {
            Log.w(TAG, "Message ignoré : ${event.path}")
            return
        }
        Wearable.getMessageClient(this).sendMessage(event.sourceNodeId, AuroreProtocol.PATH_ACK, event.data)

        when (event.path) {
            AuroreProtocol.PATH_START, AuroreProtocol.PATH_HEARTBEAT -> {
                if (WatchState.isStopped(this, payload.alertId)) return
                WatchState.lastHeartbeatAt = System.currentTimeMillis()
                WatchAlertService.alert(this, payload.alertId)
            }
            AuroreProtocol.PATH_STOP -> {
                WatchState.markStopped(this, payload.alertId)
                WatchAlertService.stop(this)
            }
            AuroreProtocol.PATH_RING -> WatchAlertService.ring(this)
            AuroreProtocol.PATH_TEST -> VibrationPlayer(this).once(TEST_VIBRATION_MS)
        }
    }

    private companion object {
        const val TAG = "AuroreWear"
        const val TEST_VIBRATION_MS = 1_500L
    }
}
