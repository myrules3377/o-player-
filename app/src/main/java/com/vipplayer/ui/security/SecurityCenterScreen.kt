package com.vipplayer.ui.security

import com.vipplayer.ui.language.appText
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText

@Composable
fun SecurityCenterScreen(
    appLockEnabled: Boolean,
    decoyModeEnabled: Boolean,
    onAppLockChange: (Boolean) -> Unit,
    onDecoyModeChange: (Boolean) -> Unit,
    onOpenVault: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(VipBlack).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(appText("SECURITY CENTER"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text(appText("Your privacy, your control."), color = VipText, style = MaterialTheme.typography.headlineSmall)
            Text(appText("Manage access and private-space appearance."), color = VipMuted, fontSize = 13.sp)
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SecurityIcon(Icons.Default.Fingerprint, VipCyan)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(appText("Biometric App Lock"), color = VipText, fontWeight = FontWeight.SemiBold)
                        Text(appText("Require fingerprint, face or device credential when supported."), color = VipMuted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                    Switch(checked = appLockEnabled, onCheckedChange = onAppLockChange)
                }
                Text(
                    if (appLockEnabled) "App Lock is enabled on this device." else "App Lock is currently disabled.",
                    color = if (appLockEnabled) VipCyan else VipMuted, fontSize = 11.sp
                )
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SecurityIcon(Icons.Default.VisibilityOff, VipGold)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(appText("Decoy Mode"), color = VipText, fontWeight = FontWeight.SemiBold)
                        Text(appText("Show a simplified, neutral home screen instead of your regular dashboard."), color = VipMuted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                    Switch(checked = decoyModeEnabled, onCheckedChange = onDecoyModeChange)
                }
                Text(
                    if (decoyModeEnabled) "Neutral home view is active." else "Regular home view is active.",
                    color = if (decoyModeEnabled) VipGold else VipMuted, fontSize = 11.sp
                )
            }
        }

        GlassCard(Modifier.fillMaxWidth().clickable(onClick = onOpenVault)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SecurityIcon(Icons.Default.Folder, VipCyan)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(appText("Private Vault"), color = VipText, fontWeight = FontWeight.SemiBold)
                    Text(appText("Open biometric-protected encrypted media storage."), color = VipMuted, fontSize = 11.sp, lineHeight = 16.sp)
                }
                Icon(Icons.Default.Lock, contentDescription = null, tint = VipGold)
            }
        }

        Text(appText("Vault imports are encrypted with AES-GCM using a key held by Android Keystore. Imported items remain inside this app's private storage."),
            color = VipMuted, fontSize = 11.sp, lineHeight = 17.sp
        )
    }
}

@Composable
fun PrivateVaultScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(VipBlack).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(appText("PRIVATE VAULT"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Text(appText("A quieter space for private media."), color = VipText, style = MaterialTheme.typography.headlineSmall)
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(28.dp))
                .background(VipSurfaceRaised).border(1.dp, VipBorder, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(24.dp)) {
                Box(Modifier.size(76.dp).clip(CircleShape).background(VipGold.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = VipGold, modifier = Modifier.size(38.dp))
                }
                Text(appText("Your vault is not set up yet"), color = VipText, fontWeight = FontWeight.Bold)
                Text(appText("This preview shows where protected items will appear. Secure import and encrypted file storage are not enabled in Phase 3."), color = VipMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)
        ) { Text(appText("Back to Security Center"), fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun AppLockGateScreen(onUnlock: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(VipBlack).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        SecurityIcon(Icons.Default.Lock, VipGold)
        Spacer(Modifier.height(22.dp))
        Text(appText("O PLAYER IS LOCKED"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Spacer(Modifier.height(8.dp))
        Text(appText("Confirm it’s you to continue."), color = VipText, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onUnlock, shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)) {
            Icon(Icons.Default.LockOpen, contentDescription = null)
            Text(appText("  Unlock with device security"), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SecurityIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
    }
}
