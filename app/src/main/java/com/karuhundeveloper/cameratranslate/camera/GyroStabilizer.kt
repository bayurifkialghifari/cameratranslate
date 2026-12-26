package com.karuhundeveloper.cameratranslate.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs

/**
 * Lightweight gyroscope drift stabilizer.
 * Shifts existing AR overlay coordinates smoothly in the ~250–300 ms gaps between OCR ticks
 * when the user pans or tilts slightly, preventing the "sticky rubber band" feel.
 */
class GyroStabilizer(
    context: Context,
    private val onOffset: (dxNorm: Float, dyNorm: Float) -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private var lastNs = 0L
    private var accumX = 0f
    private var accumY = 0f

    // Approximate horizontal/vertical FOV scaling for portrait phone cameras.
    private val scaleX = 0.72f
    private val scaleY = 0.48f

    fun start() {
        lastNs = 0L
        accumX = 0f
        accumY = 0f
        if (gyro != null) {
            sensorManager?.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    /** Called immediately whenever a fresh OCR tick delivers updated absolute box positions. */
    fun resetOffset() {
        accumX = 0f
        accumY = 0f
        onOffset(0f, 0f)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (lastNs == 0L) {
            lastNs = event.timestamp
            return
        }
        val dt = ((event.timestamp - lastNs) * 1e-9f).coerceIn(0f, 0.1f)
        lastNs = event.timestamp

        // In portrait orientation: rotation around Y pans horizontally, around X tilts vertically.
        val wx = if (abs(event.values[0]) > 0.02f) event.values[0] else 0f
        val wy = if (abs(event.values[1]) > 0.02f) event.values[1] else 0f

        accumX = (accumX + wy * dt * scaleX).coerceIn(-0.18f, 0.18f)
        accumY = (accumY - wx * dt * scaleY).coerceIn(-0.18f, 0.18f)
        onOffset(accumX, accumY)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
