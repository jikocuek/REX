package com.zr.recorder

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.min

/** Mengurus semua jendela overlay: panel menu, pill timer, dan countdown. */
class OverlayController(
    private val ctx: Context,
    private val prefs: Prefs,
    private val listener: Listener
) {
    interface Listener {
        fun onStartClicked()
        fun onStopClicked()
        fun onQuitClicked()
    }

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var panel: View? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var pill: View? = null
    private var pillLp: WindowManager.LayoutParams? = null
    private var timerView: TextView? = null
    private var blinker: ObjectAnimator? = null
    private var countdown: View? = null

    private var panelX = -1
    private var panelY = -1
    private var pillX = -1
    private var pillY = -1

    private val screenW get() = ctx.resources.displayMetrics.widthPixels

    private fun params(w: Int, h: Int, touchable: Boolean = true): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
    }

    private fun makeDraggable(handle: View, target: View, p: WindowManager.LayoutParams) {
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        handle.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = p.x; oy = p.y }
                MotionEvent.ACTION_MOVE -> {
                    p.x = ox + (e.rawX - sx).toInt()
                    p.y = oy + (e.rawY - sy).toInt()
                    try { wm.updateViewLayout(target, p) } catch (_: Exception) {}
                }
            }
            true
        }
    }

    // ---------------- PANEL ----------------

    fun showPanel() {
        if (panel != null) return
        val c = ctx
        val fpsOpts = listOf(30, 60, 90, 120)
        val brOpts = listOf(0, 8, 16, 24)
        val audioLabels = listOf("Mute", "Mic", "Internal", "Mic+Int")

        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(c, Zr.BG, 20f, Zr.LINE, 1)
            setPadding(c.dp(16), c.dp(10), c.dp(16), c.dp(16))
        }
        val width = min(c.dp(330), screenW - c.dp(24))
        val p = params(width, WindowManager.LayoutParams.WRAP_CONTENT)
        if (panelX < 0) { panelX = (screenW - width) / 2; panelY = c.dp(90) }
        p.x = panelX; p.y = panelY

        // Header (area geser)
        val header = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, c.dp(6))
        }
        header.addView(LogoView(c), LinearLayout.LayoutParams(c.dp(30), c.dp(30)))
        header.addView(sans(c, "ZR", 20f, Zr.TEXT, true),
            LinearLayout.LayoutParams(-2, -2).apply { marginStart = c.dp(10) })
        header.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        header.addView(mono(c, "SIAP", 11f, Zr.MUTED))
        val close = IconView(c, IconView.CLOSE, Zr.MUTED).apply {
            setOnClickListener { listener.onQuitClicked() }
        }
        header.addView(close, LinearLayout.LayoutParams(c.dp(40), c.dp(40)).apply {
            marginStart = c.dp(4); marginEnd = -c.dp(8)
        })
        root.addView(header)
        root.addView(View(c).apply { setBackgroundColor(Zr.LINE) }, LinearLayout.LayoutParams(-1, c.dp(1)))

        val summary = mono(c, "", 11f, Zr.MUTED)
        fun refreshSummary() {
            val a = audioLabels[prefs.audio].uppercase()
            val b = if (prefs.bitrate == 0) "AUTO" else "${prefs.bitrate} MBPS"
            summary.text = "${prefs.fps} FPS · $a · $b"
        }

        fun section(title: String, seg: View) {
            root.addView(mono(c, title, 11f, Zr.MUTED),
                LinearLayout.LayoutParams(-2, -2).apply { topMargin = c.dp(16); bottomMargin = c.dp(8) })
            root.addView(seg, LinearLayout.LayoutParams(-1, -2))
        }

        section("FPS", Segmented(c, fpsOpts.map { it.toString() },
            fpsOpts.indexOf(prefs.fps).coerceAtLeast(1)) { prefs.fps = fpsOpts[it]; refreshSummary() })
        section("AUDIO", Segmented(c, audioLabels, prefs.audio) { prefs.audio = it; refreshSummary() })
        section("BITRATE", Segmented(c, brOpts.map { if (it == 0) "Auto" else "${it}M" },
            brOpts.indexOf(prefs.bitrate).coerceAtLeast(0)) { prefs.bitrate = brOpts[it]; refreshSummary() })
        refreshSummary()

        root.addView(summary, LinearLayout.LayoutParams(-2, -2).apply { topMargin = c.dp(16) })

        val start = TextView(c).apply {
            text = "MULAI REKAM"
            gravity = Gravity.CENTER
            textSize = 15f
            letterSpacing = 0.06f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(Zr.BG)
            background = shape(c, Zr.ACCENT, 14f)
            setOnClickListener { listener.onStartClicked() }
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(80).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                }
                false
            }
        }
        root.addView(start, LinearLayout.LayoutParams(-1, c.dp(54)).apply { topMargin = c.dp(12) })

        makeDraggable(header, root, p)
        panel = root
        panelLp = p
        root.alpha = 0f
        root.translationY = -c.dpf(12f)
        try { wm.addView(root, p) } catch (_: Exception) { panel = null; return }
        root.animate().alpha(1f).translationY(0f).setDuration(200).start()
    }

    fun hidePanel() {
        val v = panel ?: return
        panelLp?.let { panelX = it.x; panelY = it.y }
        try { wm.removeView(v) } catch (_: Exception) {}
        panel = null
    }

    // ---------------- PILL ----------------

    fun showPill() {
        if (pill != null) return
        val c = ctx
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = shape(c, Zr.BG, 24f, Zr.LINE, 1)
            setPadding(c.dp(16), c.dp(2), c.dp(4), c.dp(2))
        }
        val dot = View(c).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Zr.ACCENT)
            }
        }
        row.addView(dot, LinearLayout.LayoutParams(c.dp(9), c.dp(9)))
        val timer = mono(c, "00:00", 15f, Zr.TEXT).apply { setPadding(c.dp(10), 0, c.dp(8), 0) }
        row.addView(timer)
        val stop = IconView(c, IconView.STOP, Zr.ACCENT).apply {
            setOnClickListener { listener.onStopClicked() }
        }
        row.addView(stop, LinearLayout.LayoutParams(c.dp(44), c.dp(44)))

        val p = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
        if (pillX < 0) { pillX = screenW / 2 - c.dp(70); pillY = c.dp(60) }
        p.x = pillX; p.y = pillY
        makeDraggable(row, row, p)

        timerView = timer
        blinker = ObjectAnimator.ofFloat(dot, "alpha", 1f, 0.25f).apply {
            duration = 700
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
        pill = row
        pillLp = p
        try { wm.addView(row, p) } catch (_: Exception) { pill = null }
    }

    fun setTimer(sec: Int) {
        timerView?.text = "%02d:%02d".format(sec / 60, sec % 60)
    }

    fun hidePill() {
        blinker?.cancel(); blinker = null
        val v = pill ?: return
        pillLp?.let { pillX = it.x; pillY = it.y }
        try { wm.removeView(v) } catch (_: Exception) {}
        pill = null
        timerView = null
    }

    // ---------------- COUNTDOWN ----------------

    fun showCountdown(from: Int, done: () -> Unit) {
        val c = ctx
        val tv = mono(c, from.toString(), 64f, Zr.TEXT).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Zr.BG)
                setStroke(c.dp(1), Zr.LINE)
            }
        }
        val size = c.dp(140)
        val p = params(size, size, false).apply { gravity = Gravity.CENTER }
        countdown = tv
        try { wm.addView(tv, p) } catch (_: Exception) { done(); return }
        tick(tv, from, done)
    }

    private fun tick(tv: TextView, n: Int, done: () -> Unit) {
        if (countdown !== tv) return
        if (n == 0) {
            try { wm.removeView(tv) } catch (_: Exception) {}
            countdown = null
            done()
            return
        }
        tv.text = n.toString()
        tv.scaleX = 0.6f; tv.scaleY = 0.6f; tv.alpha = 0f
        tv.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260).start()
        handler.postDelayed({ tick(tv, n - 1, done) }, 900)
    }

    fun destroy() {
        handler.removeCallbacksAndMessages(null)
        hidePanel()
        hidePill()
        countdown?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        countdown = null
    }
}
