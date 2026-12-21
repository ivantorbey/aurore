package com.ivantorbey.aurore.shared

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.util.Log

/**
 * Sonnerie forte sur le flux ALARME (passe le mode Ne pas déranger). Pousse le volume alarme au
 * maximum le temps de sonner, puis le restaure.
 *
 * @param useSystemAlarmSound true : sonnerie d'alarme choisie dans le système, sinon le son
 *   embarqué ; le son embarqué sert toujours de secours.
 */
class AlarmRinger(
    private val context: Context,
    private val useSystemAlarmSound: Boolean,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var player: MediaPlayer? = null
    private var savedVolume: Int? = null

    val isRinging: Boolean get() = player != null

    fun start() {
        if (player != null) return
        raiseVolume()
        val systemUri = if (useSystemAlarmSound) {
            RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        } else {
            null
        }
        player = systemUri?.let { create(it) } ?: create(bundledUri())
        if (player == null) restoreVolume()
    }

    fun stop() {
        player?.runCatching { stop(); release() }
        player = null
        restoreVolume()
    }

    private fun bundledUri(): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.aurore_ring}")

    private fun create(uri: Uri): MediaPlayer? = try {
        MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            setDataSource(context, uri)
            isLooping = true
            prepare()
            start()
        }
    } catch (e: Exception) {
        Log.w(TAG, "Lecture impossible : $uri", e)
        null
    }

    private fun raiseVolume() {
        runCatching {
            savedVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            audio.setStreamVolume(AudioManager.STREAM_ALARM, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        }.onFailure { Log.w(TAG, "Volume alarme non modifiable", it) }
    }

    private fun restoreVolume() {
        val v = savedVolume ?: return
        runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, v, 0) }
        savedVolume = null
    }

    private companion object {
        const val TAG = "AlarmRinger"
    }
}
