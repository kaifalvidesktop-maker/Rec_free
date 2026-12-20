package com.kaifalvi.recfree

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Foreground service required by Android for any MediaProjection capture.
 * The notification it posts is MANDATORY (Android will not allow screen
 * capture without a visible foreground-service notification) and is never
 * hidden — this is a legal/platform requirement, not something we add.
 */
class RecordingService : Service() {

    private lateinit var engine: RecordingEngine
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    override fun onCreate() {
        super.onCreate()
        engine = RecordingEngine(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_PAUSE -> engine.pause()
            ACTION_RESUME -> engine.resume()
            ACTION_STOP -> handleStop()
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
        val data = intent.getParcelableExtra<Intent>(EXTRA_DATA) ?: return

        startForeground(RecFreeApp.RECORDING_NOTIFICATION_ID, buildNotification(elapsedLabel = "00:00"))

        val projectionManager =
            getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = projectionManager.getMediaProjection(resultCode, data)

        engine.start(projection)

        serviceScope.launch {
            engine.status.collect { status ->
                if (status.state == RecordingState.RECORDING) {
                    val label = formatElapsed(status.elapsedSeconds)
                    val manager = getSystemService(android.app.NotificationManager::class.java)
                    manager.notify(RecFreeApp.RECORDING_NOTIFICATION_ID, buildNotification(label))
                }
            }
        }
    }

    private fun handleStop() {
        val finishedTempFile = engine.stop()
        if (finishedTempFile != null) {
            MediaStoreManager.publishRecording(applicationContext, java.io.File(finishedTempFile))
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(elapsedLabel: String): Notification {
        return NotificationCompat.Builder(this, RecFreeApp.RECORDING_CHANNEL_ID)
            .setContentTitle("RecFree is recording")
            .setContentText(elapsedLabel)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setOngoing(true)
            .setSilent(true) // no unnecessary sound/vibration, per Part 20
            .build()
    }

    private fun formatElapsed(totalSeconds: Long): String {
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale_US, "%02d:%02d", minutes, seconds)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.kaifalvi.recfree.action.START"
        const val ACTION_PAUSE = "com.kaifalvi.recfree.action.PAUSE"
        const val ACTION_RESUME = "com.kaifalvi.recfree.action.RESUME"
        const val ACTION_STOP = "com.kaifalvi.recfree.action.STOP"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_DATA = "extra_data"
        private val Locale_US = java.util.Locale.US

        /**
         * Called ONLY after the real system "Start now" dialog has returned
         * RESULT_OK — see ConsentTrampolineActivity. This function never
         * fabricates a result on its own.
         */
        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, RecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, RecordingService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
