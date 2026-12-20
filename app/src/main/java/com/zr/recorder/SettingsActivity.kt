package com.zr.recorder

import android.app.Activity
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch

class SettingsActivity : Activity() {

    private val qualityOpts = listOf(720, 1080, 1440, 0)
    private val qualityLabels = listOf("720p", "1080p", "1440p", "Native")
    private val fpsOpts = listOf(30, 60, 90, 120)
    private val audioLabels = listOf("Mute", "Mic", "Internal", "Mic+Int")
    private val brOpts = listOf(0, 8, 16, 24)
    private val brLabels = listOf("Auto", "8M", "16M", "24M")

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(this@SettingsActivity, Zr.SURFACE, 22f, Zr.LINE, 1)
        setPadding(dp(18), dp(16), dp(18), dp(16))
    }

    private fun section(page: LinearLayout, title: String, body: View, note: String? = null) {
        page.addView(mono(this, title.uppercase(), 11f, Zr.MUTED).apply { letterSpacing = 0.2f },
            lp(-2, -2, dp(4), dp(22), 0, dp(10)))
        page.addView(body, lp(-1, -2))
        if (note != null) page.addView(sans(this, note, 12f, Zr.MUTED), lp(-2, -2, dp(4), dp(8), dp(4), 0))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Zr.BG)
        }

        // top bar
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(8))
        }
        val back = FrameLayout(this).apply {
            background = circle(this@SettingsActivity, Zr.SURFACE, Zr.LINE, 1)
            setOnClickListener { finish() }
        }
        back.addView(GlyphView(this, GlyphView.BACK, Zr.TEXT), FrameLayout.LayoutParams(dp(44), dp(44)))
        back.pressable()
        bar.addView(back, LinearLayout.LayoutParams(dp(44), dp(44)))
        bar.addView(sans(this, "Pengaturan", 22f, Zr.TEXT, true), lp(-2, -2, dp(14), 0, 0, 0))
        outer.addView(bar)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(32))
        }

        section(page, "Kualitas video",
            Segmented(this, qualityLabels, qualityOpts.indexOf(prefs.quality).coerceAtLeast(1)) {
                prefs.quality = qualityOpts[it]
            })

        section(page, "Frame rate",
            Segmented(this, fpsOpts.map { "$it" }, fpsOpts.indexOf(prefs.fps).coerceAtLeast(1)) {
                prefs.fps = fpsOpts[it]
            }, "90 dan 120 FPS butuh layar yang mendukung. Jika ditolak, otomatis turun ke 60 lalu 30.")

        section(page, "Audio",
            Segmented(this, audioLabels, prefs.audio.coerceIn(0, 3)) { prefs.audio = it },
            "Internal butuh Android 10 ke atas.")

        section(page, "Bitrate",
            Segmented(this, brLabels, brOpts.indexOf(prefs.bitrate).coerceAtLeast(0)) {
                prefs.bitrate = brOpts[it]
            })

        // countdown
        val cdValue = sans(this, "${prefs.countdown} detik", 14f, Zr.ACCENT, true)
        val seek = SeekBar(this).apply {
            max = 10
            progress = prefs.countdown
            progressTintList = ColorStateList.valueOf(Zr.ACCENT)
            thumbTintList = ColorStateList.valueOf(Zr.ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(Zr.LINE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    prefs.countdown = p
                    cdValue.text = "$p detik"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        val cd = card()
        val cdRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        cdRow.addView(sans(this, "Hitung mundur", 15f, Zr.TEXT), LinearLayout.LayoutParams(0, -2, 1f))
        cdRow.addView(cdValue)
        cd.addView(cdRow)
        cd.addView(seek, lp(-1, -2, 0, dp(14), 0, 0))
        section(page, "Countdown", cd)

        // goyang untuk berhenti
        val shake = card().apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val sCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sCol.addView(sans(this, "Goyang untuk berhenti", 15f, Zr.TEXT))
        sCol.addView(sans(this, "Goyang HP 3 kali saat merekam.", 12f, Zr.MUTED), lp(-2, -2, 0, dp(5), 0, 0))
        shake.addView(sCol, LinearLayout.LayoutParams(0, -2, 1f))
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        shake.addView(Switch(this).apply {
            isChecked = prefs.shakeStop
            thumbTintList = ColorStateList(states, intArrayOf(Zr.ACCENT, Zr.MUTED))
            trackTintList = ColorStateList(states, intArrayOf(0x806BF0A6.toInt(), Zr.LINE))
            setOnCheckedChangeListener { _, on -> prefs.shakeStop = on }
        })
        section(page, "Kontrol saat merekam", shake,
            "Ikon ZR otomatis hilang saat merekam. Berhenti lewat notifikasi, tile Quick Settings (tambahkan tile ZR), atau goyang HP.")

        // tentang
        val about = card().apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        about.addView(avatar(this, 48), LinearLayout.LayoutParams(dp(48), dp(48)))
        val aCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        aCol.addView(sans(this, "ZR Recorder 1.1", 15f, Zr.TEXT, true))
        aCol.addView(sans(this, "Hasil rekaman tersimpan di Movies/ZR", 12f, Zr.MUTED), lp(-2, -2, 0, dp(5), 0, 0))
        about.addView(aCol, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) })
        section(page, "Tentang", about)

        outer.addView(ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(page)
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(outer)
    }
}
