package com.vipplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

data class VipPalette(
    val black: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val gold: Color,
    val amber: Color,
    val cyan: Color,
    val text: Color,
    val muted: Color,
    val border: Color
)

private val Midnight = VipPalette(Color(0xFF000000), Color(0xFF0D0D12), Color(0xFF17171F), Color(0xFFFFD700), Color(0xFFF5B041), Color(0xFF00E5FF), Color(0xFFF5F5F7), Color(0xFF9A9AA5), Color(0x1FFFFFFF))
private val Ocean = VipPalette(Color(0xFF071521), Color(0xFF0B2232), Color(0xFF123348), Color(0xFF00C8E8), Color(0xFF49B8D0), Color(0xFF8DEBFF), Color(0xFFF0FBFF), Color(0xFF9AB8C5), Color(0x3338CBEA))
private val Emerald = VipPalette(Color(0xFF07140F), Color(0xFF0C2118), Color(0xFF153528), Color(0xFF35D39A), Color(0xFF8BE0B9), Color(0xFFB8F5D9), Color(0xFFF1FFF8), Color(0xFF9DBBAE), Color(0x3335D39A))
private val Sunset = VipPalette(Color(0xFF17100B), Color(0xFF24180F), Color(0xFF352317), Color(0xFFFFA640), Color(0xFFFFC06B), Color(0xFFFFD7A0), Color(0xFFFFF8F0), Color(0xFFC1A995), Color(0x33FFA640))

private val LocalVipPalette = compositionLocalOf { Midnight }
val VipBlack: Color\n    @Composable get() = LocalVipPalette.current.black
val VipSurface: Color\n    @Composable get() = LocalVipPalette.current.surface
val VipSurfaceRaised: Color\n    @Composable get() = LocalVipPalette.current.surfaceRaised
val VipGold: Color\n    @Composable get() = LocalVipPalette.current.gold
val VipAmber: Color\n    @Composable get() = LocalVipPalette.current.amber
val VipCyan: Color\n    @Composable get() = LocalVipPalette.current.cyan
val VipText: Color\n    @Composable get() = LocalVipPalette.current.text
val VipMuted: Color\n    @Composable get() = LocalVipPalette.current.muted
val VipBorder: Color\n    @Composable get() = LocalVipPalette.current.border
val VipGoldGradient: Brush\n    @Composable get() = Brush.linearGradient(listOf(VipGold, VipAmber))
val VipCyanGradient: Brush\n    @Composable get() = Brush.linearGradient(listOf(VipCyan, Color(0xFF2979FF)))

@Composable
fun VipPlayerTheme(themeId: String = "midnight", content: @Composable () -> Unit) {
    val palette = when (themeId) {
        "ocean" -> Ocean
        "emerald" -> Emerald
        "sunset" -> Sunset
        else -> Midnight
    }
    val colors = darkColorScheme(
        primary = palette.gold,
        onPrimary = palette.black,
        secondary = palette.cyan,
        onSecondary = palette.black,
        background = palette.black,
        onBackground = palette.text,
        surface = palette.surface,
        onSurface = palette.text,
        surfaceVariant = palette.surfaceRaised,
        onSurfaceVariant = palette.muted,
        outline = palette.border
    )
    CompositionLocalProvider(LocalVipPalette provides palette) {
        MaterialTheme(colorScheme = colors, typography = VipTypography, content = content)
    }
}
