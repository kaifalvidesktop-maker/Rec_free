package com.kaifalvi.recfree

import kotlin.math.max
import kotlin.math.min

/**
 * Mixes two 16-bit PCM buffers sample-by-sample with clipping protection.
 * Used only when AudioMode.INTERNAL_PLUS_MICROPHONE is active; for the
 * other modes RecordingEngine feeds a single source straight through.
 */
object AudioMixer {

    fun mix(
        internalBuffer: ShortArray,
        internalVolume: Float,
        micBuffer: ShortArray,
        micVolume: Float
    ): ShortArray {
        val length = min(internalBuffer.size, micBuffer.size)
        val output = ShortArray(length)
        for (i in 0 until length) {
            val mixed = (internalBuffer[i] * internalVolume) + (micBuffer[i] * micVolume)
            output[i] = max(Short.MIN_VALUE.toFloat(), min(Short.MAX_VALUE.toFloat(), mixed)).toInt().toShort()
        }
        return output
    }
}
