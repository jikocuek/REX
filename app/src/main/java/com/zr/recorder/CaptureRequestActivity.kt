package com.zr.recorder

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle

/** Activity transparan: hanya untuk meminta izin rekam layar, lalu kembali ke service. */
class CaptureRequestActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        try {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            @Suppress("DEPRECATION")
            startActivityForResult(mpm.createScreenCaptureIntent(), 100)
        } catch (e: Exception) {
            reply(RESULT_CANCELED, null)
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        reply(resultCode, data)
    }

    private fun reply(code: Int, data: Intent?) {
        val i = Intent(this, RecorderService::class.java)
        if (code == RESULT_OK && data != null) {
            i.action = RecorderService.ACTION_CAPTURE
            i.putExtra(RecorderService.EXTRA_CODE, code)
            i.putExtra(RecorderService.EXTRA_DATA, data)
        } else {
            i.action = RecorderService.ACTION_CANCELLED
        }
        startService(i)
        finish()
    }
}
