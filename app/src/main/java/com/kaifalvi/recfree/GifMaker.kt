package com.kaifalvi.recfree

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Honest scope note: Android has no built-in GIF *encoder* (only decoding
 * via Movie/ImageDecoder). This implements the standard GIF89a format with
 * a fixed 6x6x6 web-safe color cube (216 colors, nearest-color mapping —
 * no dithering) rather than full median-cut quantization, trading a little
 * color accuracy for a much smaller, well-understood implementation. The
 * LZW compression step follows the standard GIF LZW scheme.
 */
class GifMaker(private val outputPath: String, private val frameDelayMs: Int = 100) {

    private val palette = buildWebSafePalette() // 216 RGB entries
    private var started = false
    private lateinit var out: OutputStream
    private var width = 0
    private var height = 0

    fun start(width: Int, height: Int) {
        this.width = width
        this.height = height
        out = BufferedOutputStream(FileOutputStream(outputPath))
        writeHeader()
        writeLogicalScreenDescriptor()
        writeGlobalColorTable()
        writeNetscapeLoopExtension()
        started = true
    }

    fun addFrame(bitmap: Bitmap) {
        check(started) { "Call start() first" }
        val scaled = if (bitmap.width != width || bitmap.height != height) {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        } else bitmap

        val indexedPixels = quantizeToPalette(scaled)
        writeGraphicControlExtension()
        writeImageDescriptor()
        writeImageData(indexedPixels)
    }

    fun finish() {
        out.write(0x3B) // GIF trailer
        out.flush()
        out.close()
        started = false
    }

    // ---- GIF structure writers ----

    private fun writeHeader() = out.write("GIF89a".toByteArray(Charsets.US_ASCII))

    private fun writeLogicalScreenDescriptor() {
        writeShort(width)
        writeShort(height)
        out.write(0xF6) // global color table present, 128 colors, color resolution bits
        out.write(0) // background color index
        out.write(0) // pixel aspect ratio
    }

    private fun writeGlobalColorTable() {
        palette.forEach { (r, g, b) -> out.write(r); out.write(g); out.write(b) }
        // Pad table to next power of two (256 entries) as GIF requires.
        repeat(256 - palette.size) { out.write(0); out.write(0); out.write(0) }
    }

    private fun writeNetscapeLoopExtension() {
        out.write(0x21); out.write(0xFF); out.write(11)
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(3); out.write(1); writeShort(0) // loop forever
        out.write(0)
    }

    private fun writeGraphicControlExtension() {
        out.write(0x21); out.write(0xF9); out.write(4)
        out.write(0x00) // no transparency, no disposal
        writeShort(frameDelayMs / 10) // GIF delay unit = 1/100s
        out.write(0) // transparent color index (unused)
        out.write(0) // block terminator
    }

    private fun writeImageDescriptor() {
        out.write(0x2C)
        writeShort(0); writeShort(0) // left, top
        writeShort(width); writeShort(height)
        out.write(0x00) // no local color table
    }

    private fun writeImageData(indexedPixels: ByteArray) {
        val minCodeSize = 8 // use a full byte per pixel index for simplicity/robustness
        out.write(minCodeSize)
        val compressed = LzwEncoder.encode(indexedPixels, minCodeSize)
        var offset = 0
        while (offset < compressed.size) {
            val blockSize = minOf(255, compressed.size - offset)
            out.write(blockSize)
            out.write(compressed, offset, blockSize)
            offset += blockSize
        }
        out.write(0) // block terminator
    }

    private fun writeShort(value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }

    private fun quantizeToPalette(bitmap: Bitmap): ByteArray {
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return ByteArray(pixels.size) { i ->
            nearestPaletteIndex(pixels[i]).toByte()
        }
    }

    private fun nearestPaletteIndex(color: Int): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        var bestIndex = 0
        var bestDistance = Int.MAX_VALUE
        palette.forEachIndexed { index, (pr, pg, pb) ->
            val dr = r - pr; val dg = g - pg; val db = b - pb
            val dist = dr * dr + dg * dg + db * db
            if (dist < bestDistance) { bestDistance = dist; bestIndex = index }
        }
        return bestIndex
    }

    private fun buildWebSafePalette(): List<Triple<Int, Int, Int>> {
        val steps = listOf(0, 51, 102, 153, 204, 255)
        val entries = mutableListOf<Triple<Int, Int, Int>>()
        for (r in steps) for (g in steps) for (b in steps) entries.add(Triple(r, g, b))
        return entries // 216 entries
    }
}

/** Standard variable-code-size GIF LZW encoder (public-domain algorithm). */
private object LzwEncoder {
    fun encode(data: ByteArray, minCodeSize: Int): ByteArray {
        val clearCode = 1 shl minCodeSize
        val endCode = clearCode + 1
        var nextCode = endCode + 1
        var codeSize = minCodeSize + 1

        val output = BitWriter()
        var dictionary = HashMap<String, Int>()
        fun resetDictionary() {
            dictionary = HashMap()
            for (i in 0 until clearCode) dictionary[i.toString()] = i
            nextCode = endCode + 1
            codeSize = minCodeSize + 1
        }
        resetDictionary()

        output.writeCode(clearCode, codeSize)
        var current = data[0].toInt().and(0xFF).toString()

        for (i in 1 until data.size) {
            val pixel = data[i].toInt().and(0xFF)
            val combined = "$current,$pixel"
            if (dictionary.containsKey(combined)) {
                current = combined
            } else {
                output.writeCode(dictionary.getValue(current), codeSize)
                dictionary[combined] = nextCode
                nextCode++
                if (nextCode > (1 shl codeSize) && codeSize < 12) codeSize++
                if (nextCode >= 4096) {
                    output.writeCode(clearCode, codeSize)
                    resetDictionary()
                }
                current = pixel.toString()
            }
        }
        output.writeCode(dictionary.getValue(current), codeSize)
        output.writeCode(endCode, codeSize)
        return output.toByteArray()
    }
}

private class BitWriter {
    private val bytes = mutableListOf<Byte>()
    private var bitBuffer = 0
    private var bitCount = 0

    fun writeCode(code: Int, codeSize: Int) {
        bitBuffer = bitBuffer or (code shl bitCount)
        bitCount += codeSize
        while (bitCount >= 8) {
            bytes.add((bitBuffer and 0xFF).toByte())
            bitBuffer = bitBuffer ushr 8
            bitCount -= 8
        }
    }

    fun toByteArray(): ByteArray {
        if (bitCount > 0) bytes.add((bitBuffer and 0xFF).toByte())
        return bytes.toByteArray()
    }
}

/** Extracts frames from a source video at a fixed interval to feed GifMaker. */
object GifFromVideo {
    fun create(videoPath: String, outputPath: String, startMs: Long, endMs: Long, fps: Int = 10, outWidth: Int = 320, outHeight: Int = 180) {
        val retriever = MediaMetadataRetriever().apply { setDataSource(videoPath) }
        val gif = GifMaker(outputPath, frameDelayMs = 1000 / fps)
        gif.start(outWidth, outHeight)

        var timeMs = startMs
        val stepMs = 1000L / fps
        while (timeMs < endMs) {
            val frame = retriever.getFrameAtTime(timeMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
            if (frame != null) gif.addFrame(frame)
            timeMs += stepMs
        }

        gif.finish()
        retriever.release()
    }
}
