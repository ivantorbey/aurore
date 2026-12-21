package com.ivantorbey.aurore.alert

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import com.ivantorbey.aurore.AuroreApp
import com.ivantorbey.aurore.R
import com.ivantorbey.aurore.data.ActiveAlert
import com.ivantorbey.aurore.data.AlertKind
import com.ivantorbey.aurore.data.FallbackMode
import com.ivantorbey.aurore.data.Prefs
import com.ivantorbey.aurore.shared.AlarmRinger
import com.ivantorbey.aurore.shared.AuroreProtocol
import com.ivantorbey.aurore.shared.VibrationPattern
import com.ivantorbey.aurore.shared.VibrationPlayer
import com.ivantorbey.aurore.ui.MainActivity
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Chef d'orchestre d'une alerte (réveil ou fin de minuteur), côté téléphone :
 *
 * 1. ordonne à la montre de vibrer (START, avec accusé de réception) ;
 * 2. envoie un battement de cœur toutes les 10 s ;
 * 3. connexion perdue → le téléphone sonne 30 s (et demande à la montre d'en faire autant),
 *    puis passe en mode de secours si la montre reste injoignable ;
 * 4. montre injoignable dès le départ → mode de secours directement ;
 * 5. seul le défi réussi ([solved]) arrête tout, puis STOP est renvoyé jusqu'à accusé de la montre.
 *
 * Le téléphone ne sonne ni ne vibre tant que la montre fait son travail : seule une notification
 * discrète (imposée par Android pour un service de premier plan) est visible.
 */
class AlertService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val link by lazy { AuroreApp.link(this) }
    private lateinit var prefs: Prefs
    private lateinit var vibration: VibrationPlayer
    private lateinit var ringer: AlarmRinger
    private var cpuLock: PowerManager.WakeLock? = null

    private var current: ActiveAlert? = null
    private var phase = AlertPhase.CONNECTING
    private var alertJob: Job? = null
    private var fallbackRingJob: Job? = null
    private var glowJob: Job? = null
    private var stopJob: Job? = null

    /** La montre a-t-elle accusé réception d'au moins un ordre pour cette alerte ? */
    private var watchReached = false

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        vibration = VibrationPlayer(this)
        ringer = AlarmRinger(this, useSystemAlarmSound = true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val kind = runCatching { AlertKind.valueOf(intent.getStringExtra(EXTRA_KIND)!!) }
                    .getOrDefault(AlertKind.ALARM)
                val alert = current ?: prefs.activeAlert ?: ActiveAlert(UUID.randomUUID().toString(), kind, System.currentTimeMillis())
                goForeground(alert.kind)
                if (current == null) begin(alert)
            }
            ACTION_SOLVED -> solved()
            else -> { // ACTION_RESUME, ou redémarrage du service par le système (START_STICKY)
                val alert = current ?: prefs.activeAlert
                if (alert == null) {
                    if (stopJob == null) stopSelf()
                    return START_NOT_STICKY
                }
                goForeground(alert.kind)
                if (current == null) begin(alert)
            }
        }
        return START_STICKY
    }

    private fun begin(alert: ActiveAlert) {
        current = alert
        prefs.activeAlert = alert
        phase = AlertPhase.CONNECTING
        watchReached = false
        AlertState.set(AlertUi(alert.id, alert.kind, alert.startedAt, phase))
        acquireCpu()
        alertJob = scope.launch { run(alert.id) }
    }

    private suspend fun run(id: String) {
        if (link.send(AuroreProtocol.PATH_START, id)) setPhase(AlertPhase.WATCH) else enterFallback()
        while (true) {
            delay(AuroreProtocol.HEARTBEAT_INTERVAL_MS)
            when (phase) {
                AlertPhase.WATCH -> if (!link.send(AuroreProtocol.PATH_HEARTBEAT, id, attempts = 2)) rupture(id)
                // Le battement de cœur relance la montre si elle revient : on rend alors la main.
                AlertPhase.FALLBACK -> if (link.send(AuroreProtocol.PATH_HEARTBEAT, id, attempts = 1)) exitFallback()
                else -> Unit
            }
        }
    }

    /** Connexion perdue en pleine alerte : les deux appareils sonnent 30 s. */
    private suspend fun rupture(id: String) {
        Log.i(TAG, "Connexion à la montre perdue")
        setPhase(AlertPhase.RUPTURE)
        scope.launch { link.send(AuroreProtocol.PATH_RING, id, attempts = 1) } // au cas où elle entend encore
        ringer.start()
        delay(AuroreProtocol.RING_DURATION_MS)
        ringer.stop()
        if (link.send(AuroreProtocol.PATH_HEARTBEAT, id, attempts = 1)) setPhase(AlertPhase.WATCH) else enterFallback()
    }

    private fun enterFallback() {
        if (phase == AlertPhase.FALLBACK) return
        Log.i(TAG, "Montre injoignable : mode de secours ${prefs.fallbackMode}")
        setPhase(AlertPhase.FALLBACK)
        wakeScreen()
        // Bannière + écran lumineux seulement quand l'app n'est pas déjà à l'écran.
        glowJob = scope.launch {
            AlertState.appVisible.collect { visible -> if (visible) cancelGlow() else showGlow() }
        }
        vibration.start(scope, VibrationPattern.PROGRESSIVE)
        if (prefs.fallbackMode == FallbackMode.LIGHT_VIBRATE_RING) {
            fallbackRingJob = scope.launch {
                delay(FALLBACK_RING_DELAY_MS)
                ringer.start()
            }
        }
    }

    private fun exitFallback() {
        stopPhoneSignals()
        setPhase(AlertPhase.WATCH)
    }

    private fun stopPhoneSignals() {
        fallbackRingJob?.cancel()
        fallbackRingJob = null
        glowJob?.cancel()
        glowJob = null
        vibration.stop()
        ringer.stop()
        cancelGlow()
    }

    private fun cancelGlow() {
        getSystemService(NotificationManager::class.java).cancel(NOTIF_GLOW)
    }

    /** Défi réussi : tout s'arrête, et STOP est répété jusqu'à ce que la montre confirme. */
    private fun solved() {
        val alert = current ?: prefs.activeAlert
        alertJob?.cancel()
        alertJob = null
        stopPhoneSignals()
        current = null
        prefs.activeAlert = null
        AlertState.set(null)
        if (alert == null) {
            finish()
            return
        }
        if (!watchReached) {
            // La montre n'a jamais reçu cette alerte : un seul STOP de politesse suffit.
            scope.launch {
                link.send(AuroreProtocol.PATH_STOP, alert.id, attempts = 1)
                finish()
            }
            return
        }
        notifyStopping()
        stopJob?.cancel()
        stopJob = scope.launch {
            val deadline = System.currentTimeMillis() + AuroreProtocol.WATCH_SAFETY_CAP_MS
            while (System.currentTimeMillis() < deadline) {
                if (link.send(AuroreProtocol.PATH_STOP, alert.id)) break
                delay(AuroreProtocol.HEARTBEAT_INTERVAL_MS)
            }
            stopJob = null
            finish()
        }
    }

    private fun finish() {
        if (current != null) return // une nouvelle alerte a démarré entre-temps
        releaseCpu()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun setPhase(p: AlertPhase) {
        if (p == AlertPhase.WATCH) watchReached = true
        phase = p
        AlertState.phase(p)
    }

    // --- Notifications ---

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun goForeground(kind: AlertKind) {
        val title = if (kind == AlertKind.ALARM) "Réveil en cours" else "Minuteur terminé"
        val n = Notification.Builder(this, AuroreApp.CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText("Ouvre Aurore pour relever le défi")
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(openAppIntent())
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
        startForeground(NOTIF_ALERT, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
    }

    /** Reste au premier plan le temps que la montre confirme l'arrêt (le défi vient d'être réussi, l'app est visible). */
    private fun notifyStopping() {
        val n = Notification.Builder(this, AuroreApp.CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Arrêt de la montre…")
            .setOngoing(true)
            .build()
        runCatching { startForeground(NOTIF_ALERT, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED) }
            .onFailure { getSystemService(NotificationManager::class.java).notify(NOTIF_ALERT, n) }
    }

    /** Mode de secours : écran lumineux par-dessus le verrouillage (sans le défi). */
    private fun showGlow() {
        val glow = PendingIntent.getActivity(
            this, 1, Intent(this, GlowActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(this, AuroreApp.CHANNEL_GLOW)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Ta montre ne répond pas")
            .setContentText("Déverrouille ton téléphone pour relever le défi")
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(glow, true)
            .setContentIntent(openAppIntent())
            .build()
        getSystemService(NotificationManager::class.java).notify(NOTIF_GLOW, n)
    }

    /** Si l'intent plein écran n'est pas autorisé, on allume au moins l'écran. */
    private fun wakeScreen() {
        @Suppress("DEPRECATION")
        runCatching {
            getSystemService(PowerManager::class.java).newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "Aurore:glow",
            ).acquire(10_000L)
        }
    }

    // --- Verrous ---

    private fun acquireCpu() {
        if (cpuLock?.isHeld == true) return
        cpuLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Aurore:alert")
            .apply {
                setReferenceCounted(false)
                acquire(MAX_ALERT_MS)
            }
    }

    private fun releaseCpu() {
        if (cpuLock?.isHeld == true) cpuLock?.release()
        cpuLock = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopPhoneSignals()
        releaseCpu()
        scope.cancel()
        // Si le système tue le service en pleine alerte, prefs.activeAlert permet la reprise.
        if (prefs.activeAlert == null) AlertState.set(null)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AlertService"
        private const val ACTION_START = "com.ivantorbey.aurore.alert.START"
        private const val ACTION_RESUME = "com.ivantorbey.aurore.alert.RESUME"
        private const val ACTION_SOLVED = "com.ivantorbey.aurore.alert.SOLVED"
        private const val EXTRA_KIND = "kind"
        private const val NOTIF_ALERT = 1
        private const val NOTIF_GLOW = 2
        private const val FALLBACK_RING_DELAY_MS = 60_000L
        private const val MAX_ALERT_MS = 2 * 60 * 60 * 1000L

        fun start(context: Context, kind: AlertKind) {
            context.startForegroundService(
                Intent(context, AlertService::class.java).setAction(ACTION_START).putExtra(EXTRA_KIND, kind.name),
            )
        }

        fun resume(context: Context) {
            context.startForegroundService(Intent(context, AlertService::class.java).setAction(ACTION_RESUME))
        }

        /** Appelé uniquement par l'écran de défi, une fois la question réflexive répondue. */
        fun solved(context: Context) {
            context.startService(Intent(context, AlertService::class.java).setAction(ACTION_SOLVED))
        }
    }
}
