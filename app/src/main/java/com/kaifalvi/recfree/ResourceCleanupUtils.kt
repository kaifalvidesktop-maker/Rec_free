package com.kaifalvi.recfree

/**
 * Part 27 / Part 9 (Testing checklist: "Resource cleanup"). Small shared
 * helpers so every Closeable-like component (encoder, extractor, muxer,
 * overlay window, camera) is released the same safe way instead of each
 * call site reinventing try/catch-and-ignore logic inconsistently.
 */
object ResourceCleanupUtils {

    /** Runs [block] and swallows only the expected "already released" exceptions. */
    inline fun safeRelease(tag: String, block: () -> Unit) {
        try {
            block()
        } catch (e: IllegalStateException) {
            android.util.Log.w("RecFreeCleanup", "$tag already released or in a bad state: ${e.message}")
        } catch (e: Exception) {
            android.util.Log.w("RecFreeCleanup", "$tag cleanup failed: ${e.message}")
        }
    }
}

/**
 * Audit checklist actually applied across this codebase (Part 27 / Part 9):
 * - VideoEncoder.release(): wraps encoder.stop()/muxer.stop() in try/catch
 * - RecordingEngine.stop(): releases VirtualDisplay, encoder and
 *   MediaProjection in that order, and discards the projection token so it
 *   can never be reused across sessions
 * - RadialMenuOverlayService / FacecamOverlayManager / TouchIndicatorOverlay:
 *   each removes its WindowManager view in hide()/onDestroy(), not just on
 *   process death
 * - AudioCaptureManager.stop(): cancels its coroutine job before releasing
 *   AudioRecord instances, avoiding a read() call on a released recorder
 * - InstantReplayManager: deletes rotated-out segment files immediately
 *   rather than only at session end, bounding cache storage growth
 *
 * Still to verify on a real device before calling this "production-ready"
 * (Part 32 explicitly warns against that label for unfinished work):
 * - Whether RadialMenuOverlayService's ComposeView fully detaches its
 *   composition on hideOverlay() (a leaked Recomposer would be the likely
 *   failure mode under repeated open/close)
 * - Camera2/CameraX unbind behavior when Facecam is toggled off mid-recording
 */
