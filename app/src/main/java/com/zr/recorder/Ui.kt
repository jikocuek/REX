package com.zr.recorder

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Palet ZR: hitam kehijauan, satu aksen mint, merah hanya untuk tanda rekam. */
object Zr {
    val BG = 0xFF0B100D.toInt()
    val SURFACE = 0xFF131A16.toInt()
    val SURFACE2 = 0xFF1B251F.toInt()
    val LINE = 0xFF263129.toInt()
    val TEXT = 0xFFEAF2EC.toInt()
    val MUTED = 0xFF8A988F.toInt()
    val ACCENT = 0xFF6BF0A6.toInt()
    val ACCENT_D = 0xFF1FBF7A.toInt()
    val MINT = ACCENT
    val INK = 0xFF06140C.toInt()
    val REC = 0xFFFF4A2B.toInt()
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density

fun lp(w: Int, h: Int, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(w, h).apply { setMargins(l, t, r, b) }

fun shape(ctx: Context, fill: Int, radiusDp: Float, strokeColor: Int = 0, strokeDp: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        setColor(fill)
        cornerRadius = ctx.dpf(radiusDp)
        if (strokeDp > 0) setStroke(ctx.dp(strokeDp), strokeColor)
    }

fun circle(ctx: Context, fill: Int, strokeColor: Int = 0, strokeDp: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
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
    includeFontPadding = false
    typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD)
               else Typeface.create("sans-serif-medium", Typeface.NORMAL)
}

/** Efek tekan: mengecil sedikit lalu kembali. */
fun View.pressable(): View {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
        }
        false
    }
    return this
}

fun View.roundCorners(px: Float) {
    outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, px)
        }
    }
    clipToOutline = true
}

/** Avatar bulat: maskot anime di atas piringan mint. */
fun avatar(ctx: Context, sizeDp: Int, ring: Boolean = true): View {
    val f = FrameLayout(ctx)
    f.background = circle(ctx, Zr.ACCENT, Zr.ACCENT_D, if (ring) 2 else 0)
    val pad = if (ring) ctx.dp(2) else 0
    f.addView(
        ImageView(ctx).apply {
            setImageResource(R.drawable.ic_mascot)
            scaleType = ImageView.ScaleType.FIT_XY
        },
        FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            .apply { setMargins(pad, pad, pad, pad) }
    )
    f.roundCorners(ctx.dpf(sizeDp / 2f))
    return f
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
        background = shape(ctx, Zr.SURFACE, 16f, Zr.LINE, 1)
        val pad = context.dp(4)
        setPadding(pad, pad, pad, pad)
        labels.forEachIndexed { i, label ->
            val tv = TextView(ctx).apply {
                text = label
                gravity = Gravity.CENTER
                textSize = 13f
                maxLines = 1
                includeFontPadding = false
                setPadding(0, context.dp(12), 0, context.dp(12))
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
            tv.background = if (sel) shape(context, Zr.ACCENT, 12f) else null
            tv.setTextColor(if (sel) Zr.INK else Zr.MUTED)
            tv.typeface = Typeface.create(if (sel) "sans-serif" else "sans-serif-medium",
                if (sel) Typeface.BOLD else Typeface.NORMAL)
        }
    }
}

/** Ikon garis tunggal. Semua ikon digambar dengan stroke yang sama supaya konsisten. */
class GlyphView(ctx: Context, private val kind: Int, var color: Int = Zr.TEXT) : View(ctx) {
    companion object {
        const val GEAR = 0
        const val REC = 1
        const val PLAY = 2
        const val CLOSE = 3
        const val STOP = 4
        const val MIC = 5
        const val BOLT = 6
        const val BARS = 7
        const val BACK = 8
        const val VIDEO = 9
    }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(c: Canvas) {
        val s = min(width, height).toFloat()
        val cx = width / 2f
        val cy = height / 2f
        p.color = color
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.075f
        when (kind) {
            GEAR -> {
                c.drawCircle(cx, cy, s * .1f, p)
                c.drawCircle(cx, cy, s * .2f, p)
                for (k in 0 until 8) {
                    val a = Math.toRadians(k * 45.0)
                    val ca = cos(a).toFloat()
                    val sa = sin(a).toFloat()
                    c.drawLine(cx + ca * s * .2f, cy + sa * s * .2f, cx + ca * s * .29f, cy + sa * s * .29f, p)
                }
            }
            REC -> {
                c.drawCircle(cx, cy, s * .27f, p)
                p.style = Paint.Style.FILL
                p.color = Zr.REC
                c.drawCircle(cx, cy, s * .14f, p)
            }
            PLAY -> {
                p.style = Paint.Style.FILL
                val path = Path().apply {
                    moveTo(cx - .1f * s, cy - .18f * s)
                    lineTo(cx + .2f * s, cy)
                    lineTo(cx - .1f * s, cy + .18f * s)
                    close()
                }
                c.drawPath(path, p)
            }
            CLOSE -> {
                val r = s * .16f
                c.drawLine(cx - r, cy - r, cx + r, cy + r, p)
                c.drawLine(cx - r, cy + r, cx + r, cy - r, p)
            }
            STOP -> {
                p.style = Paint.Style.FILL
                c.drawRoundRect(RectF(cx - .15f * s, cy - .15f * s, cx + .15f * s, cy + .15f * s), s * .05f, s * .05f, p)
            }
            MIC -> {
                c.drawRoundRect(RectF(cx - .08f * s, cy - .26f * s, cx + .08f * s, cy + .06f * s), s * .08f, s * .08f, p)
                c.drawArc(RectF(cx - .17f * s, cy - .16f * s, cx + .17f * s, cy + .16f * s), 0f, 180f, false, p)
                c.drawLine(cx, cy + .16f * s, cx, cy + .26f * s, p)
            }
            BOLT -> {
                val path = Path().apply {
                    moveTo(cx + .05f * s, cy - .27f * s)
                    lineTo(cx - .13f * s, cy + .04f * s)
                    lineTo(cx, cy + .04f * s)
                    lineTo(cx - .05f * s, cy + .27f * s)
                    lineTo(cx + .13f * s, cy - .05f * s)
                    lineTo(cx, cy - .05f * s)
                    close()
                }
                c.drawPath(path, p)
            }
            BARS -> {
                val xs = floatArrayOf(-.18f, -.06f, .06f, .18f)
                val hs = floatArrayOf(.08f, .2f, .13f, .25f)
                for (i in xs.indices) c.drawLine(cx + xs[i] * s, cy - hs[i] * s, cx + xs[i] * s, cy + hs[i] * s, p)
            }
            BACK -> {
                val path = Path().apply {
                    moveTo(cx + .07f * s, cy - .17f * s)
                    lineTo(cx - .1f * s, cy)
                    lineTo(cx + .07f * s, cy + .17f * s)
                }
                c.drawPath(path, p)
            }
            VIDEO -> {
                c.drawRoundRect(RectF(cx - .26f * s, cy - .16f * s, cx + .06f * s, cy + .16f * s), s * .06f, s * .06f, p)
                val path = Path().apply {
                    moveTo(cx + .06f * s, cy - .04f * s)
                    lineTo(cx + .26f * s, cy - .14f * s)
                    lineTo(cx + .26f * s, cy + .14f * s)
                    lineTo(cx + .06f * s, cy + .04f * s)
                }
                c.drawPath(path, p)
            }
        }
    }
}
