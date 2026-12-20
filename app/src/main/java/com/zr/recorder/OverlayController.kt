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
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.min

/** Overlay: panel 2x2 (START / FPS / AUDIO / BITRATE) dan bubble status IDLE/REC. */
class OverlayController(
    private val ctx: Context,
    private val prefs: Prefs,
    private val listener: Listener
) {
    interface Listener {
        fun onStartClicked()
        fun onQuitClicked()
    }

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private val OV = 0xEB1C1D1C.toInt()
    private val BTN = 0xFF363836.toInt()
    private val BTN_TEXT = 0xFFF2F2F2.toInt()
    private val STOP_RED = 0xFFE5483A.toInt()
    private val LIGHT = 0xFFF2EFE8.toInt()

    private val fpsOpts = listOf(60, 90, 120, 30)
    private val audioLabels = listOf("MUTE", "MIC", "INTERNAL", "MIC+INT")
    private val brOpts = listOf(0, 8, 16, 24)

    private var panel: View? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var bubble: View? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var countdown: View? = null
    private var startBtn: TextView? = null
    private var fpsBtn: TextView? = null
    private var audioBtn: TextView? = null
    private var brBtn: TextView? = null
    private var status: TextView? = null
    private var blinker: ObjectAnimator? = null

    private var recording = false
    private var panelOpen = true
    private var timerSec = 0
    private var panelX = -1; private var panelY = -1
    private var bubbleX = -1; private var bubbleY = -1

    private val screenW get() = ctx.resources.displayMetrics.widthPixels

    private fun params(w: Int, h: Int, touchable: Boolean = true): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
    }

    private fun makeDraggable(handle: View, target: View, p: WindowManager.LayoutParams, onClick: (() -> Unit)?) {
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        val slop = ctx.dp(6)
        handle.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = p.x; oy = p.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - sx; val dy = e.rawY - sy
                    if (abs(dx) > slop || abs(dy) > slop) moved = true
                    if (moved) {
                        p.x = ox + dx.toInt(); p.y = oy + dy.toInt()
                        try { wm.updateViewLayout(target, p) } catch (_: Exception) {}
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) onClick?.invoke()
            }
            true
        }
    }

    private fun button(text: String, bg: Int, fg: Int, onClick: () -> Unit): TextView = TextView(ctx).apply {
        this.text = text
        gravity = Gravity.CENTER
        textSize = 13f
        maxLines = 1
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(fg)
        background = shape(ctx, bg, 12f)
        setOnClickListener { onClick() }
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }
            false
        }
    }

    // ---------------- tampil / sembunyi ----------------

    fun showAll() {
        addBubble()
        if (panelOpen) addPanel()
        applyState()
    }

    fun hideAll() {
        removePanel()
        removeBubble()
    }

    fun setRecording(on: Boolean) {
        recording = on
        if (!on) timerSec = 0
        applyState()
    }

    fun setTimer(sec: Int) {
        timerSec = sec
        applyState()
    }

    private fun applyState() {
        startBtn?.apply {
            if (recording) {
                text = "STOP  %02d:%02d".format(timerSec / 60, timerSec % 60)
                setTextColor(0xFFFFFFFF.toInt())
                background = shape(ctx, STOP_RED, 12f)
            } else {
                text = "START"
                setTextColor(Zr.INK)
                background = shape(ctx, Zr.MINT, 12f)
            }
        }
        fpsBtn?.text = "${prefs.fps} FPS"
        audioBtn?.text = "AUDIO: ${audioLabels[prefs.audio.coerceIn(0, 3)]}"
        brBtn?.text = "BITRATE: " + if (prefs.bitrate == 0) "AUTO" else "${prefs.bitrate}M"
        val a = if (recording) 0.4f else 1f
        fpsBtn?.alpha = a; audioBtn?.alpha = a; brBtn?.alpha = a
        status?.apply {
            text = if (recording) "REC" else "IDLE"
            setTextColor(if (recording) Zr.REC else 0xFFB9B7B0.toInt())
        }
        blinker?.cancel(); blinker = null
        status?.alpha = 1f
        if (recording && status != null) {
            blinker = ObjectAnimator.ofFloat(status, "alpha", 1f, 0.3f).apply {
                duration = 700; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE; start()
            }
        }
    }

    // ---------------- panel ----------------

    private fun addPanel() {
        if (panel != null) return
        val c = ctx
        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(c, OV, 22f)
            setPadding(c.dp(10), c.dp(4), c.dp(10), c.dp(10))
        }
        val width = min(c.dp(310), screenW - c.dp(24))
        val p = params(width, WindowManager.LayoutParams.WRAP_CONTENT)
        if (panelX < 0) { panelX = (screenW - width) / 2; panelY = c.dp(90) }
        p.x = panelX; p.y = panelY

        val header = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(c.dp(6), 0, 0, 0)
        }
        header.addView(sans(c, "ZR", 15f, LIGHT, true))
        header.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        header.addView(IconView(c, IconView.CLOSE, 0xFFCFCFCF.toInt()).apply {
            setOnClickListener { listener.onQuitClicked() }
        }, LinearLayout.LayoutParams(c.dp(44), c.dp(40)))
        root.addView(header)

        startBtn = button("START", Zr.MINT, Zr.INK) { listener.onStartClicked() }
        fpsBtn = button("", BTN, BTN_TEXT) {
            if (!recording) { prefs.fps = fpsOpts[(fpsOpts.indexOf(prefs.fps) + 1) % fpsOpts.size]; applyState() }
        }
        audioBtn = button("", BTN, BTN_TEXT) {
            if (!recording) { prefs.audio = (prefs.audio + 1) % 4; applyState() }
        }
        brBtn = button("", BTN, BTN_TEXT) {
            if (!recording) { prefs.bitrate = brOpts[(brOpts.indexOf(prefs.bitrate) + 1) % brOpts.size]; applyState() }
        }
        fun row(a: View, b: View) {
            val r = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
            val lp = { LinearLayout.LayoutParams(0, c.dp(46), 1f).apply { setMargins(c.dp(4), c.dp(4), c.dp(4), c.dp(4)) } }
            r.addView(a, lp()); r.addView(b, lp())
            root.addView(r)
        }
        row(startBtn!!, fpsBtn!!)
        row(audioBtn!!, brBtn!!)

        makeDraggable(header, root, p, null)
        panel = root
        panelLp = p
        root.alpha = 0f
        root.translationY = -c.dpf(10f)
        try { wm.addView(root, p) } catch (_: Exception) { panel = null; return }
        root.animate().alpha(1f).translationY(0f).setDuration(200).start()
        applyState()
    }

    private fun removePanel() {
        val v = panel ?: return
        panelLp?.let { panelX = it.x; panelY = it.y }
        try { wm.removeView(v) } catch (_: Exception) {}
        panel = null
        startBtn = null; fpsBtn = null; audioBtn = null; brBtn = null
    }

    // ---------------- bubble ----------------

    private fun addBubble() {
        if (bubble != null) return
        val c = ctx
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = shape(c, OV, 18f)
            setPadding(c.dp(6), c.dp(6), c.dp(6), c.dp(5))
        }
        col.addView(ImageView(c).apply { setImageResource(R.drawable.ic_mascot) }, LinearLayout.LayoutParams(c.dp(48), c.dp(48)))
        val label = mono(c, "IDLE", 10f, 0xFFB9B7B0.toInt()).apply { setPadding(0, c.dp(2), 0, 0) }
        col.addView(label)
        status = label

        val p = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
        if (bubbleX < 0) { bubbleX = c.dp(4); bubbleY = c.dp(100) }
        p.x = bubbleX; p.y = bubbleY
        makeDraggable(col, col, p, {
            panelOpen = !panelOpen
            if (panelOpen) addPanel() else removePanel()
        })
        bubble = col
        bubbleLp = p
        try { wm.addView(col, p) } catch (_: Exception) { bubble = null }
    }

    private fun removeBubble() {
        blinker?.cancel(); blinker = null
        val v = bubble ?: return
        bubbleLp?.let { bubbleX = it.x; bubbleY = it.y }
        try { wm.removeView(v) } catch (_: Exception) {}
        bubble = null
        status = null
    }

    // ---------------- countdown ----------------

    fun showCountdown(from: Int, done: () -> Unit) {
        val c = ctx
        val tv = mono(c, from.toString(), 64f, LIGHT).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(OV) }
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
        hideAll()
        countdown?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        countdown = null
    }
}
