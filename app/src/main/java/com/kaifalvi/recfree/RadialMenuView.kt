package com.kaifalvi.recfree

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

data class RadialAction(val label: String, val onSelect: () -> Unit)

/**
 * Renders the 6-petal flower layout: a center RecFree icon surrounded by
 * 6 evenly-spaced action petals. This is drawn inside a SYSTEM_ALERT_WINDOW
 * overlay (see RadialMenuOverlayService) — it cannot be injected into the
 * system Quick Settings panel itself, since Android gives third-party apps
 * no API to do that.
 */
@Composable
fun RadialMenu(
    actions: List<RadialAction>,
    onDismiss: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val animationScale by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "radialMenuBloom"
    )

    // Trigger the bloom animation as soon as this composable enters.
    remember { expanded = true }

    val petalRadius = 130.dp
    val centerSize = 72.dp
    val petalSize = 92.dp

    Box(
        modifier = Modifier
            .size(petalRadius * 2 + petalSize)
            .clickable(onClick = onDismiss), // tap outside a petal dismisses
        contentAlignment = Alignment.Center
    ) {
        actions.forEachIndexed { index, action ->
            val angleDeg = -90.0 + index * (360.0 / actions.size)
            val angleRad = Math.toRadians(angleDeg)
            val offsetX = (petalRadius.value * cos(angleRad)).dp
            val offsetY = (petalRadius.value * sin(angleRad)).dp

            Box(
                modifier = Modifier
                    .offset(x = offsetX, y = offsetY)
                    .scale(animationScale)
                    .size(petalSize)
                    .background(VioletDark.copy(alpha = 0.92f), CircleShape)
                    .clickable {
                        action.onSelect()
                        onDismiss()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(action.label, color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            }
        }

        // Center RecFree icon — tapping it just dismisses the menu.
        Box(
            modifier = Modifier
                .size(centerSize)
                .scale(animationScale)
                .background(VioletMain, CircleShape)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Text("RF", color = Color.White)
        }
    }
}
