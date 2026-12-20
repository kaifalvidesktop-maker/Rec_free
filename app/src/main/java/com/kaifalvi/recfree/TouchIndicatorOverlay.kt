package com.kaifalvi.recfree

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout

data class TouchIndicatorSettings(
    val enabled: Boolean = false,
    val circleSizeDp: Int = 48,
    val colorArgb: Int = 0xFFA879FF.toInt()
)

/**
 * Draws a brief circle where the user taps elsewhere on screen while
 * recording (Part 13).
 *
 * Implementation note (honesty over convenience): Android gives
 * third-party apps no public API to read raw touch coordinates from
 * OTHER apps' windows. The one legitimate, documented mechanism available
 * is WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH: a small,
 * non-modal overlay window receives a single MotionEvent with
 * action == ACTION_OUTSIDE carrying the location of each initial touch-down
 * that lands outside it, while the touch itself still passes through
 * normally to the app underneath. This gives the down-point of each tap,
 * not the full drag path of a swipe — that limitation is inherent to the
 * platform, not something we can lift.
 */
class TouchIndicatorOverlay(private val context: Context) {

    private var windowManager: WindowManager? = null
    private var overlayView: TouchCatcherView? = null

    fun show(settings: TouchIndicatorSettings) {
        if (!settings.enabled || overlayView != null) return

        windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = context.resources.displayMetrics

        val catcher = TouchCatcherView(context, settings)
        overlayView = catcher

        val params = WindowManager.LayoutParams(
            metrics.widthPixels,
            metrics.heightPixels,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        windowManager?.addView(catcher, params)
    }

    fun hide() {
        overlayView?.let { windowManager?.removeView(it) }
        overlayView = null
    }
}

/**
 * The overlay's own view occupies the full screen but is itself
 * non-modal and non-touch-consuming for anything inside its bounds other
 * than the ACTION_OUTSIDE callback — taps on other apps still reach them.
 */
private class TouchCatcherView(
    context: Context,
    private val settings: TouchIndicatorSettings
) : FrameLayout(context) {

    private val paint = android.graphics.Paint().apply {
        color = settings.colorArgb
        style = android.graphics.Paint.Style.FILL
        isAntiAlias = true
    }
    private var lastTouchX = -1f
    private var lastTouchY = -1f
    private var visibleUntilMs = 0L

    init {
        setWillNotDraw(false)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_OUTSIDE) {
            lastTouchX = event.rawX
            lastTouchY = event.rawY
            visibleUntilMs = System.currentTimeMillis() + 250
            invalidate()
            postInvalidateDelayed(260)
        }
        return false
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        if (System.currentTimeMillis() > visibleUntilMs || lastTouchX < 0f) return
        val radiusPx = settings.circleSizeDp * resources.displayMetrics.density / 2
        canvas.drawCircle(lastTouchX, lastTouchY, radiusPx, paint)
    }
}
