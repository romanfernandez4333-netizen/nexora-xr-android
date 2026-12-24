package com.nexora.xr

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var head: HeadTracker
    private lateinit var hands: HandTracker
    private lateinit var view: GLSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        head = HeadTracker(this)
        hands = HandTracker(this) { message ->
            runOnUiThread { Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
        }
        val renderer = VrRenderer(head, hands)
        view = GLSurfaceView(this)
        view.setEGLContextClientVersion(2)
        view.setRenderer(renderer)
        view.setOnClickListener { renderer.recenter = true }
        setContentView(view)
        if (!cameraAllowed()) requestPermissions(arrayOf(Manifest.permission.CAMERA), 1)
    }

    private fun cameraAllowed() =
        checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    override fun onResume() {
        super.onResume()
        view.onResume()
        head.start()
        if (cameraAllowed()) hands.start()
    }

    override fun onPause() {
        hands.stop()
        head.stop()
        view.onPause()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
}
