package com.nexora.xr

import android.os.SystemClock
import kotlin.math.*

class Panel(var yaw: Float, var pitch: Float, val w: Float, val h: Float, val main: Boolean)
class Button(val x: Float, val y: Float, val w: Float, val h: Float, val text: String, val action: () -> Unit)

class Menu(private val g: Gfx, private val recenter: () -> Unit) {
    private val panels = mutableListOf(Panel(0f, 0f, 2.4f, 1.5f, true))
    private var tab = 0
    private var size = 1f
    private var dist = 2.6f
    private var alpha = 0.7f
    var showPoints = true
        private set
    private var hover = ""
    private var since = 0L
    private var done = false
    private var grabbed: Panel? = null
    private var grabTime = 0L

    private fun buttons(p: Panel): List<Button> {
        if (!p.main) return listOf(Button(0.33f, 0.33f, 0.2f, 0.2f, "X") { panels.remove(p) })
        val list = mutableListOf<Button>()
        listOf("INICIO", "JUEGOS", "APPS", "AJUSTES").forEachIndexed { i, name ->
            list.add(Button(-0.87f + i * 0.58f, 0.55f, 0.54f, 0.24f, name) { tab = i })
        }
        fun add(i: Int, text: String, action: () -> Unit) {
            list.add(Button(if (i % 2 == 0) -0.55f else 0.55f, 0.2f - (i / 2) * 0.25f, 1f, 0.22f, text, action))
        }
        when (tab) {
            0 -> {
                add(0, "+ AGREGAR CUADRO") {
                    if (panels.size < 5) panels.add(Panel(if (panels.size % 2 == 0) -50f else 50f, (panels.size / 3) * 25f, 0.9f, 0.9f, false))
                }
                add(1, "CENTRAR VISTA", recenter)
            }
            1 -> add(0, "Juegos: pronto") {}
            2 -> add(0, "YouTube: pronto") {}
            else -> {
                add(0, "MENU MAS GRANDE") { size = min(1.5f, size + 0.1f) }
                add(1, "MENU MAS CHICO") { size = max(0.6f, size - 0.1f) }
                add(2, "ALEJAR") { dist = min(4f, dist + 0.3f) }
                add(3, "ACERCAR") { dist = max(1.5f, dist - 0.3f) }
                add(4, "MAS OSCURO") { alpha = min(0.95f, alpha + 0.1f) }
                add(5, "MAS CLARO") { alpha = max(0.3f, alpha - 0.1f) }
                add(6, if (showPoints) "OCULTAR PUNTOS" else "MOSTRAR PUNTOS") { showPoints = !showPoints }
                add(7, "CENTRAR VISTA", recenter)
            }
        }
        return list
    }

    private fun barY(p: Panel) = -p.h / 2 - 0.12f

    fun update(dx: Float, dy: Float, dz: Float, hand: Boolean, pinch: Boolean, clicked: Boolean) {
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        val now = SystemClock.elapsedRealtime()
        val held = grabbed
        if (held != null) {
            held.yaw = Math.toDegrees(atan2(-dx, -dz).toDouble()).toFloat()
            val pointer = asin((dy / len).coerceIn(-1f, 1f))
            held.pitch = Math.toDegrees((pointer - atan(barY(held) * size / dist)).toDouble()).toFloat().coerceIn(-60f, 60f)
            if ((hand && !pinch) || (!hand && now - grabTime > 3000)) { grabbed = null; done = true }
            return
        }
        var id = ""
        var action: (() -> Unit)? = null
        for (p in panels.asReversed()) {
            val a = Math.toRadians(p.yaw.toDouble()).toFloat()
            val b = Math.toRadians(p.pitch.toDouble()).toFloat()
            val x = dx * cos(a) - dz * sin(a)
            val z1 = dx * sin(a) + dz * cos(a)
            val y = dy * cos(b) + z1 * sin(b)
            val z = -dy * sin(b) + z1 * cos(b)
            if (z >= 0f) continue
            val u = x * (dist / -z) / size
            val v = y * (dist / -z) / size
            if (abs(u) < 0.5f && abs(v - barY(p)) < 0.1f) {
                id = "barra${panels.indexOf(p)}"
                action = { grabbed = p; grabTime = now }
            }
            for (btn in buttons(p)) if (abs(u - btn.x) < btn.w / 2 && abs(v - btn.y) < btn.h / 2) {
                id = btn.text + panels.indexOf(p)
                action = btn.action
            }
            if (action != null) break
        }
        if (id != hover) { hover = id; since = now; done = false }
        if (action != null && (clicked || (!hand && !done && now - since > 1500))) {
            done = true
            action.invoke()
        }
    }

    fun draw(vp: FloatArray) {
        panels.forEachIndexed { n, p ->
            fun part(x: Float, y: Float, w: Float, h: Float, tex: Int, c: Float, a: Float) {
                val m = g.model(0f, 0f, 0f, 1f, 1f, p.yaw, p.pitch)
                android.opengl.Matrix.translateM(m, 0, x * size, y * size, -dist)
                android.opengl.Matrix.scaleM(m, 0, w * size, h * size, 1f)
                g.draw(vp, m, tex, c, c, c, a)
            }
            part(0f, 0f, p.w, p.h, g.white, 0f, if (p.main) alpha else 0.25f)
            part(0f, barY(p), 1f, 0.06f, g.white, if (hover == "barra$n") 0.45f else 0f, 1f)
            if (!p.main) part(0f, 0f, p.w, 0.2f, g.label("Cuadro $n", p.w, 0.2f), 1f, 1f)
            for (b in buttons(p)) {
                val on = hover == b.text + n
                part(b.x, b.y, b.w - 0.03f, b.h - 0.03f, g.white, 1f, if (on) 0.35f else 0.12f)
                part(b.x, b.y, b.w, b.h, g.label(b.text, b.w, b.h), 1f, 1f)
            }
        }
    }
}
