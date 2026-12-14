package com.vipplayer.ui.theme

import android.app.Activity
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.ads.RewardedThemeAds

private data class ThemeOption(
    val id: String,
    val name: String,
    val description: String,
    val colors: List<Color>,
    val premium: Boolean
)

private val themeOptions = listOf(
    ThemeOption("midnight", "Midnight Gold", "Classic black, gold and cyan", listOf(Color(0xFF000000), Color(0xFFFFD700), Color(0xFF00E5FF)), false),
    ThemeOption("ocean", "Deep Ocean", "Navy blue with icy cyan", listOf(Color(0xFF071521), Color(0xFF00C8E8), Color(0xFF8DEBFF)), false),
    ThemeOption("emerald", "Royal Emerald", "Deep green with mint accents", listOf(Color(0xFF07140F), Color(0xFF35D39A), Color(0xFFB8F5D9)), true),
    ThemeOption("sunset", "Amber Sunset", "Warm charcoal with amber glow", listOf(Color(0xFF17100B), Color(0xFFFFA640), Color(0xFFFFD7A0)), true)
)

@Composable
fun ThemeStoreScreen(
    selectedTheme: String,
    unlockedThemes: Set<String>,
    adStatus: String,
    onSelectTheme: (String) -> Unit,
    onWatchRewardedAd: (String) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(context) {
        (context as? Activity)?.let(RewardedThemeAds::preload)
    }
    val adBusy = adStatus.startsWith("Loading rewarded ad") ||
        adStatus.startsWith("Showing rewarded ad") || adStatus.startsWith("Reward earned")

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(VipBlack),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("O PLAYER • THEME STUDIO", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("Your style, your player.", color = VipText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("2 themes are free. The other 2 unlock with one optional rewarded ad each.", color = VipMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        items(themeOptions.size) { index ->
            val theme = themeOptions[index]
            val unlocked = !theme.premium || theme.id in unlockedThemes
            val selected = selectedTheme == theme.id
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .border(1.dp, if (selected) VipGold else VipBorder, RoundedCornerShape(20.dp)),
                color = VipSurfaceRaised,
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            theme.colors.forEach { color ->
                                Box(Modifier.size(28.dp).clip(CircleShape).background(color))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(if (theme.premium) "ONE AD" else "FREE", color = if (theme.premium) VipGold else VipCyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Spacer(Modifier.size(8.dp))
                        if (selected) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = VipGold)
                        else if (!unlocked) Icon(Icons.Default.Lock, contentDescription = "Locked", tint = VipMuted)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(theme.name, color = VipText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(theme.description, color = VipMuted, fontSize = 12.sp)
                    }
                    if (unlocked) {
                        Text(
                            if (selected) "CURRENT THEME" else "APPLY THEME",
                            color = VipCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectTheme(theme.id) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (adBusy) VipSurface else VipBlack)
                                .clickable(enabled = !adBusy) { onWatchRewardedAd(theme.id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, tint = if (adBusy) VipMuted else VipGold)
                            Spacer(Modifier.size(9.dp))
                            Text(
                                if (adBusy) "Please wait…" else "Watch ad to unlock",
                                color = if (adBusy) VipMuted else VipGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(VipSurface).padding(14.dp)) {
                Text("Optional unlock", color = VipGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(5.dp))
                Text(adStatus.ifBlank { "Choose a locked theme and watch one rewarded ad. Free themes never require ads." }, color = VipMuted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text("Rewarded ads are provided by Google AdMob when eligible inventory is available.", color = VipMuted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
    }
}
