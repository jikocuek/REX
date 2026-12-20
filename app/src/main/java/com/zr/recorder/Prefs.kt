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
        get() = sp.getInt("audio", AudioMode.INTERNAL)
        set(v) = sp.edit().putInt("audio", v).apply()

    /** 0 = auto, selain itu Mbps */
    var bitrate: Int
        get() = sp.getInt("bitrate", 0)
        set(v) = sp.edit().putInt("bitrate", v).apply()
}
