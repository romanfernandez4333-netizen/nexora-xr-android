package com.nexora.xr

import android.graphics.*
import android.os.SystemClock
import kotlin.math.sin

class Room(private val g: Gfx) {
    private val wood = g.texture(wood())
    private val view = g.texture(landscape())

    private fun wood(): Bitmap {
        val b = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint()
        for (i in 0 until 16) {
            val s = (i * 37) % 30
            p.color = Color.rgb(105 + s, 62 + s / 2, 34 + s / 3)
            c.drawRect(i * 32f, 0f, i * 32f + 30f, 512f, p)
            p.color = Color.rgb(60, 35, 20)
            c.drawRect(i * 32f + 30f, 0f, i * 32f + 32f, 512f, p)
            c.drawRect(i * 32f, (i * 131 % 512).toFloat(), i * 32f + 30f, (i * 131 % 512) + 3f, p)
        }
        return b
    }

    private fun landscape(): Bitmap {
        val b = Bitmap.createBitmap(1024, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, 400f, Color.rgb(35, 40, 100), Color.rgb(190, 130, 170), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 1024f, 512f, p)
        p.shader = null
        fun triangle(x: Float, y: Float, half: Float, base: Float, color: Int) {
            p.color = color
            c.drawPath(Path().apply { moveTo(x, y); lineTo(x + half, base); lineTo(x - half, base); close() }, p)
        }
        for ((x, y) in listOf(130f to 170f, 400f to 90f, 660f to 140f, 900f to 110f)) {
            triangle(x, y, 260f, 420f, Color.rgb(75, 85, 135))
            triangle(x, y, 80f, y + 90f, Color.rgb(225, 230, 250))
        }
        p.color = Color.rgb(150, 165, 210)
        c.drawRect(0f, 390f, 1024f, 512f, p)
        for (i in 0..15) {
            val x = i * 70f + (i * 29 % 40)
            val top = 250f + (i * 53 % 120)
            for (k in 0..2) triangle(x, top + k * 40f, 30f + k * 10f, top + 75f + k * 40f, Color.rgb(20, 40, 55))
        }
        return b
    }

    fun draw(vp: FloatArray) {
        g.draw(vp, g.model(0f, -1.6f, -0.5f, 8f, 9f, 0f, -90f), wood, 0.8f, 0.8f, 0.8f)
        g.draw(vp, g.model(0f, 2f, -0.5f, 8f, 9f, 0f, 90f), wood, 0.4f, 0.4f, 0.4f)
        g.draw(vp, g.model(0f, 0.2f, -5f, 8f, 3.6f), wood, 0.7f, 0.7f, 0.7f)
        g.draw(vp, g.model(0f, 0.2f, 4f, 8f, 3.6f, 180f), wood, 0.6f, 0.6f, 0.6f)
        g.draw(vp, g.model(-4f, 0.2f, -0.5f, 9f, 3.6f, 90f), wood, 0.75f, 0.75f, 0.75f)
        g.draw(vp, g.model(4f, 0.2f, -0.5f, 9f, 3.6f, -90f), wood, 0.65f, 0.65f, 0.65f)
        g.draw(vp, g.model(0.3f, 0.3f, -4.97f, 5.6f, 2.7f), view, 1f, 1f, 1f)
        val beam = Color.rgb(65, 38, 22)
        for (x in listOf(-2.5f, -0.6f, 1.3f, 3.1f)) g.box(vp, x, 0.3f, -4.93f, 0.1f, 2.8f, 0.08f, beam)
        for (y in listOf(-1.07f, 1.68f)) g.box(vp, 0.3f, y, -4.92f, 5.8f, 0.12f, 0.1f, beam)
        for (z in listOf(-4f, -2f, 0f, 2f)) g.box(vp, 0f, 1.9f, z, 8f, 0.18f, 0.22f, beam)

        g.box(vp, -3.75f, 0.2f, -2.6f, 0.5f, 3.6f, 1.8f, Color.rgb(105, 92, 85))
        g.box(vp, -3.48f, -1f, -2.6f, 0.05f, 0.8f, 1f, Color.rgb(20, 14, 12))
        g.box(vp, -3.4f, -0.45f, -2.6f, 0.3f, 0.12f, 2f, beam)
        val t = SystemClock.elapsedRealtime() % 100000 / 130f
        for (i in 0..4) {
            val h = 0.3f + 0.12f * sin(t + i * 2f)
            g.draw(vp, g.model(-3.44f, -1.35f + h / 2, -2.95f + i * 0.17f, 0.13f, h, 90f), g.white, 1f, 0.45f + i % 2 * 0.3f, 0.05f)
        }

        val sofa = Color.rgb(100, 75, 65)
        g.draw(vp, g.model(0f, -1.59f, -2.9f, 3.4f, 2f, 0f, -90f), g.white, 0.35f, 0.12f, 0.1f)
        g.box(vp, 0.3f, -1.3f, -3.7f, 2.6f, 0.4f, 0.8f, sofa)
        g.box(vp, 0.3f, -0.9f, -4.05f, 2.6f, 0.6f, 0.2f, sofa)
        for (x in listOf(-1.1f, 1.7f)) g.box(vp, x, -1.1f, -3.7f, 0.25f, 0.7f, 0.8f, sofa)
        g.box(vp, 0.2f, -1.25f, -2.7f, 1.2f, 0.12f, 0.6f, beam)
        for (x in listOf(-0.3f, 0.7f)) g.box(vp, x, -1.45f, -2.7f, 0.08f, 0.3f, 0.45f, beam)
        for (z in listOf(-3.8f, 1f)) {
            g.box(vp, 3.3f, -1.15f, z, 0.6f, 0.9f, 0.6f, beam)
            g.box(vp, 3.3f, -0.5f, z, 0.07f, 0.4f, 0.07f, beam)
            g.box(vp, 3.3f, -0.2f, z, 0.45f, 0.35f, 0.45f, Color.rgb(255, 205, 130))
        }
    }
}
