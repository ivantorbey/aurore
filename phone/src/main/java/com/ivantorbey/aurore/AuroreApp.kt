package com.ivantorbey.aurore

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.ivantorbey.aurore.link.WatchLink

class AuroreApp : Application() {

    /** Une seule liaison par processus : elle porte l'écoute des accusés de réception. */
    val watchLink: WatchLink by lazy { WatchLink(this) }

    override fun onCreate() {
        super.onCreate()
        createChannels()
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERT, getString(R.string.channel_alert), NotificationManager.IMPORTANCE_LOW).apply {
                description = getString(R.string.channel_alert_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_GLOW, getString(R.string.channel_glow), NotificationManager.IMPORTANCE_HIGH).apply {
                description = getString(R.string.channel_glow_desc)
                setSound(null, null)
                enableVibration(false) // la vibration de secours est jouée par VibrationPlayer
                setBypassDnd(true)
            },
        )
    }

    companion object {
        const val CHANNEL_ALERT = "alert"
        const val CHANNEL_GLOW = "glow"

        fun link(context: Context): WatchLink = (context.applicationContext as AuroreApp).watchLink
    }
}
