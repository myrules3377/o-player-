package com.vipplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

data class VipPalette(val black: Color, val surface: Color, val surfaceRaised: Color, val gold: Color, val amber: Color, val cyan: Color, val text: Color, val muted: Color, val border: Color)

private val Midnight = VipPalette(Color(0xFF000000), Color(0xFF0D0D12), Color(0xFF17171F), Color(0xFFFFD700), Color(0xFFF5B041), Color(0xFF00E5FF), Color(0xFFF5F5F7), Color(0xFF9A9AA5), Color(0x1FFFFFFF))
private val GoldenWhite = VipPalette(Color(0xFFF7F4EC), Color(0xFFFFFCF5), Color(0xFFFFFFFF), Color(0xFFB8860B), Color(0xFFD4AF37), Color(0xFF2A8790), Color(0xFF29251D), Color(0xFF756D5D), Color(0x338D6B20))
private val Ocean = VipPalette(Color(0xFF071521), Color(0xFF0B2232), Color(0xFF123348), Color(0xFF00C8E8), Color(0xFF49B8D0), Color(0xFF8DEBFF), Color(0xFFF0FBFF), Color(0xFF9AB8C5), Color(0x3338CBEA))
private val Carbon = VipPalette(Color(0xFF101114), Color(0xFF191B20), Color(0xFF252831), Color(0xFFB8C0CC), Color(0xFF8F9AAA), Color(0xFF67D5FF), Color(0xFFF4F6FA), Color(0xFFA1A8B3), Color(0x338C9AAA))
private val Violet = VipPalette(Color(0xFF120B20), Color(0xFF1D1230), Color(0xFF2C1B45), Color(0xFFB68CFF), Color(0xFFD0AEFF), Color(0xFF69D7FF), Color(0xFFF8F1FF), Color(0xFFB5A4C9), Color(0x33B68CFF))
private val Crimson = VipPalette(Color(0xFF1A080D), Color(0xFF2A1019), Color(0xFF3A1924), Color(0xFFFF5C78), Color(0xFFFF9A8B), Color(0xFFFFC0CB), Color(0xFFFFF2F4), Color(0xFFC5A0A8), Color(0x33FF5C78))
private val Arctic = VipPalette(Color(0xFF07131B), Color(0xFF0D202B), Color(0xFF163342), Color(0xFF9DE7FF), Color(0xFFB7F1FF), Color(0xFF42C8FF), Color(0xFFF1FBFF), Color(0xFFA0BBC8), Color(0x339DE7FF))
private val Forest = VipPalette(Color(0xFF08140E), Color(0xFF102219), Color(0xFF1B3325), Color(0xFF9CCB75), Color(0xFFB9DB91), Color(0xFF7DE0B0), Color(0xFFF3FFF4), Color(0xFFA7BDAA), Color(0x339CCB75))
private val Rose = VipPalette(Color(0xFF1A0D15), Color(0xFF291522), Color(0xFF3A2030), Color(0xFFFF8FBD), Color(0xFFFFB3CF), Color(0xFFFFD4E6), Color(0xFFFFF4F8), Color(0xFFC7A6B4), Color(0x33FF8FBD))
private val Graphite = VipPalette(Color(0xFF111315), Color(0xFF1B1F22), Color(0xFF292F33), Color(0xFFE0B86A), Color(0xFFF0D39A), Color(0xFF7CC9C2), Color(0xFFF5F5F2), Color(0xFFA7AAA7), Color(0x33E0B86A))
private val Neon = VipPalette(Color(0xFF050D12), Color(0xFF0A1920), Color(0xFF102832), Color(0xFFB6FF00), Color(0xFFD8FF69), Color(0xFF00F5D4), Color(0xFFF1FFF9), Color(0xFF9DBBB3), Color(0x33B6FF00))
private val Lavender = VipPalette(Color(0xFF11101B), Color(0xFF1D1B2C), Color(0xFF2B2940), Color(0xFFC5B8FF), Color(0xFFE0D8FF), Color(0xFF8BD8FF), Color(0xFFF8F6FF), Color(0xFFB3AEC8), Color(0x33C5B8FF))
private val Emerald = VipPalette(Color(0xFF07140F), Color(0xFF0C2118), Color(0xFF153528), Color(0xFF35D39A), Color(0xFF8BE0B9), Color(0xFFB8F5D9), Color(0xFFF1FFF8), Color(0xFF9DBBAE), Color(0x3335D39A))
private val Sunset = VipPalette(Color(0xFF17100B), Color(0xFF24180F), Color(0xFF352317), Color(0xFFFFA640), Color(0xFFFFC06B), Color(0xFFFFD7A0), Color(0xFFFFF8F0), Color(0xFFC1A995), Color(0x33FFA640))
private val Obsidian = VipPalette(Color(0xFF09090D), Color(0xFF15151D), Color(0xFF22222D), Color(0xFFE5E7EB), Color(0xFFB9C1D0), Color(0xFF8B9CFF), Color(0xFFF7F7FC), Color(0xFFA5A7B5), Color(0x338B9CFF))

private val LocalVipPalette = compositionLocalOf { GoldenWhite }
val VipBlack: Color @Composable get() = LocalVipPalette.current.black
val VipSurface: Color @Composable get() = LocalVipPalette.current.surface
val VipSurfaceRaised: Color @Composable get() = LocalVipPalette.current.surfaceRaised
val VipGold: Color @Composable get() = LocalVipPalette.current.gold
val VipAmber: Color @Composable get() = LocalVipPalette.current.amber
val VipCyan: Color @Composable get() = LocalVipPalette.current.cyan
val VipText: Color @Composable get() = LocalVipPalette.current.text
val VipMuted: Color @Composable get() = LocalVipPalette.current.muted
val VipBorder: Color @Composable get() = LocalVipPalette.current.border
val VipGoldGradient: Brush @Composable get() = Brush.linearGradient(listOf(VipGold, VipAmber))
val VipCyanGradient: Brush @Composable get() = Brush.linearGradient(listOf(VipCyan, Color(0xFF2979FF)))

@Composable
fun VipPlayerTheme(themeId: String = "golden_white", content: @Composable () -> Unit) {
    val palette = when (themeId) {
        "golden_white" -> GoldenWhite
        "midnight" -> Midnight
        "ocean" -> Ocean
        "carbon" -> Carbon
        "violet" -> Violet
        "crimson" -> Crimson
        "arctic" -> Arctic
        "forest" -> Forest
        "rose" -> Rose
        "graphite" -> Graphite
        "neon" -> Neon
        "lavender" -> Lavender
        "emerald" -> Emerald
        "sunset" -> Sunset
        "obsidian" -> Obsidian
        else -> GoldenWhite
    }
    val onAccent = if (palette.black.luminance() > 0.5f) palette.text else palette.black
    val colors = androidx.compose.material3.lightColorScheme(primary = palette.gold, onPrimary = onAccent, secondary = palette.cyan, onSecondary = onAccent, background = palette.black, onBackground = palette.text, surface = palette.surface, onSurface = palette.text, surfaceVariant = palette.surfaceRaised, onSurfaceVariant = palette.muted, outline = palette.border)
    CompositionLocalProvider(LocalVipPalette provides palette) {
        MaterialTheme(colorScheme = colors, typography = VipTypography, content = content)
    }
}
