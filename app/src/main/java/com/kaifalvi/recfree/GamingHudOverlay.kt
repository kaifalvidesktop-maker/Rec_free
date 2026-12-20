package com.kaifalvi.recfree

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Lightweight HUD content (Part 9 / Part 12). Rendered inside the same
 * kind of floating overlay window used by the radial menu — kept visually
 * minimal so it doesn't distract from gameplay, and reads only from
 * RecordingHealthMonitor's cheap polling, never adding its own per-frame cost.
 */
@Composable
fun GamingHud(status: HealthStatus) {
    Column(
        modifier = Modifier
            .background(BgSecondary.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        Text("${status.currentFps} / ${status.targetFps} fps", color = TextPrimary)
        Text("Dropped: ${status.droppedFrames}", color = TextSecondary)
        Text(formatBitrateLabel(status.currentBitrate), color = TextSecondary)
        Text(formatDurationLabel(status.durationSeconds), color = TextSecondary)
        status.warnings.forEach { warning ->
            Text("⚠ $warning", color = VioletLight)
        }
    }
}

private fun formatBitrateLabel(bitrate: Int): String =
    if (bitrate <= 0) "Bitrate: —" else "Bitrate: ${bitrate / 1000} kbps"

private fun formatDurationLabel(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format(java.util.Locale.US, "%02d:%02d", m, s)
}
