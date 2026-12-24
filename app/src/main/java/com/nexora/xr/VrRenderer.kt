package com.nexora.xr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20 as GL
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2

class VrRenderer(private val head: HeadTracker, private val hands: HandTracker) : GLSurfaceView.Renderer {
    @Volatile var recenter = false
    private var centered = false
    private var yaw = 0f
    private var width = 1
    private var height = 1
    private var program = 0
    private var white = 0
    private var buttons = IntArray(3)
    private var title = 0
    private var showCubes = true
    private var colorIndex = 0
    private var looking = -1
    private var since = 0L
    private var done = false

    private val view = FloatArray(16)
    private val eye = FloatArray(16)
    private val projection = FloatArray(16)
    private val colors = arrayOf(
        floatArrayOf(0.2f, 0.6f, 1f), floatArrayOf(1f, 0.35f, 0.3f), floatArrayOf(0.3f, 0.9f, 0.4f))

    private val quad = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(floatArrayOf(-0.5f, -0.5f, 0f, 1f, 0.5f, -0.5f, 1f, 1f,
            -0.5f, 0.5f, 0f, 0f, 0.5f, 0.5f, 1f, 0f))
    }

    override fun onSurfaceCreated(unused: GL10?, config: EGLConfig?) {
        program = GL.glCreateProgram()
        GL.glAttachShader(program, shader(GL.GL_VERTEX_SHADER,
            "uniform mat4 m; attribute vec2 p; attribute vec2 t; varying vec2 v;" +
            "void main(){ v=t; gl_Position=m*vec4(p,0.0,1.0); }"))
        GL.glAttachShader(program, shader(GL.GL_FRAGMENT_SHADER,
            "precision mediump float; uniform sampler2D s; uniform vec4 c; varying vec2 v;" +
            "void main(){ gl_FragColor=texture2D(s,v)*c; }"))
        GL.glBindAttribLocation(program, 0, "p")
        GL.glBindAttribLocation(program, 1, "t")
        GL.glLinkProgram(program)
        val dot = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        dot.eraseColor(Color.WHITE)
        white = texture(dot)
        title = label("NEXORA XR 0.3")
        buttons = intArrayOf(label("CUBOS"), label("COLOR"), label("CENTRAR"))
    }

    private fun shader(type: Int, code: String): Int {
        val s = GL.glCreateShader(type)
        GL.glShaderSource(s, code)
        GL.glCompileShader(s)
        return s
    }

    private fun texture(bitmap: Bitmap): Int {
        val id = IntArray(1)
        GL.glGenTextures(1, id, 0)
        GL.glBindTexture(GL.GL_TEXTURE_2D, id[0])
        GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MIN_FILTER, GL.GL_LINEAR)
        GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_S, GL.GL_CLAMP_TO_EDGE)
        GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_T, GL.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
        return id[0]
    }

    private fun label(text: String): Int {
        val bitmap = Bitmap.createBitmap(512, 256, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(40, 45, 70))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 64f
        Canvas(bitmap).drawText(text, 256f, 150f, paint)
        return texture(bitmap)
    }

    override fun onSurfaceChanged(unused: GL10?, w: Int, h: Int) {
        width = w
        height = h
        Matrix.perspectiveM(projection, 0, 90f, (w / 2f) / h, 0.1f, 100f)
    }

    override fun onDrawFrame(unused: GL10?) {
        GL.glViewport(0, 0, width, height)
        GL.glClearColor(0.03f, 0.04f, 0.09f, 1f)
        GL.glClear(GL.GL_COLOR_BUFFER_BIT or GL.GL_DEPTH_BUFFER_BIT)
        updateView()
        updateGaze()
        GL.glUseProgram(program)
        GL.glEnable(GL.GL_DEPTH_TEST)
        GL.glEnable(GL.GL_BLEND)
        GL.glBlendFunc(GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA)
        quad.position(0)
        GL.glVertexAttribPointer(0, 2, GL.GL_FLOAT, false, 16, quad)
        quad.position(2)
        GL.glVertexAttribPointer(1, 2, GL.GL_FLOAT, false, 16, quad)
        GL.glEnableVertexAttribArray(0)
        GL.glEnableVertexAttribArray(1)
        for (side in 0..1) {
            GL.glViewport(side * width / 2, 0, width / 2, height)
            Matrix.setIdentityM(eye, 0)
            Matrix.translateM(eye, 0, if (side == 0) 0.032f else -0.032f, 0f, 0f)
            val vp = multiply(projection, multiply(eye, view))
            drawScene(vp)
            GL.glDisable(GL.GL_DEPTH_TEST)
            val dot = model(0f, 0f, -2f)
            Matrix.scaleM(dot, 0, 0.025f, 0.025f, 1f)
            draw(multiply(projection, multiply(eye, dot)), white, 1f, 1f, 1f)
            drawHands()
            GL.glEnable(GL.GL_DEPTH_TEST)
        }
    }

    private fun updateView() {
        val r = head.rotation
        if (r == null) { Matrix.setIdentityM(view, 0); return }
        val level = abs(r[10]) < 0.5f
        if (recenter || (!centered && level)) {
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

    private val points = Array(2) { FloatArray(42) }
    private val visible = BooleanArray(2)
    private var count = 0
    private var pinch = false

    private fun updateHands() {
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
    }

    private fun distance(a: Int, b: Int): Float {
        val p = points[0]
        return kotlin.math.hypot(p[a * 2] - p[b * 2], p[a * 2 + 1] - p[b * 2 + 1])
    }

    private fun drawHands() {
        for (h in 0 until count) for (i in 0..20) {
            val m = model(points[h][i * 2], points[h][i * 2 + 1], -2f)
            val size = if (i == 4 || i == 8) 0.07f else 0.04f
            Matrix.scaleM(m, 0, size, size, 1f)
            val green = h == 0 && pinch
            draw(multiply(projection, multiply(eye, m)), white,
                if (green) 0.2f else 1f, if (green) 1f else 0.8f, if (green) 0.3f else 0.6f)
        }
    }

    private fun updateGaze() {
        updateHands()
        var px = 0f
        var py = 0f
        var pz = -1f
        var clicked = false
        if (count > 0) {
            px = (points[0][8] + points[0][16]) / 2f
            py = (points[0][9] + points[0][17]) / 2f
            pz = -2f
            val ratio = distance(4, 8) / maxOf(distance(0, 9), 0.01f)
            val before = pinch
            pinch = if (pinch) ratio < 0.45f else ratio < 0.3f
            clicked = pinch && !before
        } else pinch = false

        val dx = view[0] * px + view[1] * py + view[2] * pz
        val dy = view[4] * px + view[5] * py + view[6] * pz
        val dz = view[8] * px + view[9] * py + view[10] * pz
        var target = -1
        if (dz < 0f) {
            val x = dx * (-3f / dz)
            val y = dy * (-3f / dz)
            for (i in 0..2) if (abs(x - (i - 1) * 1.2f) < 0.5f && abs(y) < 0.25f) target = i
        }
        val now = SystemClock.elapsedRealtime()
        if (target != looking) { looking = target; since = now; done = false }
        val dwell = count == 0 && !done && now - since > 1500
        if (target >= 0 && (clicked || dwell)) {
            done = true
            when (target) {
                0 -> showCubes = !showCubes
                1 -> colorIndex = (colorIndex + 1) % colors.size
                2 -> recenter = true
            }
        }
    }

    private fun drawScene(vp: FloatArray) {
        for (i in -8..8) {
            val a = model(i.toFloat(), -1.6f, 0f)
            Matrix.rotateM(a, 0, -90f, 1f, 0f, 0f)
            Matrix.scaleM(a, 0, 0.02f, 16f, 1f)
            draw(multiply(vp, a), white, 0.25f, 0.35f, 0.6f)
            val b = model(0f, -1.6f, i.toFloat())
            Matrix.rotateM(b, 0, -90f, 1f, 0f, 0f)
            Matrix.scaleM(b, 0, 16f, 0.02f, 1f)
            draw(multiply(vp, b), white, 0.25f, 0.35f, 0.6f)
        }
        val angle = SystemClock.elapsedRealtime() % 12000 * 0.03f
        if (showCubes) {
            cube(vp, -2.5f, 0f, -3.5f, angle)
            cube(vp, 2.5f, 0f, -3.5f, -angle)
            cube(vp, 0f, 0f, 4f, angle)
        }
        val t = model(0f, 0.8f, -3f)
        Matrix.scaleM(t, 0, 1.8f, 0.6f, 1f)
        draw(multiply(vp, t), title, 1f, 1f, 1f)
        for (i in 0..2) {
            val b = model((i - 1) * 1.2f, 0f, -3f)
            val grow = if (i == looking) 1.15f else 1f
            Matrix.scaleM(b, 0, grow, 0.5f * grow, 1f)
            val light = if (i == looking) 1.8f else 1f
            draw(multiply(vp, b), buttons[i], light, light, light)
        }
    }

    private fun cube(vp: FloatArray, x: Float, y: Float, z: Float, angle: Float) {
        val color = colors[colorIndex]
        for (face in 0..5) {
            val m = model(x, y, z)
            Matrix.rotateM(m, 0, angle, 0.3f, 1f, 0f)
            if (face < 4) Matrix.rotateM(m, 0, face * 90f, 0f, 1f, 0f)
            else Matrix.rotateM(m, 0, if (face == 4) 90f else -90f, 1f, 0f, 0f)
            Matrix.translateM(m, 0, 0f, 0f, 0.4f)
            Matrix.scaleM(m, 0, 0.8f, 0.8f, 1f)
            val s = 1f - face * 0.1f
            draw(multiply(vp, m), white, color[0] * s, color[1] * s, color[2] * s)
        }
    }

    private fun model(x: Float, y: Float, z: Float) = FloatArray(16).also {
        Matrix.setIdentityM(it, 0)
        Matrix.translateM(it, 0, x, y, z)
    }

    private fun multiply(a: FloatArray, b: FloatArray) =
        FloatArray(16).also { Matrix.multiplyMM(it, 0, a, 0, b, 0) }

    private fun draw(m: FloatArray, tex: Int, r: Float, g: Float, b: Float) {
        GL.glUniformMatrix4fv(GL.glGetUniformLocation(program, "m"), 1, false, m, 0)
        GL.glUniform4f(GL.glGetUniformLocation(program, "c"), r, g, b, 1f)
        GL.glBindTexture(GL.GL_TEXTURE_2D, tex)
        GL.glDrawArrays(GL.GL_TRIANGLE_STRIP, 0, 4)
    }
}
