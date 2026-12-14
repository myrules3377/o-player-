package com.vipplayer.vip

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vipplayer.BuildConfig
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

private val Context.vipPassDataStore by preferencesDataStore(name = "oplayer_vip_pass")

data class VipPassState(
    val adsWatchedToday: Int = 0,
    val tier: Int = 0,
    val expiresAtMillis: Long = 0L
) {
    val isActive: Boolean get() = tier > 0 && expiresAtMillis > System.currentTimeMillis()
    val unlockedToolCount: Int get() = if (isActive) 30 else 0
}

object VipPassStore {
    private val adsKey = intPreferencesKey("ads_watched_today")
    private val dateKey = stringPreferencesKey("ads_watch_date")
    private val tierKey = intPreferencesKey("active_tier")
    private val expiryKey = longPreferencesKey("expires_at_millis")

    suspend fun read(context: Context): VipPassState {
        val preferences = context.vipPassDataStore.data.first()
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        val count = if (preferences[dateKey] == today) (preferences[adsKey] ?: 0) else 0
        val expiry = preferences[expiryKey] ?: 0L
        val storedTier = (preferences[tierKey] ?: 0).coerceIn(0, 4)
        // Migrate any still-active legacy pass to the new single-ad full-access policy.
        val tier = if (expiry > System.currentTimeMillis() && storedTier > 0) 4 else 0
        return VipPassState(count.coerceIn(0, 5), tier, expiry)
    }

    suspend fun recordVerifiedReward(context: Context): VipPassState {
        val now = System.currentTimeMillis()
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        val nextExpiry = now + 24L * 60L * 60L * 1000L
        context.vipPassDataStore.edit { preferences ->
            // One completed rewarded ad grants all ad-supported creator tools for 24 hours.
            // Failed or dismissed ads never call this function and cannot change progress.
            preferences[adsKey] = 1
            preferences[dateKey] = today
            preferences[tierKey] = 4
            preferences[expiryKey] = nextExpiry
        }
        return VipPassState(1, 4, nextExpiry)
    }
}

object RewardedVipPassAds {
    private const val TAG = "OPlayerVipAds"
    private var isLoading = false
    private var isShowing = false

    fun show(activity: Activity, onRewardEarned: () -> Unit, onStatus: (String) -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) {
            onStatus("Ad cancel ho gaya: screen active nahi hai.")
            return
        }
        if (isLoading || isShowing) return
        isLoading = true
        onStatus("Rewarded ad load ho raha hai…")
        try {
            RewardedAd.load(activity, BuildConfig.REWARDED_AD_UNIT_ID, AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        isLoading = false
                        if (activity.isFinishing || activity.isDestroyed) {
                            onStatus("Ad cancel ho gaya: screen band ho rahi hai.")
                            return
                        }
                        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                            override fun onAdDismissedFullScreenContent() {
                                isShowing = false
                                onStatus("Ad band ho gaya. Reward sirf successful completion par milta hai.")
                            }
                            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                                isShowing = false
                                Log.w(TAG, "Ad show failed: code=${error.code}, domain=${error.domain}, message=${error.message}")
                                onStatus("Ad show nahi ho saka. Dobara try karein.")
                            }
                        }
                        try {
                            isShowing = true
                            ad.show(activity) {
                                onRewardEarned()
                                onStatus("Reward verify ho gaya.")
                            }
                        } catch (error: Exception) {
                            isShowing = false
                            Log.e(TAG, "Unable to show rewarded ad", error)
                            onStatus("Ad start nahi ho saka. Dobara try karein.")
                        }
                    }
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoading = false
                        Log.w(TAG, "Ad load failed: code=${error.code}, domain=${error.domain}, message=${error.message}, response=${error.responseInfo}")
                        val reason = if (error.code == 3) "NO_FILL: Google ne is request ke liye ad inventory nahi di." else "Ad filhal available nahi."
                        onStatus("$reason Aapki progress safe hai; baad mein dobara try karein.")
                    }
                })
        } catch (error: Exception) {
            isLoading = false
            Log.e(TAG, "Rewarded ad request could not start", error)
            onStatus("Ad request start nahi ho saki. Aapki progress safe hai.")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VipPassSheet(
    state: VipPassState,
    adStatus: String,
    onWatchAd: () -> Unit,
    onDismiss: () -> Unit
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.expiresAtMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val activeTier = if (state.expiresAtMillis > now) state.tier else 0
    val remaining = (state.expiresAtMillis - now).coerceAtLeast(0L)
    val hours = remaining / 3_600_000L
    val minutes = (remaining % 3_600_000L) / 60_000L
    val progress = if (activeTier > 0) 1f else 0f
    val adBusy = adStatus.startsWith("Rewarded ad load") || adStatus.startsWith("Ad show")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = VipSurface,
        contentColor = VipText,
        dragHandle = {
            Surface(
                Modifier.padding(top = 10.dp),
                color = VipMuted.copy(alpha = 0.45f),
                shape = RoundedCornerShape(50)
            ) { Spacer(Modifier.size(width = 38.dp, height = 4.dp)) }
        }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("DIAMOND VIP PASS", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("Unlock your Pro tools", color = VipText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("One completed rewarded ad unlocks all ad-supported creator tools for 24 hours. Basic playback and free tools always stay free.", color = VipMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
            Surface(
                color = VipSurfaceRaised,
                shape = RoundedCornerShape(22.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VipBorder)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("VIP access", color = VipText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(if (activeTier > 0) "UNLOCKED" else "1 AD TO UNLOCK", color = VipCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = VipGold,
                        trackColor = VipBlack,
                        drawStopIndicator = {}
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeTier > 0) androidx.compose.material3.Icon(Icons.Default.LockOpen, null, tint = VipGold)
                        else androidx.compose.material3.Icon(Icons.Default.Lock, null, tint = VipMuted)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            if (activeTier > 0) "Tier $activeTier active • $hours h $minutes m remaining" else "No active VIP pass",
                            color = if (activeTier > 0) VipGold else VipMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Surface(
                color = VipSurfaceRaised,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VipBorder)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("All creator tools • 24 hours", color = VipText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("One rewarded ad. No multi-ad tiers.", color = VipMuted, fontSize = 11.sp)
                    }
                    Text("1 AD", color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
            Button(
                onClick = onWatchAd,
                enabled = activeTier == 0 && !adBusy,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack, disabledContainerColor = VipSurfaceRaised, disabledContentColor = VipMuted)
            ) {
                androidx.compose.material3.Icon(Icons.Default.PlayCircle, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(when { activeTier > 0 -> "VIP access active"; adBusy -> "Preparing your ad…"; else -> "Watch one rewarded ad" }, fontWeight = FontWeight.Bold)
            }
            Text(adStatus, color = VipCyan, fontSize = 11.sp, lineHeight = 16.sp)
            Text("The reward is granted only after the ad network confirms completion. If no ad is available, your access and saved progress remain unchanged.", color = VipMuted, fontSize = 10.sp, lineHeight = 15.sp)
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Close", color = VipMuted)
            }
        }
    }
}
