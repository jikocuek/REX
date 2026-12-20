package com.zr.recorder

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.min

/**
 * Overlay: bubble maskot + panel kontrol.
 * Saat merekam, bubble dan panel DICOPOT dari layar, jadi tidak pernah masuk ke video.
 * Berhenti lewat notifikasi, tile Quick Settings, atau goyang HP.
 */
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

    private val PANEL_BG = 0xF2101712.toInt()
    private val fpsOpts = listOf(60, 90, 120, 30)
    private val audioLabels = listOf("Mute", "Mic", "Internal", "Mic+Int")
    private val brOpts = listOf(0, 8, 16, 24)

    private var panel: View? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var bubble: View? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var countdown: View? = null
    private var fpsVal: TextView? = null
    private var audioVal: TextView? = null
    private var brVal: TextView? = null
    private var breathe: ValueAnimator? = null

    private var recording = false
    private var panelOpen = true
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

    private fun makeDraggable(
        handle: View, target: View, p: WindowManager.LayoutParams,
        onClick: (() -> Unit)?, onRelease: (() -> Unit)? = null
    ) {
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        val slop = ctx.dp(6)
        handle.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = p.x; oy = p.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - sx; val dy = e.rawY - sy
                    if (abs(dx) > slop || abs(dy) > slop) moved = true
                    if (moved) {
                        p.x = ox + dx.toInt(); p.y = maxOf(0, oy + dy.toInt())
                        try { wm.updateViewLayout(target, p) } catch (_: Exception) {}
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) onClick?.invoke() else onRelease?.invoke()
            }
            true
        }
    }

    // ---------------- tampil / sembunyi ----------------

    fun showAll() {
        if (recording) return
        addBubble()
        if (panelOpen) addPanel()
        applyState()
    }

    fun hideAll() {
        removePanel()
        removeBubble()
    }

    /** true = semua ikon ZR dicopot dari layar. false = hanya menandai, tampil lewat showAll(). */
    fun setRecording(on: Boolean) {
        recording = on
        if (on) hideAll()
    }

    private fun applyState() {
        fpsVal?.text = "${prefs.fps}"
        audioVal?.text = audioLabels[prefs.audio.coerceIn(0, 3)]
        brVal?.text = if (prefs.bitrate == 0) "Auto" else "${prefs.bitrate}M"
    }

    // ---------------- panel ----------------

    private fun tile(glyph: Int, label: String, onClick: () -> Unit): Pair<View, TextView> {
        val c = ctx
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = shape(c, Zr.SURFACE2, 18f, Zr.LINE, 1)
            setPadding(c.dp(4), c.dp(12), c.dp(4), c.dp(10))
            setOnClickListener { onClick() }
        }
        col.pressable()
        col.addView(GlyphView(c, glyph, Zr.ACCENT), LinearLayout.LayoutParams(c.dp(24), c.dp(24)))
        val value = sans(c, "", 15f, Zr.TEXT, true).apply { gravity = Gravity.CENTER; maxLines = 1 }
        col.addView(value, lp(-2, -2, 0, c.dp(6), 0, 0))
        col.addView(mono(c, label, 9f, Zr.MUTED).apply { letterSpacing = 0.14f; gravity = Gravity.CENTER },
            lp(-2, -2, 0, c.dp(3), 0, 0))
        return Pair(col, value)
    }

    private fun addPanel() {
        if (panel != null) return
        val c = ctx
        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(c, PANEL_BG, 28f, Zr.LINE, 1)
            setPadding(c.dp(14), c.dp(12), c.dp(14), c.dp(14))
        }
        val width = min(c.dp(312), screenW - c.dp(24))
        val p = params(width, WindowManager.LayoutParams.WRAP_CONTENT)
        if (panelX < 0) { panelX = (screenW - width) / 2; panelY = c.dp(96) }
        p.x = panelX; p.y = panelY

        // header: maskot, nama, tutup (area ini juga untuk menggeser panel)
        val header = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(avatar(c, 38), LinearLayout.LayoutParams(c.dp(38), c.dp(38)))
        val names = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        names.addView(sans(c, "ZR Recorder", 15f, Zr.TEXT, true))
        names.addView(sans(c, "Siap merekam", 12f, Zr.MUTED), lp(-2, -2, 0, c.dp(3), 0, 0))
        header.addView(names, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = c.dp(10) })
        val close = FrameLayout(c).apply {
            background = circle(c, Zr.SURFACE2)
            setOnClickListener { listener.onQuitClicked() }
        }
        close.addView(GlyphView(c, GlyphView.CLOSE, Zr.MUTED), FrameLayout.LayoutParams(c.dp(36), c.dp(36)))
        close.pressable()
        header.addView(close, LinearLayout.LayoutParams(c.dp(36), c.dp(36)))
        root.addView(header)

        // tombol utama
        val start = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = shape(c, Zr.ACCENT, 26f)
            setOnClickListener { listener.onStartClicked() }
        }
        start.pressable()
        start.addView(GlyphView(c, GlyphView.REC, Zr.INK), LinearLayout.LayoutParams(c.dp(26), c.dp(26)))
        start.addView(sans(c, "Mulai Rekam", 16f, Zr.INK, true), lp(-2, -2, c.dp(8), 0, 0, 0))
        root.addView(start, lp(-1, c.dp(54), 0, c.dp(14), 0, 0))

        // pilihan cepat
        val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        val (fpsTile, fv) = tile(GlyphView.BOLT, "FPS") {
            prefs.fps = fpsOpts[(fpsOpts.indexOf(prefs.fps) + 1) % fpsOpts.size]; applyState()
        }
        val (audTile, av) = tile(GlyphView.MIC, "AUDIO") {
            prefs.audio = (prefs.audio + 1) % 4; applyState()
        }
        val (brTile, bv) = tile(GlyphView.BARS, "BITRATE") {
            prefs.bitrate = brOpts[(brOpts.indexOf(prefs.bitrate) + 1) % brOpts.size]; applyState()
        }
        fpsVal = fv; audioVal = av; brVal = bv
        val gap = c.dp(4)
        row.addView(fpsTile, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, gap, 0) })
        row.addView(audTile, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(gap, 0, gap, 0) })
        row.addView(brTile, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(gap, 0, 0, 0) })
        root.addView(row, lp(-1, -2, 0, c.dp(10), 0, 0))

        makeDraggable(header, root, p, null)
        panel = root
        panelLp = p
        root.alpha = 0f
        root.scaleX = 0.94f; root.scaleY = 0.94f
        root.pivotY = 0f
        try { wm.addView(root, p) } catch (_: Exception) { panel = null; return }
        root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220)
            .setInterpolator(OvershootInterpolator(1.2f)).start()
        applyState()
    }

    private fun removePanel() {
        val v = panel ?: return
        panelLp?.let { panelX = it.x; panelY = it.y }
        try { wm.removeView(v) } catch (_: Exception) {}
        panel = null
        fpsVal = null; audioVal = null; brVal = null
    }

    // ---------------- bubble ----------------

    private fun addBubble() {
        if (bubble != null) return
        val c = ctx
        val size = c.dp(56)
        val root = FrameLayout(c)
        val face = avatar(c, 56)
        root.addView(face, FrameLayout.LayoutParams(size, size))
        // titik status: hijau = siap
        root.addView(
            View(c).apply { background = circle(c, Zr.ACCENT_D, Zr.BG, 2) },
            FrameLayout.LayoutParams(c.dp(15), c.dp(15), Gravity.BOTTOM or Gravity.END)
        )

        val p = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
        if (bubbleX < 0) { bubbleX = c.dp(6); bubbleY = c.dp(120) }
        p.x = bubbleX; p.y = bubbleY
        makeDraggable(root, root, p, {
            panelOpen = !panelOpen
            if (panelOpen) addPanel() else removePanel()
        }, { snapBubble(root, p, size) })
        bubble = root
        bubbleLp = p
        try { wm.addView(root, p) } catch (_: Exception) { bubble = null; return }

        breathe = ValueAnimator.ofFloat(1f, 1.05f).apply {
            duration = 1400
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { a ->
                val s = a.animatedValue as Float
                face.scaleX = s; face.scaleY = s
            }
            start()
        }
    }

    /** Setelah digeser, bubble menempel ke sisi layar terdekat. */
    private fun snapBubble(v: View, p: WindowManager.LayoutParams, size: Int) {
        val margin = ctx.dp(6)
        val target = if (p.x + size / 2 < screenW / 2) margin else screenW - size - margin
        ValueAnimator.ofInt(p.x, target).apply {
            duration = 220
            interpolator = OvershootInterpolator(0.9f)
            addUpdateListener { a ->
                p.x = a.animatedValue as Int
                try { wm.updateViewLayout(v, p) } catch (_: Exception) {}
            }
            start()
        }
    }

    private fun removeBubble() {
        breathe?.cancel(); breathe = null
        val v = bubble ?: return
        bubbleLp?.let { bubbleX = it.x; bubbleY = it.y }
        try { wm.removeView(v) } catch (_: Exception) {}
        bubble = null
    }

    // ---------------- countdown ----------------

    fun showCountdown(from: Int, done: () -> Unit) {
        val c = ctx
        val tv = TextView(c).apply {
            text = from.toString()
            textSize = 68f
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(Zr.ACCENT)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            background = circle(c, 0xE60B100D.toInt(), Zr.ACCENT, 3)
        }
        val size = c.dp(150)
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
            // jeda singkat supaya angka terakhir tidak ikut terekam
            handler.postDelayed({ done() }, 250)
            return
        }
        tv.text = n.toString()
        tv.scaleX = 0.6f; tv.scaleY = 0.6f; tv.alpha = 0f
        tv.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(300)
            .setInterpolator(OvershootInterpolator(1.6f)).start()
        handler.postDelayed({ tick(tv, n - 1, done) }, 900)
    }

    fun destroy() {
        handler.removeCallbacksAndMessages(null)
        hideAll()
        countdown?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        countdown = null
    }
}
