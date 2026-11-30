package com.upchiapas.fittrack.features.steps.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import com.upchiapas.fittrack.features.steps.domain.StepReading
import com.upchiapas.fittrack.features.steps.domain.StepSensor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

/** A collector owns exactly one listener. Collection is limited to an authorized tracking interval. */
class AndroidStepSensor(context: Context) : StepSensor {
    private val context = context.applicationContext
    private val manager = this.context.getSystemService(SensorManager::class.java)
    override fun available() = manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    override fun permitted() = Build.VERSION.SDK_INT < 29 ||
        context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    override fun readings() = callbackFlow {
        check(permitted()) { "ACTIVITY_RECOGNITION permission required" }
        val sensor = checkNotNull(manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)) { "Step counter unavailable" }
        val intervalStart = android.os.SystemClock.elapsedRealtimeNanos()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.timestamp < intervalStart) return
                val value = event.values.firstOrNull() ?: return
                if (!value.isFinite() || value < 0 || value.toDouble() > Long.MAX_VALUE.toDouble()) return
                if (!permitted()) {
                    close(SecurityException("Activity recognition permission revoked"))
                    return
                }
                val delivery = trySend(StepReading(value.toLong(), event.timestamp))
                if (delivery.isFailure && !delivery.isClosed) close(IllegalStateException("Step sample queue unavailable"))
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        check(manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL, 0)) {
            "Step counter listener registration failed"
        }
        awaitClose { manager.unregisterListener(listener) }
    }.buffer(Channel.UNLIMITED)
}
