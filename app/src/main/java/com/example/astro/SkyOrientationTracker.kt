package com.example.astro

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.PI

class SkyOrientationTracker(
    private val context: Context,
    private val onOrientationChanged: (azimuthDeg: Double, altitudeDeg: Double) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val rotationSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private var smoothedAz = 180.0
    private var smoothedAlt = 25.0
    private var hasSample = false

    val isAvailable: Boolean
        get() = rotationSensor != null

    fun start() {
        val sensor = rotationSensor ?: return
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)

        // DisplayManager rotation lookup compatible across API 24-37+
        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val (axisX, axisY) = when (rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)

        // Camera back looks along -Z axis in device coordinates
        val forwardX = -remappedMatrix[2].toDouble()
        val forwardY = -remappedMatrix[5].toDouble()
        val forwardZ = -remappedMatrix[8].toDouble()

        val rawAz = AstroMath.normalizeDeg(atan2(forwardX, forwardY) * (180.0 / PI))
        val rawAlt = (asin(forwardZ.coerceIn(-1.0, 1.0)) * (180.0 / PI)).coerceIn(-85.0, 85.0)

        if (!hasSample) {
            smoothedAz = rawAz
            smoothedAlt = rawAlt
            hasSample = true
        } else {
            val alpha = 0.14
            val dAz = AstroMath.deltaAngleDeg(rawAz, smoothedAz)
            smoothedAz = AstroMath.normalizeDeg(smoothedAz + dAz * alpha)
            smoothedAlt = (smoothedAlt + (rawAlt - smoothedAlt) * alpha).coerceIn(-85.0, 85.0)
        }

        // Suppress unused array warning while keeping matrix allocation GC-free
        orientationAngles[0] = smoothedAz.toFloat()
        orientationAngles[1] = smoothedAlt.toFloat()

        onOrientationChanged(smoothedAz, smoothedAlt)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
