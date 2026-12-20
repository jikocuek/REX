package com.zr.recorder

import android.app.Activity
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.SeekBar

class SettingsActivity : Activity() {

    private val qualityOpts = listOf(720, 1080, 1440, 0)
    private val qualityLabels = listOf("720p", "1080p", "1440p", "Native")

    private fun qLabel(v: Int) = qualityLabels[qualityOpts.indexOf(v).coerceAtLeast(1)]

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(this@SettingsActivity, Zr.SURFACE, 18f, Zr.LINE, 1)
        elevation = dpf(2f)
        setPadding(dp(22), dp(22), dp(22), dp(22))
    }

    private fun cardLp() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(14) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        page.addView(sans(this, "Pengaturan", 30f, Zr.TEXT, true),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(24); bottomMargin = dp(22); marginStart = dp(8) })

        // Kualitas video
        val value = sans(this, qLabel(prefs.quality), 16f, Zr.TEXT)
        val q = card().apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        q.addView(sans(this, "Video Quality", 16f, Zr.TEXT), LinearLayout.LayoutParams(0, -2, 1f))
        q.addView(value)
        q.addView(GlyphView(this, GlyphView.TRI_DOWN, Zr.TEXT), LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginStart = dp(10) })
        q.setOnClickListener {
            val pm = PopupMenu(this, q, Gravity.END)
            qualityLabels.forEachIndexed { i, l -> pm.menu.add(0, i, i, l) }
            pm.setOnMenuItemClickListener {
                prefs.quality = qualityOpts[it.itemId]
                value.text = qualityLabels[it.itemId]
                true
            }
            pm.show()
        }
        page.addView(q, cardLp())

        // Countdown
        val cdTitle = sans(this, "Countdown: ${prefs.countdown}s", 16f, Zr.TEXT)
        val seek = SeekBar(this).apply {
            max = 10
            progress = prefs.countdown
            progressTintList = ColorStateList.valueOf(Zr.ACCENT)
            thumbTintList = ColorStateList.valueOf(Zr.ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(Zr.LINE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    prefs.countdown = p
                    cdTitle.text = "Countdown: ${p}s"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        val c = card()
        c.addView(cdTitle)
        c.addView(seek, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        page.addView(c, cardLp())

        // Tentang
        val about = card()
        about.addView(sans(this, "ZR Recorder 1.0", 16f, Zr.TEXT))
        about.addView(sans(this, "Hasil rekaman tersimpan di Movies/ZR", 13f, Zr.MUTED).apply { setPadding(0, dp(4), 0, 0) })
        page.addView(about, cardLp())

        setContentView(ScrollView(this).apply { addView(page) })
    }
}
