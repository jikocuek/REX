package com.zr.recorder

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animasi pembuka: maskot muncul membal di dalam piringan, tiga cincin menyebar,
 * busur progres mengelilingi, kilau anime, lalu logo ZR + titik REC berkedip.
 * Semua digambar di Canvas, tanpa gambar bitmap. t = 0..1.
 */
class LoaderView(ctx: Context) : View(ctx) {

    var t = 0f
        set(v) { field = v; invalidate() }

    private val d = resources.displayMetrics.density
    private val mascot = ContextCompat.getDrawable(ctx, R.drawable.ic_mascot)!!.mutate()

    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Zr.ACCENT }
    private val discRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Zr.ACCENT_D; style = Paint.Style.STROKE; strokeWidth = 3f * d
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f * d }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f * d; color = Zr.LINE
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3.5f * d; strokeCap = Paint.Cap.ROUND; color = Zr.ACCENT
    }
    private val spark = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val word = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Zr.TEXT; textSize = 46f * d; typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Zr.MUTED; textSize = 11f * d; typeface = Typeface.MONOSPACE; letterSpacing = 0.34f
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Zr.REC }

    private val base = 74f * d
    private val clip = Path()
    private val star = Path()
    private val box = RectF()

    private fun clamp01(x: Float) = x.coerceIn(0f, 1f)
    private fun easeOut(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)
    private fun smooth(x: Float) = x * x * (3f - 2f * x)
    private fun overshoot(x: Float): Float {
        val s = 1.9f
        val u = x - 1f
        return u * u * ((s + 1f) * u + s) + 1f
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val cx = w / 2f
        val cy = h * 0.4f
        glow.shader = RadialGradient(cx, cy, base * 3f, 0x266BF0A6, 0x006BF0A6, Shader.TileMode.CLAMP)
        clip.reset()
        clip.addCircle(0f, 0f, base, Path.Direction.CW)
        box.set(-base * 1.3f, -base * 1.3f, base * 1.3f, base * 1.3f)
    }

    private fun drawSpark(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        if (r <= 0.5f) return
        star.reset()
        star.moveTo(0f, -r)
        star.quadTo(0f, 0f, r, 0f)
        star.quadTo(0f, 0f, 0f, r)
        star.quadTo(0f, 0f, -r, 0f)
        star.quadTo(0f, 0f, 0f, -r)
        star.close()
        spark.color = color
        c.save()
        c.translate(x, y)
        c.drawPath(star, spark)
        c.restore()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h * 0.4f
        c.drawColor(Zr.BG)

        glow.alpha = (clamp01(t / 0.3f) * 255).toInt()
        c.drawCircle(cx, cy, base * 3f, glow)

        // cincin menyebar
        for (i in 0..2) {
            val p = clamp01((t - 0.1f - i * 0.12f) / 0.5f)
            if (p > 0f && p < 1f) {
                ring.color = Zr.ACCENT
                ring.alpha = ((1f - p) * 150).toInt()
                c.drawCircle(cx, cy, base * (1f + 1.5f * easeOut(p)), ring)
            }
        }

        // jalur + busur progres
        val rr = base * 1.2f
        track.alpha = (clamp01((t - 0.05f) / 0.2f) * 255).toInt()
        c.drawCircle(cx, cy, rr, track)
        val prog = smooth(clamp01((t - 0.08f) / 0.84f))
        if (prog > 0f) {
            box.set(cx - rr, cy - rr, cx + rr, cy + rr)
            c.drawArc(box, -90f, 360f * prog, false, arc)
            val a = (-90.0 + 360.0 * prog) * PI / 180.0
            spark.color = Zr.ACCENT
            c.drawCircle(cx + rr * cos(a).toFloat(), cy + rr * sin(a).toFloat(), 4.5f * d, spark)
        }

        // maskot
        val k = overshoot(clamp01(t / 0.42f))
        val bob = if (t > 0.5f) -3f * d * sin((t - 0.5f) * 15f) else 0f
        val fade = clamp01(t / 0.14f)
        c.save()
        c.translate(cx, cy + bob)
        c.scale(k, k)
        c.rotate((1f - k) * -18f)
        c.drawCircle(0f, 0f, base, disc)
        c.save()
        c.clipPath(clip)
        mascot.setBounds((-base).toInt(), (-base).toInt(), base.toInt(), base.toInt())
        mascot.alpha = (fade * 255).toInt()
        mascot.draw(c)
        c.restore()
        c.drawCircle(0f, 0f, base - 1.5f * d, discRim)
        c.restore()

        // kilau anime
        val sx = floatArrayOf(-1.55f, 1.6f, -1.35f, 1.4f)
        val sy = floatArrayOf(-0.85f, -0.45f, 0.95f, 1.0f)
        val ss = floatArrayOf(11f, 8f, 7f, 12f)
        for (i in 0..3) {
            val p = clamp01((t - 0.3f - i * 0.07f) / 0.34f)
            if (p > 0f && p < 1f) {
                val life = sin(p * PI.toFloat())
                drawSpark(c, cx + sx[i] * base, cy + sy[i] * base, ss[i] * d * life,
                    if (i % 2 == 0) Zr.ACCENT else Zr.TEXT)
            }
        }

        // wordmark ZR + titik REC
        val tp = clamp01((t - 0.48f) / 0.26f)
        if (tp > 0f) {
            val letters = "ZR"
            val gap = 3f * d
            val dotR = 5.5f * d
            var total = dotR * 2f + 10f * d
            for (ch in letters) total += word.measureText(ch.toString()) + gap
            var x = cx - total / 2f
            val baseY = cy + base * 1.2f + 74f * d
            for ((i, ch) in letters.withIndex()) {
                val lp = clamp01((tp * 1.6f) - i * 0.4f)
                word.alpha = (lp * 255).toInt()
                c.drawText(ch.toString(), x, baseY + (1f - easeOut(lp)) * 18f * d, word)
                x += word.measureText(ch.toString()) + gap
            }
            val dp = clamp01((t - 0.68f) / 0.12f)
            val blink = if (t > 0.8f) 0.55f + 0.45f * sin((t - 0.8f) * 70f) else 1f
            dot.alpha = (clamp01(dp * blink) * 255).toInt()
            c.drawCircle(x + 10f * d - gap + dotR, baseY - 8f * d, dotR * overshoot(dp), dot)
        }
        val sp = clamp01((t - 0.62f) / 0.22f)
        if (sp > 0f) {
            val s = "SCREEN RECORDER"
            sub.alpha = (sp * 255).toInt()
            val tw = sub.measureText(s)
            c.drawText(s, cx - tw / 2f, cy + base * 1.2f + 74f * d + 30f * d, sub)
        }
    }
}
