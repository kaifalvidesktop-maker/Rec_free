package com.kaifalvi.recfree

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner

enum class FacecamShape { CIRCLE, RECTANGLE }

data class FacecamSettings(
    val enabled: Boolean = false,
    val sizeDp: Int = 120,
    val shape: FacecamShape = FacecamShape.CIRCLE,
    val showBorder: Boolean = true
)

/**
 * Optional front-camera overlay (Part 13). This is drawn in our own
 * floating window — it is captured as part of the screen recording like
 * any other on-screen content, since there is no way (and no legitimate
 * need) to make it "invisible to the recording but visible to the user".
 */
class FacecamOverlayManager(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) {
    private var windowManager: WindowManager? = null
    private var previewView: PreviewView? = null
    private var cameraProvider: ProcessCameraProvider? = null

    fun show(settings: FacecamSettings) {
        if (!settings.enabled) return
        if (previewView != null) return // already showing

        windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val sizePx = (settings.sizeDp * context.resources.displayMetrics.density).toInt()

        val view = PreviewView(context).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(sizePx, sizePx)
            clipToOutline = true
            background = if (settings.shape == FacecamShape.CIRCLE) {
                android.graphics.drawable.ShapeDrawable(android.graphics.drawable.shapes.OvalShape())
            } else {
                null
            }
        }
        previewView = view

        val params = WindowManager.LayoutParams(
            sizePx, sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = 24
            y = 24
        }
        windowManager?.addView(view, params)

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            cameraProvider = providerFuture.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
            cameraProvider?.unbindAll()
            cameraProvider?.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview)
        }, ContextCompat.getMainExecutor(context))
    }

    fun hide() {
        cameraProvider?.unbindAll()
        previewView?.let { windowManager?.removeView(it) }
        previewView = null
    }
}
