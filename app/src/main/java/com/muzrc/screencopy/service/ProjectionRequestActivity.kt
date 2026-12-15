package com.muzrc.screencopy.service

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.muzrc.screencopy.data.AppPreferences
import kotlinx.coroutines.launch

class ProjectionRequestActivity : ComponentActivity() {

    companion object {
        fun launchFromOverlay(context: Context) {
            val intent = Intent(context, ProjectionRequestActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
            context.startActivity(intent)
        }
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Sama ada lulus atau ditolak, teruskan kepada permintaan MediaProjection
        // (enjin akan turun taraf ke senyap secara selamat jika izin mic ditolak)
        requestMediaProjection()
    }

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = ScreenRecordService.createStartIntent(
                context = applicationContext,
                resultCode = result.resultCode,
                data = result.data!!,
                fromApp = false
            )
            ContextCompat.startForegroundService(applicationContext, serviceIntent)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            val settings = AppPreferences(applicationContext).getSnapshot()
            val needsMic = settings.audioMode.requiresMicPermission
            val hasMic = ContextCompat.checkSelfPermission(
                this@ProjectionRequestActivity,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            if (needsMic && !hasMic) {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                requestMediaProjection()
            }
        }
    }

    private fun requestMediaProjection() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }
}
