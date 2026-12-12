package com.vipplayer.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText
import com.vipplayer.vip.Phase11Access
import com.vipplayer.vip.VipPassState

private data class Phase11Tool(val id: Int, val name: String, val detail: String, val requiredTier: Int)

private val tools = listOf(
    Phase11Tool(1, "Floating popup video", "Play a video in a movable picture-in-picture window.", 1),
    Phase11Tool(2, "8D audio", "Spatial-style stereo movement effect for supported audio playback.", 1),
    Phase11Tool(3, "Local Status & Saved Media", "Quick access to locally saved status media and device media.", 1),
    Phase11Tool(4, "30-second Status Cutter", "Create a short status-ready clip or animated preview.", 1),
    Phase11Tool(5, "Calculator Vault", "Open the protected private vault through its PIN entry.", 1),
    Phase11Tool(6, "Lyrics Card PNG", "Create a shareable lyric artwork card.", 1),
    Phase11Tool(7, "External audio dubbing", "Load an external audio track and adjust synchronization.", 2),
    Phase11Tool(8, "Dialogue booster", "Improve speech audibility during supported playback.", 2),
    Phase11Tool(9, "Dual video split screen", "Compare two videos side by side.", 2)
)

@Composable
fun Phase11ToolsScreen(
    vipPassState: VipPassState,
    onOpenVipPass: () -> Unit,
    onOpenVault: () -> Unit
) {
    var selected by remember { mutableStateOf<Phase11Tool?>(null) }
    var showPhase12 by remember { mutableStateOf(false) }
    var showPartOne by remember { mutableStateOf(false) }\n    var showPartTwo by remember { mutableStateOf(false) }
    if (showPartOne) {
        Phase11PartOneScreen(vipPassState = vipPassState, onOpenVipPass = onOpenVipPass, onBack = { showPartOne = false })
        return
    }
    if (showPartTwo) {\n        Phase11PartTwoScreen(vipPassState = vipPassState, onOpenVipPass = onOpenVipPass, onBack = { showPartTwo = false })\n        return\n    }\n    if (showPhase12) {
        Phase12ToolsScreen(vipPassState = vipPassState, onBack = { showPhase12 = false }, onOpenVipPass = onOpenVipPass)
        return
    }
    val unlocked = Phase11Access.remainingTools(vipPassState)
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(VipBlack),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("PHASE 11 • VIP MEDIA LAB", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                Text("Phase 11 • 2 parts / 9 tools", color = VipText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("$unlocked of 9 tools currently unlocked by your active pass. Part 1 contains tools 1–4; Part 2 contains tools 5–9.", color = VipMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { showPartOne = true },
                color = VipSurfaceRaised,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VipGold.copy(alpha = .45f))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("PART 1 • TOOLS 1–4", color = VipGold, fontWeight = FontWeight.Bold)
                    Text("Floating video, spatial audio, saved media and clip cutter", color = VipMuted, fontSize = 12.sp)
                }
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenVipPass),
                color = VipSurfaceRaised,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VipBorder)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Unlock VIP Pass", color = VipGold, fontWeight = FontWeight.Bold)
                    Text("Watch rewarded ads to unlock tools for 24 hours.", color = VipMuted, fontSize = 12.sp)
                }
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { showPhase12 = true },
                color = VipSurfaceRaised,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VipCyan.copy(alpha = .35f))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("PHASE 12 • TOOLS 10–18", color = VipCyan, fontWeight = FontWeight.Bold)
                    Text("Open the next creator tools workspace", color = VipMuted, fontSize = 12.sp)
                }
            }
        }
        items(tools) { tool ->
            val allowed = Phase11Access.isUnlocked(tool.id, vipPassState)
            Surface(
                modifier = Modifier.fillMaxWidth().clickable {
                    if (!allowed) onOpenVipPass() else if (tool.id <= 4) showPartOne = true else showPartTwo = true
                },
                color = VipSurface,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (allowed) VipGold.copy(alpha = .35f) else VipBorder)
            ) {
                Row(Modifier.padding(15.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.material3.Icon(
                        imageVector = if (allowed) Icons.Default.LockOpen else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (allowed) VipCyan else VipMuted
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("%02d  %s".format(tool.id, tool.name), color = VipText, fontWeight = FontWeight.SemiBold)
                        Text(tool.detail, color = VipMuted, fontSize = 11.sp, lineHeight = 16.sp)
                        Text(if (allowed) "PASS ACTIVE" else "TIER ${tool.requiredTier} REQUIRED", color = if (allowed) VipCyan else VipGold, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    }
                }
            }
        }
    }
    selected?.let { tool ->
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = VipSurface,
            title = { Text(tool.name, color = VipGold) },
            text = {
                Text(
                    when (tool.id) {
                        5 -> "Vault access is routed to the existing security screen. Note: the current Vault screen is a preview; encrypted media storage is not yet implemented."
                        else -> "This tool is listed in the Phase 11 workspace, but its media-processing implementation is not yet available in this build. It will not be shown as working until its real operation and export path are implemented."
                    },
                    color = VipText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    selected = null
                    if (tool.id == 5) onOpenVault()
                }) { Text(if (tool.id == 5) "Open Vault" else "Close", color = VipCyan) }
            },
            dismissButton = {
                if (tool.id != 5) TextButton(onClick = { selected = null }) { Text("Close", color = VipMuted) }
            }
        )
    }
}
