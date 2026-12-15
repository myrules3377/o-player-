package com.vipplayer.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.delay

private data class ThemeOption(val id: String, val name: String, val description: String, val colors: List<Color>, val vip: Boolean = false)

private val themeOptions = listOf(
    ThemeOption("midnight", "Midnight Gold", "AMOLED black with royal gold and cyan", listOf(Color(0xFF000000), Color(0xFFFFD700), Color(0xFF00E5FF))),
    ThemeOption("golden_white", "Golden White 3D", "Pearl white surfaces, champagne gold and layered depth", listOf(Color(0xFFF7F4EC), Color(0xFFB8860B), Color(0xFFD4AF37))),
    ThemeOption("ocean", "Deep Ocean", "Navy blue with icy cyan", listOf(Color(0xFF071521), Color(0xFF00C8E8), Color(0xFF8DEBFF))),
    ThemeOption("carbon", "Carbon Steel", "Graphite surfaces with cool silver", listOf(Color(0xFF101114), Color(0xFFB8C0CC), Color(0xFF67D5FF))),
    ThemeOption("violet", "Cosmic Violet", "Deep violet with lavender glow", listOf(Color(0xFF120B20), Color(0xFFB68CFF), Color(0xFF69D7FF))),
    ThemeOption("crimson", "Crimson Night", "Dark wine with soft ruby accents", listOf(Color(0xFF1A080D), Color(0xFFFF5C78), Color(0xFFFFC0CB))),
    ThemeOption("arctic", "Arctic Ice", "Cool midnight blue and glacier cyan", listOf(Color(0xFF07131B), Color(0xFF9DE7FF), Color(0xFF42C8FF))),
    ThemeOption("forest", "Forest Glow", "Deep forest with fresh green accents", listOf(Color(0xFF08140E), Color(0xFF9CCB75), Color(0xFF7DE0B0))),
    ThemeOption("rose", "Rose Quartz", "Soft rose accents on a dark plum base", listOf(Color(0xFF1A0D15), Color(0xFFFF8FBD), Color(0xFFFFD4E6))),
    ThemeOption("graphite", "Graphite Luxe", "Graphite and champagne accents", listOf(Color(0xFF111315), Color(0xFFE0B86A), Color(0xFF7CC9C2))),
    ThemeOption("neon", "Neon Pulse", "Electric lime and teal on deep black", listOf(Color(0xFF050D12), Color(0xFFB6FF00), Color(0xFF00F5D4))),
    ThemeOption("lavender", "Lavender Dusk", "Calm lavender with sky-blue highlights", listOf(Color(0xFF11101B), Color(0xFFC5B8FF), Color(0xFF8BD8FF))),
    ThemeOption("emerald", "Royal Emerald VIP", "Deep green with luminous mint accents", listOf(Color(0xFF07140F), Color(0xFF35D39A), Color(0xFFB8F5D9)), true),
    ThemeOption("sunset", "Amber Sunset VIP", "Warm charcoal with golden-hour glow", listOf(Color(0xFF17100B), Color(0xFFFFA640), Color(0xFFFFD7A0)), true),
    ThemeOption("obsidian", "Obsidian Elite VIP", "Obsidian black with icy violet shimmer", listOf(Color(0xFF09090D), Color(0xFFE5E7EB), Color(0xFF8B9CFF)), true)
)

@Composable
fun ThemeStoreScreen(selectedTheme: String, unlockedThemes: Set<String>, vipPassState: VipPassState, onSelectTheme: (String) -> Unit, onOpenVipPass: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vipPassState.expiresAtMillis) {
        while (true) { now = System.currentTimeMillis(); delay(1_000) }
    }
    val vipActive = vipPassState.tier > 0 && vipPassState.expiresAtMillis > now
    val freeCount = themeOptions.count { !it.vip }
    val vipCount = themeOptions.count { it.vip }

    LazyColumn(Modifier.fillMaxSize().background(VipBlack), contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(appText("O PLAYER • THEME STUDIO"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(appText("Your style, your player."), color = VipText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(appText("$freeCount free themes • $vipCount VIP themes"), color = VipCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(appText("Every theme changes the complete app palette. VIP themes are included with the 24-hour VIP Pass."), color = VipMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        items(themeOptions, key = { it.id }) { theme ->
            val unlocked = !theme.vip || vipActive || theme.id in unlockedThemes
            val selected = selectedTheme == theme.id
            Surface(Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).border(1.dp, if (selected) VipGold else VipBorder, RoundedCornerShape(20.dp)), color = VipSurfaceRaised, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            theme.colors.forEach { color -> Box(Modifier.size(28.dp).clip(CircleShape).background(color)) }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(appText(if (theme.vip) "VIP PASS" else "FREE"), color = if (theme.vip) VipGold else VipCyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Spacer(Modifier.size(8.dp))
                        if (selected) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = VipGold)
                        else if (!unlocked) Icon(Icons.Default.Lock, contentDescription = "Locked", tint = VipMuted)
                        else if (theme.vip) Icon(Icons.Default.Star, contentDescription = "VIP theme", tint = VipGold)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(appText(theme.name), color = VipText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(appText(theme.description), color = VipMuted, fontSize = 12.sp)
                    }
                    if (unlocked) {
                        Text(appText(if (selected) "CURRENT THEME" else "APPLY THEME"), color = VipCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onSelectTheme(theme.id) }.padding(horizontal = 12.dp, vertical = 9.dp))
                    } else {
                        TextButton(onClick = onOpenVipPass, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = VipGold)
                            Spacer(Modifier.size(8.dp))
                            Text(appText("Unlock all 3 VIP themes with VIP Pass"), color = VipGold, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(VipSurface).padding(14.dp)) {
                Text(appText(if (vipActive) "VIP PASS ACTIVE" else "VIP PASS"), color = VipGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(appText(if (vipActive) "All three VIP themes are unlocked. Your pass expires automatically after 24 hours." else "One completed rewarded ad activates all three VIP themes for 24 hours. Free themes always remain available."), color = VipMuted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 5.dp))
                TextButton(onClick = onOpenVipPass) { Text(if (vipActive) "View VIP Pass" else "Open VIP Pass", color = VipCyan) }
            }
        }
    }
}