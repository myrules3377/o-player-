package com.vipplayer.vip

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipText

/** Local access state retained for source compatibility. Ads and ad-based gating are removed. */
data class VipPassState(
    val adsWatchedToday: Int = 0,
    val tier: Int = 0,
    val expiresAtMillis: Long = 0L
) {
    val isActive: Boolean get() = false
    val unlockedToolCount: Int get() = Int.MAX_VALUE
}

object VipPassStore {
    suspend fun read(context: Context): VipPassState = VipPassState()
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun VipPassSheet(state: VipPassState, adStatus: String, onWatchAd: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = VipSurface, contentColor = VipText) {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("O Player — No Ads", color = VipGold, style = MaterialTheme.typography.headlineSmall)
            Text("All advertising and rewarded-ad features have been removed. Your media stays on this device, and Creator Lab tools are available without watching ads.", color = VipMuted)
            TextButton(onClick = onDismiss) { Text("Close", color = VipGold) }
        }
    }
}
