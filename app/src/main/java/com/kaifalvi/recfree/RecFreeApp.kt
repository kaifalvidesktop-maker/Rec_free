package com.kaifalvi.recfree

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class RecFreeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createRecordingNotificationChannel()
    }

    private fun createRecordingNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                RECORDING_CHANNEL_ID,
                "Recording",
                NotificationManager.IMPORTANCE_LOW // low importance: no sound/vibration, per no-unnecessary-notification rule
            ).apply {
                description = "Shows while RecFree is actively recording your screen."
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val RECORDING_CHANNEL_ID = "recfree_recording_channel"
        const val RECORDING_NOTIFICATION_ID = 1001
    }
}
