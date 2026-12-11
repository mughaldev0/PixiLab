package com.example.pixizero.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.pixizero.state.HorizonState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Hardware gyroscope/accelerometer 2-axis horizon level tracker using Android [SensorManager].
 * Uses `TYPE_ROTATION_VECTOR` when available with automatic fallback to `TYPE_ACCELEROMETER`.
 */
class HorizonSensorTracker(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _horizon = MutableStateFlow(HorizonState())
    val horizon: StateFlow<HorizonState> = _horizon.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private var smoothRoll = 0f
    private var smoothPitch = 0f
    private var registered = false

    fun start() {
        if (registered || sensorManager == null) return
        val sensor = rotationSensor ?: accelSensor ?: return
        sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        registered = true
    }

    fun stop() {
        if (!registered || sensorManager == null) return
        sensorManager.unregisterListener(this)
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (rawRoll, rawPitch) = when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                // Portrait camera held upright: pitch around -90 deg means level upright
                val pitchDeg = Math.toDegrees(orientationAngles[1].toDouble()).toFloat() + 90f
                val rollDeg = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
                rollDeg.coerceIn(-45f, 45f) to pitchDeg.coerceIn(-45f, 45f)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                val rollDeg = Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
                val pitchDeg = Math.toDegrees(atan2(az.toDouble(), sqrt((ax * ax + ay * ay).toDouble()))).toFloat()
                rollDeg.coerceIn(-45f, 45f) to pitchDeg.coerceIn(-45f, 45f)
            }
            else -> return
        }

        // Light low-pass smoothing for jitter-free precision level needle
        val alpha = 0.22f
        smoothRoll += (rawRoll - smoothRoll) * alpha
        smoothPitch += (rawPitch - smoothPitch) * alpha
        _horizon.value = HorizonState(rollDeg = smoothRoll, pitchDeg = smoothPitch)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
