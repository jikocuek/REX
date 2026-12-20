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
import android.view.animation.DecelerateInterpolator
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
    private var firstShow = true
    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this).apply { setBackgroundColor(Zr.BG) }
        setContentView(root)
        if (savedInstanceState == null) playLoader() else {
            loaderDone = true
            firstShow = false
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

    private fun playLoader() {
        val loader = LoaderView(this)
        root.addView(loader, FrameLayout.LayoutParams(-1, -1))
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3000
            interpolator = LinearInterpolator()
            addUpdateListener { a -> loader.t = a.animatedValue as Float }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    loaderDone = true
                    buildHome(true)
                    loader.animate().alpha(0f).scaleX(1.08f).scaleY(1.08f).setDuration(420)
                        .withEndAction { root.removeView(loader) }.start()
                }
            })
            start()
        }
    }

    // ---------- Home ----------

    private fun overlayOk() = Settings.canDrawOverlays(this)
    private fun micOk() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun buildHome(fade: Boolean) {
        home?.let { root.removeView(it) }
        val frame = FrameLayout(this).apply { setBackgroundColor(Zr.BG) }

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(30), dp(20), dp(40))
        }

        // header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(avatar(this, 46), LinearLayout.LayoutParams(dp(46), dp(46)))
        val names = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        names.addView(sans(this, "ZR Recorder", 22f, Zr.TEXT, true))
        names.addView(sans(this, "Perekam layar tanpa ikon di video", 12f, Zr.MUTED), lp(-2, -2, 0, dp(4), 0, 0))
        header.addView(names, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
        val gear = FrameLayout(this).apply {
            background = circle(this@MainActivity, Zr.SURFACE, Zr.LINE, 1)
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        }
        gear.addView(GlyphView(this, GlyphView.GEAR, Zr.TEXT), FrameLayout.LayoutParams(dp(44), dp(44)))
        gear.pressable()
        header.addView(gear, LinearLayout.LayoutParams(dp(44), dp(44)))
        list.addView(header)

        list.addView(heroCard(), lp(-1, -2, 0, dp(24), 0, 0))
        loadRecordings(list)
        scroll.addView(list)
        frame.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        home = frame
        root.addView(frame, -1, -1)
        if (fade && firstShow) {
            frame.alpha = 0f
            frame.animate().alpha(1f).setDuration(420).start()
        }
        firstShow = false
    }

    private fun heroCard(): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(this@MainActivity, Zr.SURFACE, 26f, Zr.LINE, 1)
            setPadding(dp(20), dp(20), dp(20), dp(18))
        }
        card.addView(sans(this, "Siap merekam?", 18f, Zr.TEXT, true))
        card.addView(
            sans(this, "Tekan mulai, panel melayang muncul. Begitu rekaman jalan, semua ikon ZR hilang dari layar.", 13f, Zr.MUTED)
                .apply { setLineSpacing(0f, 1.15f) },
            lp(-1, -2, 0, dp(8), 0, 0)
        )

        val go = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = shape(this@MainActivity, Zr.ACCENT, 28f)
            setOnClickListener { onRecordTapped() }
        }
        go.pressable()
        go.addView(GlyphView(this, GlyphView.REC, Zr.INK), LinearLayout.LayoutParams(dp(28), dp(28)))
        go.addView(sans(this, "Mulai Rekam", 16f, Zr.INK, true), lp(-2, -2, dp(8), 0, 0, 0))
        card.addView(go, lp(-1, dp(56), 0, dp(18), 0, 0))

        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chips.addView(chip("Overlay", overlayOk()) {
            if (!overlayOk()) startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        })
        chips.addView(chip("Mikrofon", micOk()) {
            if (!micOk()) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2)
        }, lp(-2, -2, dp(8), 0, 0, 0))
        card.addView(chips, lp(-2, -2, 0, dp(14), 0, 0))
        return card
    }

    private fun chip(label: String, ok: Boolean, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = shape(this@MainActivity, Zr.SURFACE2, 16f)
            setPadding(dp(10), dp(7), dp(12), dp(7))
            setOnClickListener { onClick() }
        }
        row.addView(View(this).apply {
            background = circle(this@MainActivity, if (ok) Zr.ACCENT_D else Zr.MUTED)
        }, LinearLayout.LayoutParams(dp(8), dp(8)))
        row.addView(sans(this, label, 12f, if (ok) Zr.TEXT else Zr.MUTED), lp(-2, -2, dp(7), 0, 0, 0))
        return row
    }

    private fun onRecordTapped() {
        if (!overlayOk()) {
            Toast.makeText(this, "Izinkan ZR tampil di atas aplikasi lain", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val need = ArrayList<String>()
        if (!micOk()) need.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isNotEmpty()) requestPermissions(need.toTypedArray(), 1) else openPanel()
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && overlayOk()) openPanel() else if (loaderDone) buildHome(false)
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
        val cards = ArrayList<View>()
        try {
            contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, proj,
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?", arrayOf("Movies/ZR%"),
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: "video.mp4"
                    val durSec = c.getLong(2) / 1000
                    val meta = "%dx%d  •  %d MB".format(c.getInt(3), c.getInt(4), c.getLong(5) / 1048576)
                    cards.add(recordingCard(id, name, "%d:%02d".format(durSec / 60, durSec % 60), meta))
                }
            }
        } catch (_: Exception) {}

        val titleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        titleRow.addView(mono(this, "REKAMAN", 11f, Zr.MUTED).apply { letterSpacing = 0.2f },
            LinearLayout.LayoutParams(0, -2, 1f))
        titleRow.addView(mono(this, cards.size.toString(), 11f, Zr.MUTED))
        list.addView(titleRow, lp(-1, -2, dp(4), dp(28), dp(4), dp(12)))

        if (cards.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(28), 0, dp(12))
            }
            empty.addView(avatar(this, 84), LinearLayout.LayoutParams(dp(84), dp(84)))
            empty.addView(sans(this, "Belum ada rekaman", 16f, Zr.TEXT, true), lp(-2, -2, 0, dp(16), 0, 0))
            empty.addView(
                sans(this, "Hasil rekaman akan muncul di sini dan tersimpan di Movies/ZR.", 13f, Zr.MUTED)
                    .apply { gravity = Gravity.CENTER },
                lp(-2, -2, 0, dp(6), 0, 0)
            )
            list.addView(empty, lp(-1, -2))
            return
        }
        cards.forEachIndexed { i, v ->
            list.addView(v, lp(-1, -2, 0, 0, 0, dp(10)))
            if (firstShow) {
                v.alpha = 0f
                v.translationY = dpf(14f)
                v.animate().alpha(1f).translationY(0f).setStartDelay(minOf(i, 8) * 55L)
                    .setDuration(320).setInterpolator(DecelerateInterpolator()).start()
            }
        }
    }

    private fun recordingCard(id: Long, name: String, duration: String, meta: String): View {
        val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = shape(this@MainActivity, Zr.SURFACE, 22f, Zr.LINE, 1)
            setPadding(dp(10), dp(10), dp(14), dp(10))
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                } catch (_: Exception) {}
            }
        }
        row.pressable()

        val thumbBox = FrameLayout(this)
        thumbBox.background = shape(this, Zr.SURFACE2, 16f)
        thumbBox.roundCorners(dpf(16f))
        val thumb = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        thumbBox.addView(thumb, FrameLayout.LayoutParams(-1, -1))
        thumbBox.addView(
            mono(this, duration, 10f, 0xFFFFFFFF.toInt()).apply {
                letterSpacing = 0f
                background = shape(this@MainActivity, 0xB3000000.toInt(), 8f)
                setPadding(dp(6), dp(2), dp(6), dp(2))
            },
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(6), dp(6)) }
        )
        row.addView(thumbBox, LinearLayout.LayoutParams(dp(92), dp(92)))
        io.execute {
            try {
                val bmp = contentResolver.loadThumbnail(uri, Size(320, 320), null)
                runOnUiThread { thumb.setImageBitmap(bmp) }
            } catch (_: Exception) {}
        }

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(sans(this, name, 15f, Zr.TEXT).apply {
            maxLines = 1; ellipsize = TextUtils.TruncateAt.MIDDLE
        })
        col.addView(sans(this, meta, 12f, Zr.MUTED), lp(-2, -2, 0, dp(8), 0, 0))
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) })

        val play = FrameLayout(this).apply { background = circle(this@MainActivity, Zr.SURFACE2) }
        play.addView(GlyphView(this, GlyphView.PLAY, Zr.ACCENT), FrameLayout.LayoutParams(dp(38), dp(38)))
        row.addView(play, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginStart = dp(8) })
        return row
    }
}
