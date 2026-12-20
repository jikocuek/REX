package com.zr.recorder

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.min

object Zr {
    val BG = 0xFF111110.toInt()
    val SURFACE = 0xFF1A1A18.toInt()
    val LINE = 0xFF2B2B28.toInt()
    val TEXT = 0xFFF2EFE8.toInt()
    val MUTED = 0xFF8D8B83.toInt()
    val ACCENT = 0xFFFF4A2B.toInt()
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density

fun shape(ctx: Context, fill: Int, radiusDp: Float, strokeColor: Int = 0, strokeDp: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        setColor(fill)
        cornerRadius = ctx.dpf(radiusDp)
        if (strokeDp > 0) setStroke(ctx.dp(strokeDp), strokeColor)
    }

fun mono(ctx: Context, text: String, sp: Float, color: Int): TextView = TextView(ctx).apply {
    this.text = text
    textSize = sp
    setTextColor(color)
    typeface = Typeface.MONOSPACE
    letterSpacing = 0.08f
}

fun sans(ctx: Context, text: String, sp: Float, color: Int, bold: Boolean = false): TextView = TextView(ctx).apply {
    this.text = text
    textSize = sp
    setTextColor(color)
    typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD)
               else Typeface.create("sans-serif-medium", Typeface.NORMAL)
}

/** Kontrol segmen: satu baris pilihan, satu aktif. */
class Segmented(
    ctx: Context,
    private val labels: List<String>,
    start: Int,
    private val onSelect: (Int) -> Unit
) : LinearLayout(ctx) {

    var index = start
        private set
    private val cells = ArrayList<TextView>()

    init {
        orientation = HORIZONTAL
        background = shape(ctx, Zr.SURFACE, 12f, Zr.LINE, 1)
        val pad = context.dp(3)
        setPadding(pad, pad, pad, pad)
        labels.forEachIndexed { i, label ->
            val tv = TextView(ctx).apply {
                text = label
                gravity = Gravity.CENTER
                textSize = 13f
                maxLines = 1
                setPadding(0, context.dp(10), 0, context.dp(10))
                setOnClickListener {
                    if (index != i) {
                        index = i
                        refresh()
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSelect(i)
                    }
                }
            }
            cells.add(tv)
            addView(tv, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        refresh()
    }

    private fun refresh() {
        cells.forEachIndexed { i, tv ->
            val sel = i == index
            tv.background = if (sel) shape(context, Zr.TEXT, 9f) else null
            tv.setTextColor(if (sel) Zr.BG else Zr.MUTED)
            tv.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
    }
}

class IconView(ctx: Context, private val kind: Int, private val color: Int) : View(ctx) {
    companion object {
        const val CLOSE = 0
        const val STOP = 1
    }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2
        val cy = h / 2
        val r = min(w, h) * 0.2f
        p.color = color
        if (kind == CLOSE) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = context.dpf(2f)
            p.strokeCap = Paint.Cap.ROUND
            c.drawLine(cx - r, cy - r, cx + r, cy + r, p)
            c.drawLine(cx - r, cy + r, cx + r, cy - r, p)
        } else {
            p.style = Paint.Style.FILL
            c.drawRoundRect(RectF(cx - r, cy - r, cx + r, cy + r), context.dpf(3f), context.dpf(3f), p)
        }
    }
}

/** Logo ZR: huruf Z digambar dengan garis, titik merah = tanda rekam. */
class LogoView(ctx: Context) : View(ctx) {
    var drawProgress = 1f
        set(v) { field = v; invalidate() }
    var dotProgress = 1f
        set(v) { field = v; invalidate() }
    var ringProgress = -1f
        set(v) { field = v; invalidate() }

    private val zPath = Path().apply {
        moveTo(10f, 18f); lineTo(42f, 18f); lineTo(10f, 46f); lineTo(42f, 46f)
    }
    private val measure = PathMeasure(zPath, false)
    private val len = measure.length
    private val seg = Path()

    private val zPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Zr.TEXT
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Zr.ACCENT }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        color = Zr.ACCENT
    }

    override fun onDraw(canvas: Canvas) {
        val s = min(width, height) / 64f
        canvas.save()
        canvas.translate((width - 64f * s) / 2f, (height - 64f * s) / 2f)
        canvas.scale(s, s)
        if (drawProgress > 0f) {
            seg.reset()
            measure.getSegment(0f, len * drawProgress.coerceAtMost(1f), seg, true)
            canvas.drawPath(seg, zPaint)
        }
        if (dotProgress > 0f) canvas.drawCircle(52f, 46f, 5.5f * dotProgress, dotPaint)
        if (ringProgress in 0f..1f) {
            ringPaint.alpha = ((1f - ringProgress) * 200).toInt()
            canvas.drawCircle(52f, 46f, 5.5f + 16f * ringProgress, ringPaint)
        }
        canvas.restore()
    }
}
