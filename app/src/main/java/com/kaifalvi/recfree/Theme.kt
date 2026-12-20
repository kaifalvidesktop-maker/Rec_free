package com.kaifalvi.recfree

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Palette from spec Part 21
val BgMain = Color(0xFF050505)
val BgSecondary = Color(0xFF0B0B10)
val CardBg = Color(0xFF14121C)
val VioletMain = Color(0xFF7138D8)
val VioletDark = Color(0xFF35145F)
val VioletLight = Color(0xFFA879FF)
val VioletPressed = Color(0xFFC5A5FF)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFA6A0B2)

private val RecFreeColorScheme = darkColorScheme(
    primary = VioletMain,
    onPrimary = TextPrimary,
    primaryContainer = VioletDark,
    secondary = VioletLight,
    background = BgMain,
    onBackground = TextPrimary,
    surface = CardBg,
    onSurface = TextPrimary,
    surfaceVariant = BgSecondary,
    onSurfaceVariant = TextSecondary
)

private val RecFreeTypography = Typography(
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = TextPrimary),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, color = TextPrimary),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, color = TextSecondary)
)

@Composable
fun RecFreeTheme(
    useDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // RecFree is always dark per design spec, regardless of system theme.
    MaterialTheme(
        colorScheme = RecFreeColorScheme,
        typography = RecFreeTypography,
        content = content
    )
}
