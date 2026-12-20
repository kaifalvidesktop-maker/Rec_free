package com.kaifalvi.recfree

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Wraps Android's MediaProjectionManager. This class NEVER attempts to
 * auto-confirm, hide, or skip the system "Start now" consent dialog —
 * that dialog is shown and dismissed entirely by Android itself.
 *
 * A granted projection token is valid only for the current recording
 * session. Once the user fully stops recording, the token is discarded
 * and a brand-new consent request is required for the next session —
 * this is enforced by the OS, not by us.
 */
class MediaProjectionManagerHelper(context: Context) {

    private val projectionManager =
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

    /** Intent that, when launched for result, shows Android's own consent UI. */
    fun createConsentIntent(): Intent = projectionManager.createScreenCaptureIntent()

    fun getProjectionManager(): MediaProjectionManager = projectionManager
}

/**
 * Transparent, no-UI-of-our-own activity whose only job is to launch the
 * system consent dialog and forward the result to RecordingService.
 *
 * Required because MediaProjection consent can only be requested from an
 * Activity context — a Quick Settings Tile cannot show it directly.
 */
class ConsentTrampolineActivity : ComponentActivity() {

    private lateinit var helper: MediaProjectionManagerHelper

    private val consentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            // User tapped "Start now" on Android's own dialog. We did not
            // simulate this click — it is a real user interaction.
            RecordingService.start(
                context = this,
                resultCode = result.resultCode,
                data = result.data!!
            )
        }
        // If the user cancels or denies, we simply do nothing further —
        // no retry loop, no re-prompting tricks.
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        helper = MediaProjectionManagerHelper(this)
        consentLauncher.launch(helper.createConsentIntent())
    }
}
