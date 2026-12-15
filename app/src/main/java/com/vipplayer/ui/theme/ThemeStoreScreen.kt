package com.vipplayer.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.vip.VipPassState
import com.vipplayer.ui.language.appText

private data class ThemeOption(val id: String, val name: String, val description: String, val colors: List<Color>)
private val themeOptions = listOf(
    ThemeOption("golden_white", "Golden White 3D", "Pearl white, champagne gold and layered depth", listOf(Color(0xFFF7F4EC), Color(0xFFB8860B), Color(0xFFD4AF37))),
    ThemeOption("midnight", "Midnight Gold", "AMOLED black with royal gold and cyan", listOf(Color(0xFF000000), Color(0xFFFFD700), Color(0xFF00E5FF))),
    ThemeOption("ocean", "Deep Ocean", "Navy blue with icy cyan", listOf(Color(0xFF071521), Color(0xFF00C8E8), Color(0xFF8DEBFF))),
    ThemeOption("carbon", "Carbon Steel", "Graphite surfaces with cool silver", listOf(Color(0xFF101114), Color(0xFFB8C0CC), Color(0xFF67D5FF))),
    ThemeOption("violet", "Cosmic Violet", "Deep violet with lavender glow", listOf(Color(0xFF120B20), Color(0xFFB68CFF), Color(0xFF69D7FF))),
    ThemeOption("crimson", "Crimson Night", "Dark wine with ruby accents", listOf(Color(0xFF1A080D), Color(0xFFFF5C78), Color(0xFFFFC0CB))),
    ThemeOption("arctic", "Arctic Ice", "Cool midnight blue and glacier cyan", listOf(Color(0xFF07131B), Color(0xFF9DE7FF), Color(0xFF42C8FF))),
    ThemeOption("forest", "Forest Glow", "Deep forest with fresh green accents", listOf(Color(0xFF08140E), Color(0xFF9CCB75), Color(0xFF7DE0B0))),
    ThemeOption("rose", "Rose Quartz", "Soft rose accents on dark plum", listOf(Color(0xFF1A0D15), Color(0xFFFF8FBD), Color(0xFFFFD4E6))),
    ThemeOption("graphite", "Graphite Luxe", "Graphite and champagne accents", listOf(Color(0xFF111315), Color(0xFFE0B86A), Color(0xFF7CC9C2))),
    ThemeOption("neon", "Neon Pulse", "Electric lime and teal", listOf(Color(0xFF050D12), Color(0xFFB6FF00), Color(0xFF00F5D4))),
    ThemeOption("lavender", "Lavender Dusk", "Lavender with sky-blue highlights", listOf(Color(0xFF11101B), Color(0xFFC5B8FF), Color(0xFF8BD8FF))),
    ThemeOption("emerald", "Royal Emerald", "Deep green with mint accents", listOf(Color(0xFF07140F), Color(0xFF35D39A), Color(0xFFB8F5D9))),
    ThemeOption("sunset", "Amber Sunset", "Warm charcoal with golden-hour glow", listOf(Color(0xFF17100B), Color(0xFFFFA640), Color(0xFFFFD7A0))),
    ThemeOption("obsidian", "Obsidian Elite", "Obsidian black with icy violet shimmer", listOf(Color(0xFF09090D), Color(0xFFE5E7EB), Color(0xFF8B9CFF)))
)

@Composable
fun ThemeStoreScreen(selectedTheme: String, unlockedThemes: Set<String>, vipPassState: VipPassState, onSelectTheme: (String) -> Unit, onOpenVipPass: () -> Unit = {}, onRequestRewardUnlock: (String) -> Unit = { onOpenVipPass() }) {
    LazyColumn(Modifier.fillMaxSize().background(VipBlack), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(appText("O PLAYER • THEME STUDIO"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp); Text(appText("Your style, your player."), color = VipText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold); Text(appText("7 free themes • 8 premium themes • 24-hour ad unlocks"), color = VipCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) } }
        items(themeOptions, key = { it.id }) { theme ->
            val selected = selectedTheme == theme.id
            Surface(Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).border(1.dp, if (selected) VipGold else VipBorder, RoundedCornerShape(20.dp)).clickable { if (vipPassState.isThemeUnlocked(theme.id)) onSelectTheme(theme.id) else onRequestRewardUnlock(theme.id) }, color = VipSurfaceRaised, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { theme.colors.forEach { color -> Box(Modifier.size(28.dp).clip(CircleShape).background(color)) }; Spacer(Modifier.weight(1f)); Text(if (selected) "CURRENT THEME" else if (vipPassState.isThemeUnlocked(theme.id)) "AVAILABLE" else "WATCH AD • 24H", color = if (selected) VipGold else VipCyan, fontSize = 10.sp, fontWeight = FontWeight.Black) }
                    Text(appText(theme.name), color = VipText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(appText(theme.description), color = VipMuted, fontSize = 12.sp)
                    Text(appText(if (selected) "APPLIED" else if (vipPassState.isThemeUnlocked(theme.id)) "APPLY THEME" else "UNLOCK WITH REWARDED AD"), color = VipCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }
}