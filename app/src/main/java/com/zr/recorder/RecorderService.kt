package com.zr.recorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast

class RecorderService : Service() {

    companion object {
        const val ACTION_PANEL = "com.zr.recorder.PANEL"
        const val ACTION_CAPTURE = "com.zr.recorder.CAPTURE"
        const val ACTION_CANCELLED = "com.zr.recorder.CANCELLED"
        const val ACTION_STOP = "com.zr.recorder.STOP"
        const val ACTION_QUIT = "com.zr.recorder.QUIT"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        private const val CHANNEL = "zr_rec"
        private const val NOTIF_ID = 7
    }

    private enum class State { IDLE, COUNTDOWN, RECORDING, STOPPING }

    private var state = State.IDLE
    private var quitting = false
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var overlay: OverlayController
    private var projection: MediaProjection? = null
    private var engine: RecorderEngine? = null
    private var startedAt = 0L

    private val ticker = object : Runnable {
        override fun run() {
            overlay.setTimer(((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt())
            handler.postDelayed(this, 500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        val ch = NotificationChannel(CHANNEL, "ZR Recorder", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        overlay = OverlayController(this, prefs, object : OverlayController.Listener {
            override fun onStartClicked() {
                if (state == State.IDLE) requestCapture() else if (state == State.RECORDING) stopRecording()
            }
            override fun onQuitClicked() { quit() }
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CAPTURE -> beginCapture(intent)
            ACTION_CANCELLED -> if (state == State.IDLE) overlay.showAll()
            ACTION_STOP -> stopRecording()
            ACTION_QUIT -> quit()
            else -> {
                if (state == State.IDLE) {
                    foregroundPanel()
                    if (!Settings.canDrawOverlays(this)) {
                        toast("Izin overlay belum aktif")
                        finishQuit()
                    } else overlay.showAll()
                }
            }
        }
        return START_NOT_STICKY
    }

    // ---------- alur ----------

    private fun requestCapture() {
        if (state != State.IDLE) return
        overlay.hideAll()
        startActivity(Intent(this, CaptureRequestActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @Suppress("DEPRECATION")
    private fun beginCapture(intent: Intent) {
        val code = intent.getIntExtra(EXTRA_CODE, 0)
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        else intent.getParcelableExtra(EXTRA_DATA)
        if (data == null) { overlay.showAll(); return }

        val mode = effectiveAudio()
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        if (mode != AudioMode.MUTE && Build.VERSION.SDK_INT >= 30) {
            type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        try {
            startForeground(NOTIF_ID, notification("Menyiapkan rekaman", false), type)
            val mpm = getSystemService(MediaProjectionManager::class.java)
            val proj = mpm.getMediaProjection(code, data)
            proj.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    handler.post { if (state == State.RECORDING) stopRecording() }
                }
            }, handler)
            projection = proj
            state = State.COUNTDOWN
            if (prefs.countdown > 0) overlay.showCountdown(prefs.countdown) { startEngine(mode) } else startEngine(mode)
        } catch (e: Exception) {
            toast("Gagal memulai: ${e.message}")
            reset()
        }
    }

    private fun effectiveAudio(): Int {
        val granted = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        return if (granted) prefs.audio else AudioMode.MUTE
    }

    private fun startEngine(mode: Int) {
        val proj = projection ?: return
        val eng = RecorderEngine(this, proj, prefs.fps, prefs.bitrate, prefs.quality, mode, handler) { msg ->
            handler.post {
                toast(msg)
                if (state == State.RECORDING) stopRecording()
            }
        }
        try {
            eng.start()
        } catch (e: Exception) {
            toast("Encoder gagal: ${e.message}")
            reset()
            return
        }
        engine = eng
        state = State.RECORDING
        startedAt = SystemClock.elapsedRealtime()
        overlay.showAll()
        overlay.setRecording(true)
        handler.post(ticker)
        getSystemService(NotificationManager::class.java)
            .notify(NOTIF_ID, notification("Sedang merekam", true))
    }

    private fun stopRecording() {
        if (state != State.RECORDING) return
        state = State.STOPPING
        handler.removeCallbacks(ticker)
        overlay.setRecording(false)
        val e = engine
        engine = null
        Thread {
            val saved = try { e?.stop() ?: false } catch (_: Exception) { false }
            handler.post {
                toast(if (saved) "Tersimpan di Movies/ZR" else "Rekaman gagal disimpan")
                reset()
                if (quitting) finishQuit()
            }
        }.start()
    }

    private fun reset() {
        state = State.IDLE
        overlay.setRecording(false)
        val p = projection
        projection = null
        try { p?.stop() } catch (_: Exception) {}
        if (!quitting) {
            foregroundPanel()
            overlay.showAll()
        }
    }

    private fun quit() {
        quitting = true
        if (state == State.RECORDING) stopRecording() else finishQuit()
    }

    private fun finishQuit() {
        handler.removeCallbacks(ticker)
        overlay.destroy()
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        overlay.destroy()
        super.onDestroy()
    }

    // ---------- notifikasi ----------

    private fun foregroundPanel() {
        val n = notification("Panel siap", false)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n, 0)
        }
    }

    private fun notification(text: String, withStop: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_zr)
            .setContentTitle("ZR")
            .setContentText(text)
            .setColor(Zr.ACCENT)
            .setOngoing(true)
            .setContentIntent(open)
        if (withStop) {
            val stop = PendingIntent.getService(
                this, 1, Intent(this, RecorderService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            b.addAction(Notification.Action.Builder(null, "Berhenti", stop).build())
        }
        return b.build()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
