package com.zr.recorder

import android.content.Context

object AudioMode {
    const val MUTE = 0
    const val MIC = 1
    const val INTERNAL = 2
    const val BOTH = 3
}

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("zr", Context.MODE_PRIVATE)

    var fps: Int
        get() = sp.getInt("fps", 60)
        set(v) = sp.edit().putInt("fps", v).apply()

    var audio: Int
        get() = sp.getInt("audio", AudioMode.MIC)
        set(v) = sp.edit().putInt("audio", v).apply()

    /** 0 = auto, selain itu Mbps */
    var bitrate: Int
        get() = sp.getInt("bitrate", 0)
        set(v) = sp.edit().putInt("bitrate", v).apply()

    /** sisi pendek maksimal: 720 / 1080 / 1440, 0 = native */
    var quality: Int
        get() = sp.getInt("quality", 1080)
        set(v) = sp.edit().putInt("quality", v).apply()

    var countdown: Int
        get() = sp.getInt("countdown", 3)
        set(v) = sp.edit().putInt("countdown", v).apply()

    /** goyang HP untuk menghentikan rekaman */
    var shakeStop: Boolean
        get() = sp.getBoolean("shake", true)
        set(v) = sp.edit().putBoolean("shake", v).apply()
}
