package com.nexora.xr

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.View
import android.view.WindowManager

class MainActivity : Activity() {
    private lateinit var head: HeadTracker
    private lateinit var view: GLSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        head = HeadTracker(this)
        val renderer = VrRenderer(head)
        view = GLSurfaceView(this)
        view.setEGLContextClientVersion(2)
        view.setRenderer(renderer)
        view.setOnClickListener { renderer.recenter = true }
        setContentView(view)
    }

    override fun onResume() { super.onResume(); view.onResume(); head.start() }
    override fun onPause() { head.stop(); view.onPause(); super.onPause() }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
}
