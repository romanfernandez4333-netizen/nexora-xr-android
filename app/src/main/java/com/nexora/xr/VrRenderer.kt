package com.nexora.xr

import android.opengl.GLES20 as GL
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class VrRenderer(private val head: HeadTracker, private val hands: HandTracker) : GLSurfaceView.Renderer {
    @Volatile var recenter = false
    private var centered = false
    private var yaw = 0f
    private var width = 1
    private var height = 1
    private lateinit var g: Gfx
    private lateinit var room: Room
    private lateinit var menu: Menu
    private val view = FloatArray(16)
    private val projection = FloatArray(16)
    private val points = Array(2) { FloatArray(42) }
    private val visible = BooleanArray(2)
    private var count = 0
    private var pinch = false

    override fun onSurfaceCreated(unused: GL10?, config: EGLConfig?) {
        g = Gfx()
        room = Room(g)
        menu = Menu(g) { recenter = true }
    }

    override fun onSurfaceChanged(unused: GL10?, w: Int, h: Int) {
        width = w
        height = h
        Matrix.perspectiveM(projection, 0, 90f, (w / 2f) / h, 0.1f, 100f)
    }

    override fun onDrawFrame(unused: GL10?) {
        GL.glViewport(0, 0, width, height)
        GL.glClear(GL.GL_COLOR_BUFFER_BIT or GL.GL_DEPTH_BUFFER_BIT)
        updateView()
        updateInput()
        g.begin()
        for (side in 0..1) {
            GL.glViewport(side * width / 2, 0, width / 2, height)
            val eye = FloatArray(16)
            Matrix.setIdentityM(eye, 0)
            Matrix.translateM(eye, 0, if (side == 0) 0.032f else -0.032f, 0f, 0f)
            val front = multiply(projection, eye)
            val vp = multiply(front, view)
            GL.glEnable(GL.GL_DEPTH_TEST)
            room.draw(vp)
            GL.glDisable(GL.GL_DEPTH_TEST)
            menu.draw(vp)
            if (count == 0) g.draw(front, g.model(0f, 0f, -2f, 0.025f, 0.025f), g.white, 1f, 1f, 1f)
            else drawHands(front)
        }
    }

    private fun multiply(a: FloatArray, b: FloatArray) =
        FloatArray(16).also { Matrix.multiplyMM(it, 0, a, 0, b, 0) }

    private fun updateView() {
        val r = head.rotation
        if (r == null) { Matrix.setIdentityM(view, 0); return }
        if (recenter || (!centered && abs(r[10]) < 0.5f)) {
            yaw = Math.toDegrees(atan2(r[2].toDouble(), -r[6].toDouble())).toFloat()
            centered = true
            recenter = false
        }
        val screen = FloatArray(16)
        Matrix.setRotateM(screen, 0, 90f, 0f, 0f, 1f)
        val result = multiply(screen, r)
        Matrix.rotateM(result, 0, 90f, 1f, 0f, 0f)
        Matrix.rotateM(result, 0, yaw, 0f, 1f, 0f)
        result.copyInto(view)
    }

    private fun updateInput() {
        val found = hands.hands
        count = minOf(found.size, 2)
        for (h in 0..1) {
            if (h >= count) { visible[h] = false; continue }
            for (i in 0..20) {
                val x = (found[h][i * 2] - 0.5f) * 2.6f
                val y = -(found[h][i * 2 + 1] - 0.5f) * 1.95f
                val old = points[h]
                val move = abs(x - old[i * 2]) + abs(y - old[i * 2 + 1])
                val a = if (visible[h]) minOf(1f, 0.35f + move * 4f) else 1f
                old[i * 2] += (x - old[i * 2]) * a
                old[i * 2 + 1] += (y - old[i * 2 + 1]) * a
            }
            visible[h] = true
        }
        var px = 0f
        var py = 0f
        var clicked = false
        val p = points[0]
        fun distance(a: Int, b: Int) = hypot(p[a * 2] - p[b * 2], p[a * 2 + 1] - p[b * 2 + 1])
        if (count > 0) {
            px = (p[8] + p[16]) / 2f
            py = (p[9] + p[17]) / 2f
            val ratio = distance(4, 8) / maxOf(distance(0, 9), 0.01f)
            val before = pinch
            pinch = if (pinch) ratio < 0.45f else ratio < 0.3f
            clicked = pinch && !before
        } else pinch = false
        val pz = -2f
        menu.update(
            view[0] * px + view[1] * py + view[2] * pz,
            view[4] * px + view[5] * py + view[6] * pz,
            view[8] * px + view[9] * py + view[10] * pz,
            count > 0, pinch, clicked)
    }

    private fun drawHands(front: FloatArray) {
        for (h in 0 until count) for (i in 0..20) {
            val tip = i == 4 || i == 8
            if (!menu.showPoints && !tip) continue
            val size = if (tip) 0.06f else 0.03f
            val green = h == 0 && pinch
            g.draw(front, g.model(points[h][i * 2], points[h][i * 2 + 1], -2f, size, size), g.white,
                if (green) 0.2f else 1f, if (green) 1f else 0.8f, if (green) 0.3f else 0.6f)
        }
    }
}
