package com.ivantorbey.aurore.wear

import android.app.AlarmManager
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import com.ivantorbey.aurore.shared.AlarmRinger
import com.ivantorbey.aurore.shared.AuroreProtocol
import com.ivantorbey.aurore.shared.VibrationPattern
import com.ivantorbey.aurore.shared.VibrationPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Porte l'alerte sur la montre :
 * - séquence de vibration progressive jouée en local jusqu'à STOP (ou plafond de 15 min) ;
 * - surveillance du battement de cœur : sans nouvelles du téléphone pendant 30 s, sonne 30 s ;
 * - sonnerie de 30 s sur ordre du téléphone (RING).
 * Aucun moyen d'arrêter depuis la montre : seul le téléphone envoie STOP.
 */
class WatchAlertService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var vibration: VibrationPlayer
    private lateinit var ringer: AlarmRinger
    private var cpuLock: PowerManager.WakeLock? = null

    private var alerting = false
    private var ringJob: Job? = null
    private var watchdogJob: Job? = null
    private var capJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        vibration = VibrationPlayer(this)
        ringer = AlarmRinger(this, useSystemAlarmSound = false)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_ALERT -> {
                goForeground()
                startAlert()
            }
            ACTION_RING -> {
                goForeground()
                ring30s()
            }
            else -> stopEverything() // ACTION_STOP, ou redémarrage par le système sans ordre
        }
        return START_NOT_STICKY
    }

    private fun startAlert() {
        if (alerting) return
        alerting = true
        WatchState.lastHeartbeatAt = maxOf(WatchState.lastHeartbeatAt, System.currentTimeMillis())
        acquireCpu()
        updateStatus()
        vibration.start(scope, VibrationPattern.PROGRESSIVE)

        watchdogJob = scope.launch {
            var lossHandled = false
            while (isActive) {
                delay(WATCHDOG_TICK_MS)
                val silentFor = System.currentTimeMillis() - WatchState.lastHeartbeatAt
                if (silentFor > AuroreProtocol.HEARTBEAT_LOSS_MS) {
                    if (!lossHandled) {
                        Log.i(TAG, "Plus de nouvelles du téléphone depuis ${silentFor / 1000} s : sonnerie")
                        lossHandled = true
                        ring30s()
                    }
                } else {
                    lossHandled = false
                }
            }
        }
        capJob = scope.launch {
            delay(AuroreProtocol.WATCH_SAFETY_CAP_MS)
            Log.w(TAG, "Plafond de sécurité atteint : arrêt local")
            stopEverything()
        }
    }

    private fun ring30s() {
        acquireCpu()
        ringer.start()
        updateStatus()
        ringJob?.cancel()
        ringJob = scope.launch {
            delay(AuroreProtocol.RING_DURATION_MS)
            ringer.stop()
            ringJob = null
            if (alerting) updateStatus() else stopEverything()
        }
    }

    private fun stopEverything() {
        alerting = false
        listOf(ringJob, watchdogJob, capJob).forEach { it?.cancel() }
        ringJob = null; watchdogJob = null; capJob = null
        vibration.stop()
        ringer.stop()
        WatchState.set(WatchStatus.IDLE)
        if (cpuLock?.isHeld == true) cpuLock?.release()
        cpuLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateStatus() {
        WatchState.set(
            when {
                ringer.isRinging -> WatchStatus.RINGING
                alerting -> WatchStatus.ALERT
                else -> WatchStatus.IDLE
            },
        )
    }

    private fun acquireCpu() {
        if (cpuLock?.isHeld == true) return
        cpuLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Aurore:watchAlert")
            .apply {
                setReferenceCounted(false)
                acquire(AuroreProtocol.WATCH_SAFETY_CAP_MS + 60_000L)
            }
    }

    private fun goForeground() {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Aurore")
            .setContentText("Relève le défi sur ton téléphone")
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
        startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.channel_alert), NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null)
            enableVibration(false) // les vibrations sont jouées par VibrationPlayer
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        vibration.stop()
        ringer.stop()
        if (cpuLock?.isHeld == true) cpuLock?.release()
        scope.cancel()
        WatchState.set(WatchStatus.IDLE)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AuroreWear"
        const val ACTION_ALERT = "com.ivantorbey.aurore.wear.ALERT"
        const val ACTION_RING = "com.ivantorbey.aurore.wear.RING"
        const val ACTION_STOP = "com.ivantorbey.aurore.wear.STOP"
        private const val CHANNEL_ID = "alert"
        private const val NOTIF_ID = 1
        private const val WATCHDOG_TICK_MS = 5_000L

        @Suppress("UNUSED_PARAMETER")
        fun alert(context: Context, alertId: String) = startForegroundSafely(context, ACTION_ALERT)

        fun ring(context: Context) = startForegroundSafely(context, ACTION_RING)

        /** STOP ne démarre jamais le service : s'il ne tourne pas, il n'y a rien à arrêter. */
        fun stop(context: Context) {
            if (WatchState.status.value == WatchStatus.IDLE) return
            runCatching {
                context.startService(Intent(context, WatchAlertService::class.java).setAction(ACTION_STOP))
            }.onFailure { Log.w(TAG, "Arrêt impossible", it) }
        }

        /**
         * Android peut refuser le démarrage d'un service de premier plan depuis l'arrière-plan.
         * Dans ce cas on passe par une alarme exacte immédiate : son déclenchement l'autorise.
         */
        internal fun startForegroundSafely(context: Context, action: String) {
            val intent = Intent(context, WatchAlertService::class.java).setAction(action)
            try {
                context.startForegroundService(intent)
            } catch (e: ForegroundServiceStartNotAllowedException) {
                Log.i(TAG, "Démarrage direct refusé, passage par une alarme exacte")
                val pi = PendingIntent.getBroadcast(
                    context, action.hashCode(),
                    Intent(context, TrampolineReceiver::class.java).setAction(action),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                context.getSystemService(AlarmManager::class.java)
                    .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 50, pi)
            }
        }
    }
}
