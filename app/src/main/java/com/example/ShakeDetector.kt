package com.example

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

/**
 * Monitors [Sensor.TYPE_LINEAR_ACCELERATION] (with a high-pass accelerometer fallback if linear
 * acceleration is unavailable) and emits shake triggers with normalized intensity [0.25f..1.0f].
 */
class ShakeDetector(
  context: Context,
  private val onShake: (intensity: Float) -> Unit,
) : SensorEventListener {

  companion object {
    const val SHAKE_THRESHOLD_MS2 = 11.5f
    private const val MAX_EXPECTED_MS2 = 34.0f
    private const val COOLDOWN_MS = 95L
    private const val GRAVITY_FILTER_ALPHA = 0.8f
  }

  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
  private val linearAccelerationSensor: Sensor? =
    sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
  private val fallbackAccelerometer: Sensor? =
    if (linearAccelerationSensor == null) {
      sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    } else {
      null
    }

  private var lastTriggerTimeMs: Long = 0L
  private var isListening: Boolean = false
  private val gravity = FloatArray(3)
  private var hasGravitySample = false

  fun start() {
    if (isListening) return
    val activeSensor = linearAccelerationSensor ?: fallbackAccelerometer ?: return
    sensorManager.registerListener(this, activeSensor, SensorManager.SENSOR_DELAY_GAME)
    isListening = true
  }

  fun stop() {
    if (!isListening) return
    sensorManager.unregisterListener(this)
    isListening = false
    hasGravitySample = false
  }

  override fun onSensorChanged(event: SensorEvent) {
    val ax: Float
    val ay: Float
    val az: Float

    if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
      ax = event.values[0]
      ay = event.values[1]
      az = event.values[2]
    } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
      if (!hasGravitySample) {
        gravity[0] = event.values[0]
        gravity[1] = event.values[1]
        gravity[2] = event.values[2]
        hasGravitySample = true
        return
      }
      gravity[0] = GRAVITY_FILTER_ALPHA * gravity[0] + (1f - GRAVITY_FILTER_ALPHA) * event.values[0]
      gravity[1] = GRAVITY_FILTER_ALPHA * gravity[1] + (1f - GRAVITY_FILTER_ALPHA) * event.values[1]
      gravity[2] = GRAVITY_FILTER_ALPHA * gravity[2] + (1f - GRAVITY_FILTER_ALPHA) * event.values[2]
      ax = event.values[0] - gravity[0]
      ay = event.values[1] - gravity[1]
      az = event.values[2] - gravity[2]
    } else {
      return
    }

    val magnitude = sqrt(ax * ax + ay * ay + az * az)
    if (magnitude < SHAKE_THRESHOLD_MS2) return

    val nowMs = SystemClock.elapsedRealtime()
    if (nowMs - lastTriggerTimeMs < COOLDOWN_MS) return

    lastTriggerTimeMs = nowMs
    val normalized =
      ((magnitude - SHAKE_THRESHOLD_MS2) / (MAX_EXPECTED_MS2 - SHAKE_THRESHOLD_MS2))
        .coerceIn(0f, 1f)
    val volumeIntensity = 0.25f + normalized * 0.75f
    onShake(volumeIntensity)
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
