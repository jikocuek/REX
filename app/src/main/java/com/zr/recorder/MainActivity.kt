package com.zr.recorder

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private var home: View? = null
    private var loaderDone = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this).apply { setBackgroundColor(Zr.BG) }
        setContentView(root)
        if (savedInstanceState == null) playLoader() else {
            loaderDone = true
            buildHome(false)
        }
    }

    override fun onResume() {
        super.onResume()
        if (loaderDone) buildHome(false)
    }

    // ---------- Loading ----------

    private fun clamp01(x: Float) = x.coerceIn(0f, 1f)
    private fun easeOut(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)
    private fun smooth(x: Float) = x * x * (3f - 2f * x)
    private fun overshoot(x: Float): Float {
        val s = 1.70158f
        val t = x - 1f
        return t * t * ((s + 1f) * t + s) + 1f
    }

    private fun playLoader() {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val logo = LogoView(this).apply {
            drawProgress = 0f; dotProgress = 0f; ringProgress = -1f
        }
        col.addView(logo, LinearLayout.LayoutParams(dp(128), dp(128)))

        val label = mono(this, "SCREEN RECORDER", 11f, Zr.MUTED).apply {
            alpha = 0f
            letterSpacing = 0.3f
        }
        col.addView(label, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(18) })

        val track = FrameLayout(this).apply { setBackgroundColor(Zr.LINE) }
        val fill = View(this).apply {
            setBackgroundColor(Zr.TEXT)
            pivotX = 0f
            scaleX = 0f
        }
        track.addView(fill, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        col.addView(track, LinearLayout.LayoutParams(dp(120), dp(2)).apply { topMargin = dp(30) })

        val loader = FrameLayout(this)
        loader.addView(col, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        root.addView(loader, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2600
            interpolator = LinearInterpolator()
            addUpdateListener { a ->
                val t = a.animatedValue as Float
                logo.drawProgress = easeOut(clamp01(t / 0.55f))
                logo.dotProgress = overshoot(clamp01((t - 0.5f) / 0.2f))
                logo.ringProgress = if (t > 0.68f) clamp01((t - 0.68f) / 0.32f) else -1f
                label.alpha = clamp01((t - 0.55f) / 0.25f)
                fill.scaleX = smooth(t)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    loaderDone = true
                    buildHome(true)
                    loader.animate().alpha(0f).setDuration(350).withEndAction {
                        root.removeView(loader)
                    }.start()
                }
            })
            start()
        }
    }

    // ---------- Home ----------

    private fun overlayOk() = Settings.canDrawOverlays(this)
    private fun micOk() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    private fun notifOk() = Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun buildHome(fade: Boolean) {
        home?.let { root.removeView(it) }

        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(28), dp(24), dp(16))
        }
        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Header
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(LogoView(this), LinearLayout.LayoutParams(dp(34), dp(34)))
        head.addView(sans(this, "ZR", 22f, Zr.TEXT, true), wrap().apply { marginStart = dp(10) })
        head.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        head.addView(mono(this, "V1.0", 11f, Zr.MUTED))
        content.addView(head)

        // Headline
        content.addView(sans(this, "Rekam layar\nsampai 120 FPS.", 34f, Zr.TEXT, true).apply {
            setLineSpacing(0f, 1.05f)
        }, wrap().apply { topMargin = dp(44) })
        content.addView(sans(this,
            "Panel melayang di atas aplikasi apa pun. Audio internal dan mic, bitrate sampai 24 Mbps, tanpa watermark.",
            15f, Zr.MUTED
        ), wrap().apply { topMargin = dp(14) })

        // Izin
        content.addView(mono(this, "IZIN", 11f, Zr.MUTED), wrap().apply { topMargin = dp(36); bottomMargin = dp(10) })
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(this@MainActivity, Zr.SURFACE, 16f, Zr.LINE, 1)
        }
        card.addView(permRow("Tampil di atas aplikasi", "Wajib untuk panel melayang", overlayOk()) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        card.addView(divider())
        card.addView(permRow("Mikrofon & audio internal", "Untuk suara mic dan suara sistem", micOk()) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        })
        card.addView(divider())
        card.addView(permRow("Notifikasi", "Tombol berhenti di bilah notifikasi", notifOk()) {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        })
        content.addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Tombol bawah
        val enabled = overlayOk()
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(20))
        }
        val btn = TextView(this).apply {
            text = if (enabled) "BUKA PANEL ZR" else "IZINKAN OVERLAY DULU"
            gravity = Gravity.CENTER
            textSize = 15f
            letterSpacing = 0.06f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            setTextColor(if (enabled) Zr.BG else Zr.MUTED)
            background = shape(this@MainActivity, if (enabled) Zr.ACCENT else Zr.SURFACE, 14f,
                if (enabled) Color.TRANSPARENT else Zr.LINE, if (enabled) 0 else 1)
            setOnClickListener {
                if (overlayOk()) openPanel()
                else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }
        bottom.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)))
        bottom.addView(mono(this, "HASIL: MOVIES/ZR", 10f, Zr.MUTED).apply { gravity = Gravity.CENTER },
            wrap().apply { topMargin = dp(12); gravity = Gravity.CENTER_HORIZONTAL })
        page.addView(bottom)

        home = page
        root.addView(page, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        if (fade) {
            page.alpha = 0f
            page.animate().alpha(1f).setDuration(350).start()
        }
    }

    private fun wrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    private fun divider() = View(this).apply { setBackgroundColor(Zr.LINE) }.also {
        it.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    }

    private fun permRow(title: String, desc: String, ok: Boolean, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            if (!ok) setOnClickListener { onClick() }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(sans(this, title, 15f, Zr.TEXT))
        col.addView(sans(this, desc, 12.5f, Zr.MUTED).apply { setPadding(0, dp(2), 0, 0) })
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val status = mono(this, if (ok) "AKTIF" else "IZINKAN", 11f, if (ok) Zr.MUTED else Zr.ACCENT).apply {
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = shape(this@MainActivity, Color.TRANSPARENT, 8f,
                if (ok) Zr.LINE else Zr.ACCENT, 1)
        }
        row.addView(status, wrap().apply { marginStart = dp(12) })
        return row
    }

    private fun openPanel() {
        ContextCompat.startForegroundService(
            this,
            Intent(this, RecorderService::class.java).setAction(RecorderService.ACTION_PANEL)
        )
        moveTaskToBack(true)
    }
}
