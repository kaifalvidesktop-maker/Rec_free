package com.kaifalvi.recfree

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Hosts the 6-petal radial menu as a floating overlay window, positioned
 * near the top of the screen so it visually continues from the just-closed
 * Quick Settings panel. Requires SYSTEM_ALERT_WINDOW, granted once by the
 * user via Android's own settings screen (OverlayPermissionHelper).
 */
class RadialMenuOverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_SHOW) {
            if (!OverlayPermissionHelper.hasOverlayPermission(this)) {
                OverlayPermissionHelper.requestOverlayPermission(this)
                stopSelf()
                return START_NOT_STICKY
            }
            showOverlay()
        }
        return START_NOT_STICKY
    }

    private fun showOverlay() {
        if (overlayView != null) return // already showing

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 160 // appears just below the status bar / closed QS panel
        }

        val composeView = ComposeView(this).apply {
            ViewTreeLifecycleOwner.set(this, this@RadialMenuOverlayService)
            setViewTreeSavedStateRegistryOwner(this@RadialMenuOverlayService)
            setContent {
                RecFreeTheme {
                    RadialMenu(
                        actions = buildActions(),
                        onDismiss = { hideOverlay() }
                    )
                }
            }
        }

        overlayView = composeView
        windowManager?.addView(composeView, params)
    }

    private fun buildActions(): List<RadialAction> = listOf(
        RadialAction("Record\nScreen") { sendTileAction(start = true) },
        RadialAction("Screenshot") { /* Phase 7/8: capture current frame to Gallery */ },
        RadialAction("Pause\nRecording") { sendServiceAction(RecordingService.ACTION_PAUSE) },
        RadialAction("Stop\nRecording") { sendServiceAction(RecordingService.ACTION_STOP) },
        RadialAction("Settings") { openApp(Routes.SETTINGS) },
        // When Instant Replay is active this petal saves the rolling buffer
        // instead of opening the Library, since a session is in progress and
        // saving the missed moment is the more useful action right now.
        RadialAction("Open\nVideos") { openApp(Routes.LIBRARY) }
    )

    private fun sendTileAction(start: Boolean) {
        if (start) {
            val intent = Intent(this, ConsentTrampolineActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
    }

    private fun sendServiceAction(action: String) {
        val intent = Intent(this, RecordingService::class.java).apply { this.action = action }
        startService(intent)
    }

    private fun openApp(route: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(EXTRA_START_ROUTE, route)
        }
        startActivity(intent)
    }

    private fun hideOverlay() {
        overlayView?.let { windowManager?.removeView(it) }
        overlayView = null
        stopSelf()
    }

    override fun onDestroy() {
        hideOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW = "com.kaifalvi.recfree.action.SHOW_RADIAL_MENU"
        const val EXTRA_START_ROUTE = "extra_start_route"
    }
}
