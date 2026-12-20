package com.kaifalvi.recfree

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import java.io.File
import java.io.FileOutputStream

sealed class ThumbnailLayer {
    data class TextLayer(val text: String, val x: Float, val y: Float, val sizeSp: Float, val colorArgb: Int) : ThumbnailLayer()
    data class RectShape(val rect: RectF, val colorArgb: Int, val filled: Boolean) : ThumbnailLayer()
}

/** Part 17 — simple, lightweight thumbnail generator built on a single frame. */
class ThumbnailMaker {

    fun extractFrame(videoPath: String, atMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever().apply { setDataSource(videoPath) }
        val frame = retriever.getFrameAtTime(atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
        retriever.release()
        return frame
    }

    fun compose(baseFrame: Bitmap, layers: List<ThumbnailLayer>, cropRect: RectF? = null): Bitmap {
        val working = cropRect?.let {
            Bitmap.createBitmap(
                baseFrame,
                it.left.toInt(), it.top.toInt(),
                (it.width()).toInt(), (it.height()).toInt()
            )
        } ?: baseFrame.copy(Bitmap.Config.ARGB_8888, true)

        val canvas = Canvas(working)
        layers.forEach { layer ->
            when (layer) {
                is ThumbnailLayer.TextLayer -> {
                    val paint = Paint().apply {
                        color = layer.colorArgb
                        textSize = layer.sizeSp * working.density_scale()
                        isAntiAlias = true
                    }
                    canvas.drawText(layer.text, layer.x, layer.y, paint)
                }
                is ThumbnailLayer.RectShape -> {
                    val paint = Paint().apply {
                        color = layer.colorArgb
                        style = if (layer.filled) Paint.Style.FILL else Paint.Style.STROKE
                        strokeWidth = 4f
                        isAntiAlias = true
                    }
                    canvas.drawRect(layer.rect, paint)
                }
            }
        }
        return working
    }

    fun exportPng(bitmap: Bitmap, outputPath: String) = export(bitmap, outputPath, Bitmap.CompressFormat.PNG, 100)
    fun exportJpeg(bitmap: Bitmap, outputPath: String, quality: Int = 90) =
        export(bitmap, outputPath, Bitmap.CompressFormat.JPEG, quality)

    private fun export(bitmap: Bitmap, outputPath: String, format: Bitmap.CompressFormat, quality: Int) {
        FileOutputStream(File(outputPath)).use { stream ->
            bitmap.compress(format, quality, stream)
        }
    }

    // Bitmaps don't carry screen density; callers on a real device should
    // pass Resources.getSystem().displayMetrics.density instead of this
    // fallback of 1f when precise sp->px scaling matters.
    private fun Bitmap.density_scale(): Float = 1f
}
