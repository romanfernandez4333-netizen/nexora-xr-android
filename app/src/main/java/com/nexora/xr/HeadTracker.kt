package com.nexora.xr

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

class HeadTracker(context: Context) : SensorEventListener {
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    @Volatile var rotation: FloatArray? = null

    private var w = 1f
    private var x = 0f
    private var y = 0f
    private var z = 0f
    private var ready = false
    private var last = 0L
    private val gravity = FloatArray(3)

    fun start() {
        last = 0L
        for (type in intArrayOf(Sensor.TYPE_GYROSCOPE, Sensor.TYPE_ACCELEROMETER)) {
            manager.registerListener(this, manager.getDefaultSensor(type), SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() = manager.unregisterListener(this)

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            val n = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
            if (n < 8.5f || n > 11f) { gravity.fill(0f); return }
            for (i in 0..2) gravity[i] = v[i] / n
            if (!ready) {
                if (gravity[2] > -0.99f) {
                    w = 1f + gravity[2]; x = gravity[1]; y = -gravity[0]; z = 0f
                } else {
                    w = 0f; x = 1f; y = 0f; z = 0f
                }
                normalize()
                ready = true
            }
            return
        }
        if (!ready) return
        val dt = if (last == 0L) 0f else (event.timestamp - last) * 1e-9f
        last = event.timestamp

        val ux = 2 * (x * z - w * y)
        val uy = 2 * (y * z + w * x)
        val uz = 1 - 2 * (x * x + y * y)
        var gx = v[0]
        var gy = v[1]
        var gz = v[2]
        if (gravity[0] != 0f || gravity[1] != 0f || gravity[2] != 0f) {
            gx += gravity[1] * uz - gravity[2] * uy
            gy += gravity[2] * ux - gravity[0] * uz
            gz += gravity[0] * uy - gravity[1] * ux
        }

        val h = dt / 2
        val nw = w + (-x * gx - y * gy - z * gz) * h
        val nx = x + (w * gx + y * gz - z * gy) * h
        val ny = y + (w * gy - x * gz + z * gx) * h
        val nz = z + (w * gz + x * gy - y * gx) * h
        w = nw; x = nx; y = ny; z = nz
        normalize()

        rotation = floatArrayOf(
            1 - 2 * (y * y + z * z), 2 * (x * y - w * z), 2 * (x * z + w * y), 0f,
            2 * (x * y + w * z), 1 - 2 * (x * x + z * z), 2 * (y * z - w * x), 0f,
            2 * (x * z - w * y), 2 * (y * z + w * x), 1 - 2 * (x * x + y * y), 0f,
            0f, 0f, 0f, 1f)
    }

    private fun normalize() {
        val n = sqrt(w * w + x * x + y * y + z * z)
        w /= n; x /= n; y /= n; z /= n
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
