package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.domain.TiltVector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Sensor fusion listener combining TYPE_ROTATION_VECTOR (gyroscope + accelerometer)
 * with graceful TYPE_ACCELEROMETER fallback for real-time 3D light direction,
 * crystal specular sweeps, parallax nebula drift, and Forge shake-to-superheat.
 */
class SeismicTiltSensor(context: Context) : SensorEventListener {

    private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationVector: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _tilt = MutableStateFlow(TiltVector())
    val tilt: StateFlow<TiltVector> = _tilt.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private var smoothX = 0.25f
    private var smoothY = -0.35f
    private var smoothZ = 0.85f
    private var smoothShake = 0f
    private var registered = false

    fun start() {
        if (registered || sensorManager == null) return
        var anyRegistered = false
        if (rotationVector != null) {
            anyRegistered = sensorManager.registerListener(
                this, rotationVector, SensorManager.SENSOR_DELAY_GAME
            ) || anyRegistered
        }
        if (accelerometer != null) {
            anyRegistered = sensorManager.registerListener(
                this, accelerometer, SensorManager.SENSOR_DELAY_GAME
            ) || anyRegistered
        }
        registered = anyRegistered
    }

    fun stop() {
        if (!registered) return
        sensorManager?.unregisterListener(this)
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val ev = event ?: return
        when (ev.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, ev.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val pitch = orientationAngles[1].coerceIn(-1.2f, 1.2f)
                val roll = orientationAngles[2].coerceIn(-1.2f, 1.2f)
                smoothX = smoothX * 0.84f + (roll / 1.2f) * 0.16f
                smoothY = smoothY * 0.84f + (-pitch / 1.2f) * 0.16f
                smoothZ = (1f - (smoothX * smoothX + smoothY * smoothY) * 0.4f).coerceIn(0.35f, 1f)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (ev.values.size < 3) return
                val gx = ev.values[0] / SensorManager.GRAVITY_EARTH
                val gy = ev.values[1] / SensorManager.GRAVITY_EARTH
                val gz = ev.values[2] / SensorManager.GRAVITY_EARTH
                if (rotationVector == null) {
                    smoothX = smoothX * 0.86f + gx.coerceIn(-1f, 1f) * 0.14f
                    smoothY = smoothY * 0.86f + gy.coerceIn(-1f, 1f) * 0.14f
                    smoothZ = gz.coerceIn(0.25f, 1f)
                }
                val totalG = sqrt(gx * gx + gy * gy + gz * gz)
                val shake = (abs(totalG - 1f) * 1.55f).coerceIn(0f, 2.2f)
                smoothShake = smoothShake * 0.72f + shake * 0.28f
            }
        }
        _tilt.value = TiltVector(
            x = smoothX,
            y = smoothY,
            z = smoothZ,
            shakeMagnitude = smoothShake
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}
