package com.zr.recorder

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.net.Uri
import android.os.Handler
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Surface
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Video: layar -> VirtualDisplay -> MediaCodec (H.264, surface input)
 * Audio: mic dan/atau audio internal -> mixer PCM -> MediaCodec (AAC)
 * Keduanya digabung oleh MediaMuxer ke Movies/ZR lewat MediaStore.
 */
class RecorderEngine(
    private val ctx: Context,
    private val projection: MediaProjection,
    private val fps: Int,
    private val bitrateMbps: Int,
    private val maxShort: Int,
    private val audioMode: Int,
    private val handler: Handler,
    private val onError: (String) -> Unit
) {
    companion object {
        private const val TAG = "ZR"
        private const val RATE = 44100
        private const val FRAMES = 1024
    }

    private var venc: MediaCodec? = null
    private var aenc: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var display: VirtualDisplay? = null
    private var inputSurface: Surface? = null
    private var pfd: ParcelFileDescriptor? = null
    private var uri: Uri? = null
    private var mic: AudioRecord? = null
    private var internalRec: AudioRecord? = null
    private var vThread: Thread? = null
    private var aThread: Thread? = null

    private val lock = Any()
    @Volatile private var running = false
    @Volatile private var muxerStarted = false
    private var videoTrack = -1
    private var audioTrack = -1
    private var expectAudio = false
    private var startUs = 0L
    private var reported = false

    // ---------------- start ----------------

    fun start() {
        startUs = System.nanoTime() / 1000
        try {
            openOutput()
            val dm = displayMetrics()
            val scale = if (maxShort > 0) min(1f, maxShort.toFloat() / min(dm.widthPixels, dm.heightPixels)) else 1f
            val w = max(16, ((dm.widthPixels * scale).toInt() / 8) * 8)
            val h = max(16, ((dm.heightPixels * scale).toInt() / 8) * 8)

            for (f in listOf(fps, 60, 30).filter { it <= fps }.distinct()) {
                try {
                    venc = buildVideoEncoder(w, h, f)
                    Log.i(TAG, "Video ${w}x$h @ $f fps")
                    break
                } catch (e: Exception) {
                    Log.w(TAG, "Encoder $f fps ditolak: ${e.message}")
                }
            }
            val enc = venc ?: throw IllegalStateException("Encoder video tidak mendukung")
            inputSurface = enc.createInputSurface()
            enc.start()

            setupAudio()
            muxer = MediaMuxer(pfd!!.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            display = projection.createVirtualDisplay(
                "ZR", w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                inputSurface, null, handler
            )

            running = true
            vThread = Thread({ videoLoop() }, "zr-video").also { it.start() }
            if (aenc != null) aThread = Thread({ audioLoop() }, "zr-audio").also { it.start() }
        } catch (e: Exception) {
            running = false
            release(false)
            throw e
        }
    }

    private fun displayMetrics(): DisplayMetrics {
        val dmgr = ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        dmgr.getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(dm)
        return dm
    }

    private fun openOutput() {
        val name = "ZR_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ZR")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val r = ctx.contentResolver
        uri = r.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Tidak bisa membuat file")
        pfd = r.openFileDescriptor(uri!!, "rw")
            ?: throw IllegalStateException("Tidak bisa membuka file")
    }

    private fun buildVideoEncoder(w: Int, h: Int, f: Int): MediaCodec {
        val br = if (bitrateMbps > 0) bitrateMbps * 1_000_000
                 else (w.toLong() * h * f * 0.07).toInt().coerceIn(4_000_000, 24_000_000)
        val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, br)
            setInteger(MediaFormat.KEY_FRAME_RATE, f)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)
            setInteger(MediaFormat.KEY_PRIORITY, 0)
            setInteger(MediaFormat.KEY_OPERATING_RATE, f)
            setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 100_000L)
        }
        val e = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        try {
            e.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        } catch (ex: Exception) {
            e.release()
            throw ex
        }
        return e
    }

    // ---------------- audio setup ----------------

    @SuppressLint("MissingPermission")
    private fun createMic(): AudioRecord? = try {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = AudioRecord(
            MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, max(min, FRAMES * 2 * 4)
        )
        if (r.state == AudioRecord.STATE_INITIALIZED) r else { r.release(); null }
    } catch (e: Exception) { Log.w(TAG, "mic: ${e.message}"); null }

    @SuppressLint("MissingPermission")
    private fun createInternal(): AudioRecord? = try {
        val cfg = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()
        val fmt = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
            .build()
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val r = AudioRecord.Builder()
            .setAudioFormat(fmt)
            .setAudioPlaybackCaptureConfig(cfg)
            .setBufferSizeInBytes(max(min, FRAMES * 4 * 4))
            .build()
        if (r.state == AudioRecord.STATE_INITIALIZED) r else { r.release(); null }
    } catch (e: Exception) { Log.w(TAG, "internal: ${e.message}"); null }

    private fun setupAudio() {
        if (audioMode == AudioMode.MUTE) return
        try {
            if (audioMode == AudioMode.INTERNAL || audioMode == AudioMode.BOTH) internalRec = createInternal()
            if (audioMode == AudioMode.MIC || audioMode == AudioMode.BOTH) mic = createMic()
            if (mic == null && internalRec == null) return
            val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, RATE, 2).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            val e = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            e.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            e.start()
            aenc = e
            expectAudio = true
        } catch (ex: Exception) {
            Log.w(TAG, "audio dimatikan: ${ex.message}")
            mic?.release(); mic = null
            internalRec?.release(); internalRec = null
            aenc?.release(); aenc = null
            expectAudio = false
        }
    }

    // ---------------- loops ----------------

    private fun tryStartMuxer() {
        if (!muxerStarted && videoTrack >= 0 && (!expectAudio || audioTrack >= 0)) {
            muxer!!.start()
            muxerStarted = true
        }
    }

    private fun waitMuxer(): Boolean {
        var n = 0
        while (!muxerStarted && n < 250) { Thread.sleep(20); n++ }
        return muxerStarted
    }

    private fun report(e: Throwable) {
        Log.e(TAG, "engine", e)
        if (reported) return
        reported = true
        handler.post { onError("Rekaman berhenti: ${e.message}") }
    }

    private fun videoLoop() {
        val enc = venc ?: return
        val info = MediaCodec.BufferInfo()
        var baseUs = -1L
        var lastUs = -1L
        var idleAfterStop = 0
        try {
            while (true) {
                val i = enc.dequeueOutputBuffer(info, 10_000)
                if (i == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (!running && ++idleAfterStop > 300) break
                } else if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    synchronized(lock) {
                        videoTrack = muxer!!.addTrack(enc.outputFormat)
                        tryStartMuxer()
                    }
                } else if (i >= 0) {
                    val buf = enc.getOutputBuffer(i)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && buf != null && waitMuxer()) {
                        if (baseUs < 0) baseUs = info.presentationTimeUs
                        var pts = max(0L, info.presentationTimeUs - baseUs)
                        if (pts <= lastUs) pts = lastUs + 1
                        lastUs = pts
                        info.presentationTimeUs = pts
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        synchronized(lock) { muxer!!.writeSampleData(videoTrack, buf, info) }
                    }
                    val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    enc.releaseOutputBuffer(i, false)
                    if (eos) break
                }
            }
        } catch (e: Throwable) { if (running) report(e) }
    }

    private fun readFull(rec: AudioRecord, buf: ShortArray, count: Int): Int {
        var off = 0
        while (off < count) {
            val n = rec.read(buf, off, count - off, AudioRecord.READ_BLOCKING)
            if (n < 0) return -1
            off += n
        }
        return off
    }

    private fun clip(v: Int): Short = v.coerceIn(-32768, 32767).toShort()

    private fun audioLoop() {
        val enc = aenc ?: return
        val info = MediaCodec.BufferInfo()
        val out = ShortArray(FRAMES * 2)
        val inBuf = ShortArray(FRAMES * 2)
        val micBuf = ShortArray(FRAMES)
        val m = mic
        val internal = internalRec
        try {
            m?.startRecording()
            internal?.startRecording()
            val offsetUs = max(0L, System.nanoTime() / 1000 - startUs)
            var total = 0L
            while (running) {
                java.util.Arrays.fill(out, 0.toShort())
                if (internal != null) {
                    if (readFull(internal, inBuf, inBuf.size) < 0) break
                    System.arraycopy(inBuf, 0, out, 0, out.size)
                }
                if (m != null) {
                    if (readFull(m, micBuf, FRAMES) < 0) break
                    for (f in 0 until FRAMES) {
                        out[2 * f] = clip(out[2 * f] + micBuf[f])
                        out[2 * f + 1] = clip(out[2 * f + 1] + micBuf[f])
                    }
                }
                val pts = offsetUs + total * 1_000_000L / RATE
                val idx = enc.dequeueInputBuffer(20_000)
                if (idx >= 0) {
                    val b = enc.getInputBuffer(idx)!!
                    b.clear()
                    b.order(ByteOrder.LITTLE_ENDIAN)
                    b.asShortBuffer().put(out)
                    enc.queueInputBuffer(idx, 0, out.size * 2, pts, 0)
                }
                total += FRAMES
                drainAudio(enc, info, false)
            }
            // akhiri stream
            val pts = offsetUs + total * 1_000_000L / RATE
            val idx = enc.dequeueInputBuffer(200_000)
            if (idx >= 0) enc.queueInputBuffer(idx, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drainAudio(enc, info, true)
        } catch (e: Throwable) {
            if (running) report(e)
        } finally {
            try { m?.stop() } catch (_: Exception) {}
            try { internal?.stop() } catch (_: Exception) {}
            m?.release(); internal?.release()
            mic = null; internalRec = null
        }
    }

    private fun drainAudio(enc: MediaCodec, info: MediaCodec.BufferInfo, untilEos: Boolean) {
        var tries = 0
        while (true) {
            val i = enc.dequeueOutputBuffer(info, if (untilEos) 10_000 else 0)
            if (i == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!untilEos || ++tries > 300) return
            } else if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                synchronized(lock) {
                    audioTrack = muxer!!.addTrack(enc.outputFormat)
                    tryStartMuxer()
                }
            } else if (i >= 0) {
                val buf = enc.getOutputBuffer(i)
                if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                if (info.size > 0 && buf != null && waitMuxer()) {
                    buf.position(info.offset)
                    buf.limit(info.offset + info.size)
                    synchronized(lock) { muxer!!.writeSampleData(audioTrack, buf, info) }
                }
                val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                enc.releaseOutputBuffer(i, false)
                if (eos) return
            }
        }
    }

    // ---------------- stop ----------------

    /** @return true jika file tersimpan. Panggil dari thread background. */
    fun stop(): Boolean {
        if (!running) return release(false)
        running = false
        try { display?.release() } catch (_: Exception) {}
        display = null
        try { venc?.signalEndOfInputStream() } catch (_: Exception) {}
        try { aThread?.join(5000) } catch (_: Exception) {}
        try { vThread?.join(5000) } catch (_: Exception) {}
        return release(true)
    }

    private fun release(save: Boolean): Boolean {
        var wrote = false
        synchronized(lock) {
            try { if (muxerStarted) { muxer?.stop(); wrote = true } } catch (_: Exception) { wrote = false }
            try { muxer?.release() } catch (_: Exception) {}
            muxer = null
        }
        try { display?.release() } catch (_: Exception) {}
        display = null
        try { venc?.stop() } catch (_: Exception) {}
        try { venc?.release() } catch (_: Exception) {}
        venc = null
        try { aenc?.stop() } catch (_: Exception) {}
        try { aenc?.release() } catch (_: Exception) {}
        aenc = null
        try { inputSurface?.release() } catch (_: Exception) {}
        inputSurface = null
        mic?.release(); mic = null
        internalRec?.release(); internalRec = null
        try { pfd?.close() } catch (_: Exception) {}
        pfd = null

        val u = uri
        uri = null
        if (u != null) {
            try {
                if (save && wrote) {
                    val v = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    ctx.contentResolver.update(u, v, null, null)
                } else {
                    ctx.contentResolver.delete(u, null, null)
                }
            } catch (_: Exception) {}
        }
        return save && wrote
    }
}
