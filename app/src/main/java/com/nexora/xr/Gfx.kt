package com.nexora.xr

import android.graphics.*
import android.opengl.GLES20 as GL
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Gfx {
    private val program = GL.glCreateProgram()
    private val labels = HashMap<String, Int>()
    private val quad = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(floatArrayOf(-0.5f, -0.5f, 0f, 1f, 0.5f, -0.5f, 1f, 1f, -0.5f, 0.5f, 0f, 0f, 0.5f, 0.5f, 1f, 0f))
    }
    val white: Int

    init {
        attach(GL.GL_VERTEX_SHADER, "uniform mat4 m; attribute vec2 p; attribute vec2 t; varying vec2 v;" +
            "void main(){ v=t; gl_Position=m*vec4(p,0.0,1.0); }")
        attach(GL.GL_FRAGMENT_SHADER, "precision mediump float; uniform sampler2D s; uniform vec4 c;" +
            "varying vec2 v; void main(){ gl_FragColor=texture2D(s,v)*c; }")
        GL.glBindAttribLocation(program, 0, "p")
        GL.glBindAttribLocation(program, 1, "t")
        GL.glLinkProgram(program)
        val b = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        b.eraseColor(Color.WHITE)
        white = texture(b)
    }

    private fun attach(type: Int, code: String) {
        val s = GL.glCreateShader(type)
        GL.glShaderSource(s, code)
        GL.glCompileShader(s)
        GL.glAttachShader(program, s)
    }

    fun begin() {
        GL.glUseProgram(program)
        GL.glEnable(GL.GL_BLEND)
        GL.glBlendFunc(GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA)
        quad.position(0)
        GL.glVertexAttribPointer(0, 2, GL.GL_FLOAT, false, 16, quad)
        quad.position(2)
        GL.glVertexAttribPointer(1, 2, GL.GL_FLOAT, false, 16, quad)
        GL.glEnableVertexAttribArray(0)
        GL.glEnableVertexAttribArray(1)
    }

    fun texture(b: Bitmap): Int {
        val id = IntArray(1)
        GL.glGenTextures(1, id, 0)
        GL.glBindTexture(GL.GL_TEXTURE_2D, id[0])
        GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MIN_FILTER, GL.GL_LINEAR)
        GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_S, GL.GL_CLAMP_TO_EDGE)
        GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_T, GL.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL.GL_TEXTURE_2D, 0, b, 0)
        b.recycle()
        return id[0]
    }

    fun label(text: String, w: Float, h: Float): Int = labels.getOrPut("$text $w $h") {
        val bw = (w * 256).toInt()
        val bh = (h * 256).toInt()
        val b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 30f
        Canvas(b).drawText(text, bw / 2f, bh / 2f + 11f, paint)
        texture(b)
    }

    fun draw(vp: FloatArray, m: FloatArray, tex: Int, r: Float, g: Float, b: Float, a: Float = 1f) {
        val out = FloatArray(16)
        Matrix.multiplyMM(out, 0, vp, 0, m, 0)
        GL.glUniformMatrix4fv(GL.glGetUniformLocation(program, "m"), 1, false, out, 0)
        GL.glUniform4f(GL.glGetUniformLocation(program, "c"), r, g, b, a)
        GL.glBindTexture(GL.GL_TEXTURE_2D, tex)
        GL.glDrawArrays(GL.GL_TRIANGLE_STRIP, 0, 4)
    }

    fun model(x: Float, y: Float, z: Float, sx: Float, sy: Float, ry: Float = 0f, rx: Float = 0f): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, x, y, z)
        Matrix.rotateM(m, 0, ry, 0f, 1f, 0f)
        Matrix.rotateM(m, 0, rx, 1f, 0f, 0f)
        Matrix.scaleM(m, 0, sx, sy, 1f)
        return m
    }

    fun box(vp: FloatArray, x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, color: Int) {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        fun face(m: FloatArray, s: Float) = draw(vp, m, white, r * s, g * s, b * s)
        face(model(x, y, z + d / 2, w, h), 0.9f)
        face(model(x, y, z - d / 2, w, h), 0.6f)
        face(model(x - w / 2, y, z, d, h, 90f), 0.75f)
        face(model(x + w / 2, y, z, d, h, 90f), 0.75f)
        face(model(x, y + h / 2, z, w, d, 0f, 90f), 1.15f)
        face(model(x, y - h / 2, z, w, d, 0f, 90f), 0.5f)
    }
}
