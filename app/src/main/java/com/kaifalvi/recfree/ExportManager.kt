package com.kaifalvi.recfree

import android.content.Context
import java.io.File

/**
 * Final step of any Creator Studio or Export flow: takes a finished local
 * file and publishes it into the public Movies/RecFree/ collection so it
 * shows up in Gallery, consistent with how raw recordings are published
 * (Part 14 / Part 16).
 */
class ExportManager(private val context: Context) {

    fun publish(finishedFile: File): android.net.Uri? {
        if (!finishedFile.exists()) return null
        return MediaStoreManager.publishRecording(context, finishedFile)
    }

    fun shareIntent(uri: android.net.Uri): android.content.Intent {
        return android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
