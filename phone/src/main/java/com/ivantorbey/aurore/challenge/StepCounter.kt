package com.ivantorbey.aurore.challenge

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * Compte les pas depuis [start]. Préfère le détecteur de pas (un événement par pas, quasi
 * immédiat) ; sinon le podomètre cumulé, dont la première valeur sert de point zéro.
 */
class StepCounter(context: Context, private val onSteps: (Int) -> Unit) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val detector: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val counter: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    private var steps = 0
    private var baseline: Float? = null
    private var running = false

    /** false si aucun capteur ou si la permission manque. */
    fun start(): Boolean {
        stop()
        if (!hasPermission(appContext)) return false
        val sensor = detector ?: counter ?: return false
        steps = 0
        baseline = null
        running = sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_FASTEST)
        return running
    }

    fun stop() {
        if (running) sensors.unregisterListener(this)
        running = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_STEP_DETECTOR -> steps += event.values.size.coerceAtLeast(1)
            Sensor.TYPE_STEP_COUNTER -> {
                val total = event.values.firstOrNull() ?: return
                val base = baseline ?: total.also { baseline = it }
                steps = (total - base).toInt().coerceAtLeast(0)
            }
        }
        onSteps(steps)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        fun hasPermission(context: Context): Boolean =
            context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

        fun hasSensor(context: Context): Boolean {
            val sm = context.getSystemService(SensorManager::class.java)
            return sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null || sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
        }
    }
}
