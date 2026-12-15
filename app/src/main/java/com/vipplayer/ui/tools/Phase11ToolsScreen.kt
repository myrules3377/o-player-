package com.vipplayer.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.ui.language.appText
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText
import com.vipplayer.vip.VipPassState

@Composable
fun Phase11ToolsScreen(
    vipPassState: VipPassState,
    onOpenVipPass: () -> Unit,
    onOpenVault: () -> Unit,
    onRequestRewardUnlock: (Int) -> Unit = { onOpenVipPass() }
) {
    var showPhase12 by remember { mutableStateOf(false) }
    if (showPhase12) {
        Phase12ToolsScreen(vipPassState = vipPassState, onBack = { showPhase12 = false }, onOpenVipPass = onOpenVipPass, onRequestRewardUnlock = onRequestRewardUnlock)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(VipBlack),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(appText("PHASE 11 • MEDIA VAULT"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                Text(appText("1 verified tool"), color = VipText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(appText("Seven unfinished tools are hidden rather than presented as working. The available vault supports local encryption and secure deletion; media restore/export is not yet available."), color = VipMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenVault),
                color = VipSurface,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VipGold.copy(alpha = .35f))
            ) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.Lock, contentDescription = null, tint = VipCyan)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(appText("Private encrypted vault"), color = VipText, fontWeight = FontWeight.SemiBold)
                        Text(appText("Import media and encrypt it locally using Android Keystore. You can review item count and delete encrypted files."), color = VipMuted, fontSize = 11.sp, lineHeight = 16.sp)
                        Text(appText("OPEN VAULT"), color = VipCyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    }
                }
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { showPhase12 = true },
                color = VipSurfaceRaised,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VipBorder)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(appText("PHASE 12 • TOOLS 10–18"), color = VipCyan, fontWeight = FontWeight.Bold)
                    Text(appText("Open the next creator tools workspace."), color = VipMuted, fontSize = 12.sp)
                }
            }
        }
    }
}
