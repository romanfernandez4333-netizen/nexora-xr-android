package com.nexora.xr

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sensors = getSystemService(SENSOR_SERVICE) as SensorManager
        val gyro = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val view = TextView(this)
        view.text = "NEXORA XR 0.1\nGiroscopio: " + if (gyro != null) "SI" else "NO"
        view.textSize = 28f
        view.gravity = Gravity.CENTER
        setContentView(view)
    }
}
