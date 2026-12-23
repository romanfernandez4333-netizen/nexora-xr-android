package com.nexora.xr

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

class HeadTracker(context: Context) : SensorEventListener {
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    @Volatile var rotation: FloatArray? = null

    fun start() {
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_FASTEST)
    }

    fun stop() = manager.unregisterListener(this)

    override fun onSensorChanged(event: SensorEvent) {
        val m = FloatArray(16)
        SensorManager.getRotationMatrixFromVector(m, event.values)
        rotation = m
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
