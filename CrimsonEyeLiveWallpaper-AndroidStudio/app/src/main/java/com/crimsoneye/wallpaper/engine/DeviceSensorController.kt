package com.crimsoneye.wallpaper.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.min

/**
 * Manages phone motion (Game Rotation Vector / Rotation Vector / Accelerometer fallback)
 * and Proximity sensors with visibility-gated registration for minimal battery use.
 * Zero per-event allocations inside onSensorChanged.
 */
class DeviceSensorController(context: Context) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val proximitySensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    @Volatile var tiltX: Float = 0f
        private set
    @Volatile var tiltY: Float = 0f
        private set
    @Volatile var isProximityNear: Boolean = false
        private set

    private var registeredGyro = false
    private var registeredProximity = false
    private var baselineInitialized = false
    private var baseRoll = 0f
    private var basePitch = 0f

    // Pre-allocated matrices to avoid GC churn on sensor callbacks
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    fun start(enableGyro: Boolean, enableProximity: Boolean, batterySaving: Boolean) {
        val manager = sensorManager ?: return
        val delay = if (batterySaving) SensorManager.SENSOR_DELAY_UI else SensorManager.SENSOR_DELAY_GAME

        if (enableGyro && rotationSensor != null && !registeredGyro) {
            baselineInitialized = false
            registeredGyro = manager.registerListener(this, rotationSensor, delay)
        } else if (!enableGyro && registeredGyro && rotationSensor != null) {
            manager.unregisterListener(this, rotationSensor)
            registeredGyro = false
            tiltX = 0f
            tiltY = 0f
        }

        if (enableProximity && proximitySensor != null && !registeredProximity) {
            registeredProximity = manager.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
        } else if (!enableProximity && registeredProximity && proximitySensor != null) {
            manager.unregisterListener(this, proximitySensor)
            registeredProximity = false
            isProximityNear = false
        }
    }

    fun stop() {
        if (registeredGyro || registeredProximity) {
            sensorManager?.unregisterListener(this)
            registeredGyro = false
            registeredProximity = false
        }
        baselineInitialized = false
        tiltX = 0f
        tiltY = 0f
        isProximityNear = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val pitch = orientationAngles[1]
                val roll = orientationAngles[2]
                if (!baselineInitialized) {
                    baselineInitialized = true
                    baseRoll = roll
                    basePitch = pitch
                } else {
                    // Gently recenter toward user's comfortable holding angle
                    baseRoll += (roll - baseRoll) * 0.015f
                    basePitch += (pitch - basePitch) * 0.015f
                }
                tiltX = ((roll - baseRoll) / 0.48f).coerceIn(-1f, 1f)
                tiltY = (-(pitch - basePitch) / 0.45f).coerceIn(-1f, 1f)
            }

            Sensor.TYPE_ACCELEROMETER -> {
                val gx = -event.values[0] / 9.81f
                val gy = (event.values[1] - 4.5f) / 9.81f
                tiltX = (gx * 1.4f).coerceIn(-1f, 1f)
                tiltY = (-gy * 1.3f).coerceIn(-1f, 1f)
            }

            Sensor.TYPE_PROXIMITY -> {
                val maxRange = event.sensor.maximumRange.coerceAtLeast(1f)
                val nearThreshold = min(5.0f, maxRange)
                isProximityNear = event.values[0] < nearThreshold
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}
