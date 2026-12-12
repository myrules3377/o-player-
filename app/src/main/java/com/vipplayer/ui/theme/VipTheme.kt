package com.vipplayer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val VipBlack = Color(0xFF000000)
val VipSurface = Color(0xFF0D0D12)
val VipSurfaceRaised = Color(0xFF17171F)
val VipGold = Color(0xFFFFD700)
val VipAmber = Color(0xFFF5B041)
val VipCyan = Color(0xFF00E5FF)
val VipText = Color(0xFFF5F5F7)
val VipMuted = Color(0xFF9A9AA5)
val VipBorder = Color(0x1FFFFFFF)
val VipGoldGradient = Brush.linearGradient(listOf(VipGold, VipAmber))
val VipCyanGradient = Brush.linearGradient(listOf(VipCyan, Color(0xFF2979FF)))

private val VipDarkColors = darkColorScheme(
    primary = VipGold,
    onPrimary = VipBlack,
    secondary = VipCyan,
    onSecondary = VipBlack,
    background = VipBlack,
    onBackground = VipText,
    surface = VipSurface,
    onSurface = VipText,
    surfaceVariant = VipSurfaceRaised,
    onSurfaceVariant = VipMuted,
    outline = VipBorder
)

@Composable
fun VipPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VipDarkColors,
        typography = MaterialTheme.typography,
        content = content
    )
}
