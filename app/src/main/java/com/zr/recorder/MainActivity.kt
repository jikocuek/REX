package com.zr.recorder

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.text.TextUtils
import android.util.Size
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private var home: View? = null
    private var loaderDone = false
    private var fabExpanded = false
    private val io = Executors.newSingleThreadExecutor()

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

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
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
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_mascot)
            scaleX = 0f; scaleY = 0f; alpha = 0f
        }
        col.addView(logo, LinearLayout.LayoutParams(dp(176), dp(176)))

        val label = mono(this, "SCREEN RECORDER", 11f, Zr.MUTED).apply { alpha = 0f; letterSpacing = 0.3f }
        col.addView(label, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(18) })

        val track = FrameLayout(this).apply { setBackgroundColor(Zr.LINE) }
        val fill = View(this).apply { setBackgroundColor(Zr.ACCENT); pivotX = 0f; scaleX = 0f }
        track.addView(fill, FrameLayout.LayoutParams(-1, -1))
        col.addView(track, LinearLayout.LayoutParams(dp(120), dp(3)).apply { topMargin = dp(30) })

        val loader = FrameLayout(this)
        loader.addView(col, FrameLayout.LayoutParams(-1, -1))
        root.addView(loader, -1, -1)

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2600
            interpolator = LinearInterpolator()
            addUpdateListener { a ->
                val t = a.animatedValue as Float
                val k = overshoot(clamp01(t / 0.45f))
                logo.scaleX = k; logo.scaleY = k
                logo.alpha = clamp01(t / 0.2f)
                logo.translationY = if (t > 0.45f) -dp(5) * Math.sin((t - 0.45f) * 14.0).toFloat() else 0f
                label.alpha = clamp01((t - 0.5f) / 0.25f)
                fill.scaleX = smooth(t)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    loaderDone = true
                    buildHome(true)
                    loader.animate().alpha(0f).setDuration(350).withEndAction { root.removeView(loader) }.start()
                }
            })
            start()
        }
    }

    // ---------- Home ----------

    private fun overlayOk() = Settings.canDrawOverlays(this)

    private fun buildHome(fade: Boolean) {
        home?.let { root.removeView(it) }
        val frame = FrameLayout(this)

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(56), dp(16), dp(160))
        }
        list.addView(sans(this, "ZR Recorder", 32f, Zr.TEXT, true),
            LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8); bottomMargin = dp(34) })
        loadRecordings(list)
        scroll.addView(list)
        frame.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        val fabs = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        if (fabExpanded) {
            fabs.addView(fab(GlyphView.GEAR, false) { startActivity(Intent(this, SettingsActivity::class.java)) })
            fabs.addView(fab(GlyphView.CAM, false) { onRecordTapped() })
            fabs.addView(fab(GlyphView.CORNER, true) { fabExpanded = false; buildHome(false) })
        } else {
            fabs.addView(fab(GlyphView.CHEV_UP, false) { fabExpanded = true; buildHome(false) })
        }
        frame.addView(fabs, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, dp(14), dp(20))
        })

        home = frame
        root.addView(frame, -1, -1)
        if (fade) { frame.alpha = 0f; frame.animate().alpha(1f).setDuration(350).start() }
    }

    private fun fab(kind: Int, diamond: Boolean, onClick: () -> Unit): View {
        val f = FrameLayout(this)
        val bgSize = if (diamond) dp(46) else dp(58)
        val bg = View(this).apply {
            background = shape(this@MainActivity, Zr.MINT, if (diamond) 16f else 18f)
            elevation = dpf(6f)
            if (diamond) rotation = 45f
        }
        f.addView(bg, FrameLayout.LayoutParams(bgSize, bgSize, Gravity.CENTER))
        f.addView(GlyphView(this, kind), FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER))
        f.setOnClickListener { onClick() }
        f.layoutParams = LinearLayout.LayoutParams(dp(66), dp(66)).apply { topMargin = dp(6) }
        return f
    }

    private fun onRecordTapped() {
        if (!overlayOk()) {
            Toast.makeText(this, "Izinkan ZR tampil di atas aplikasi lain", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val need = ArrayList<String>()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isNotEmpty()) requestPermissions(need.toTypedArray(), 1) else openPanel()
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (overlayOk()) openPanel()
    }

    private fun openPanel() {
        ContextCompat.startForegroundService(
            this, Intent(this, RecorderService::class.java).setAction(RecorderService.ACTION_PANEL)
        )
        moveTaskToBack(true)
    }

    // ---------- Daftar rekaman ----------

    private fun loadRecordings(list: LinearLayout) {
        val proj = arrayOf(
            MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH, MediaStore.Video.Media.HEIGHT, MediaStore.Video.Media.SIZE
        )
        var count = 0
        try {
            contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, proj,
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?", arrayOf("Movies/ZR%"),
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: "video.mp4"
                    val dur = c.getLong(2) / 1000
                    val meta = "%02d:%02d • %dx%d • %d MB".format(dur / 60, dur % 60, c.getInt(3), c.getInt(4), c.getLong(5) / 1048576)
                    list.addView(recordingCard(id, name, meta),
                        LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
                    count++
                }
            }
        } catch (_: Exception) {}
        if (count == 0) {
            list.addView(sans(this, "Belum ada rekaman. Tekan tombol chevron di kanan bawah, lalu ikon kamera.", 14f, Zr.MUTED),
                LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        }
    }

    private fun recordingCard(id: Long, name: String, meta: String): View {
        val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = shape(this@MainActivity, Zr.SURFACE, 18f, Zr.LINE, 1)
            elevation = dpf(2f)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                } catch (_: Exception) {}
            }
        }
        val thumb = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = shape(this@MainActivity, Zr.LINE, 8f)
            clipToOutline = true
        }
        row.addView(thumb, LinearLayout.LayoutParams(dp(84), dp(84)))
        io.execute {
            try {
                val bmp = contentResolver.loadThumbnail(uri, Size(240, 240), null)
                runOnUiThread { thumb.setImageBitmap(bmp) }
            } catch (_: Exception) {}
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(sans(this, name, 16f, Zr.TEXT).apply {
            maxLines = 1; ellipsize = TextUtils.TruncateAt.MIDDLE
        })
        col.addView(sans(this, meta, 13f, Zr.MUTED).apply { setPadding(0, dp(6), 0, 0) })
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(16) })
        return row
    }
}
