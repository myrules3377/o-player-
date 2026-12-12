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
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.OnPaidEventListener
import com.vipplayer.analytics.AnalyticsManager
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
    val unlockedToolCount: Int get() = when {
        !isActive -> 0
        tier == 1 -> 6
        tier == 2 -> 10
        tier == 3 -> 14
        else -> 20
    }
}

object VipPassStore {
    private val adsKey = intPreferencesKey("ads_watched_today")
    private val dateKey = stringPreferencesKey("ads_watch_date")
    private val tierKey = intPreferencesKey("active_tier")
    private val expiryKey = longPreferencesKey("expires_at_millis")

    suspend fun read(context: Context): VipPassState {
        val preferences = context.vipPassDataStore.data.first()
        val config = VipPassRuntimeConfig.values.value
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        val count = if (preferences[dateKey] == today) (preferences[adsKey] ?: 0) else 0
        val expiry = preferences[expiryKey] ?: 0L
        val tier = if (expiry > System.currentTimeMillis()) (preferences[tierKey] ?: 0).coerceIn(0, 4) else 0
        return VipPassState(count.coerceIn(0, config.tier4Ads), tier, expiry)
    }

    suspend fun recordVerifiedReward(context: Context): VipPassState {
        var result = VipPassState()
        val now = System.currentTimeMillis()
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        val config = VipPassRuntimeConfig.values.value

        context.vipPassDataStore.edit { preferences ->
            // Daily ad progress belongs to the calendar day, not to the VIP expiry.
            // Expiring a pass must not silently erase ads already watched today.
            val countBeforeReward = if (preferences[dateKey] == today) {
                (preferences[adsKey] ?: 0).coerceIn(0, config.tier4Ads)
            } else {
                0
            }
            val count = (countBeforeReward + 1).coerceAtMost(config.tier4Ads)

            val previousExpiry = preferences[expiryKey] ?: 0L
            val previousTier = if (previousExpiry > now) {
                (preferences[tierKey] ?: 0).coerceIn(0, 4)
            } else {
                0
            }
            val reachedTier = when {
                count >= config.tier4Ads -> 4
                count >= config.tier3Ads -> 3
                count >= config.tier2Ads -> 2
                count >= config.tier1Ads -> 1
                else -> 0
            }
            val nextTier = maxOf(previousTier, reachedTier)
            val nextExpiry = when {
                nextTier > previousTier -> now + config.vipHours.toLong() * 60L * 60L * 1000L
                previousTier > 0 -> previousExpiry
                else -> 0L
            }

            preferences[adsKey] = count
            preferences[dateKey] = today
            preferences[tierKey] = nextTier
            preferences[expiryKey] = nextExpiry
            result = VipPassState(count, nextTier, nextExpiry)
        }
        return result
    }
}

object RewardedVipPassAds {
    const val TEST_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    fun show(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onStatus: (String) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onStatus("Ad cancel ho gaya: screen active nahi hai.")
            return
        }
        onStatus("Rewarded test ad load ho raha hai…")
        RewardedAd.load(
            activity,
            TEST_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    if (activity.isFinishing || activity.isDestroyed) {
                        onStatus("Ad cancel ho gaya: screen band ho rahi hai.")
                        return
                    }
                    ad.setOnPaidEventListener(OnPaidEventListener { value ->
                        AnalyticsManager.logAdImpression(activity, "rewarded", ad.adUnitId, value.valueMicros, value.currencyCode)
                    })
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdShowedFullScreenContent() {
                            AnalyticsManager.logAdShown(activity, "rewarded")
                        }
                        override fun onAdDismissedFullScreenContent() {
                            onStatus("Ad band ho gaya. Reward sirf successful completion par milta hai.")
                        }

                        override fun onAdFailedToShowFullScreenContent(error: AdError) {
                            Log.w("OPlayerVipAds", "Ad show failed: ${error.message}")
                            onStatus("Ad show nahi ho saka. Dobara try karein.")
                        }
                    }
                    runCatching {
                        ad.show(activity) {
                            AnalyticsManager.logAdRewardEarned(activity, "vip_pass")
                            onRewardEarned()
                            onStatus("Reward verify ho gaya.")
                        }
                    }.onFailure {
                        Log.e("OPlayerVipAds", "Unable to show rewarded ad", it)
                        onStatus("Ad start nahi ho saka. Dobara try karein.")
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w("OPlayerVipAds", "Rewarded ad load failed: ${error.message}")
                    onStatus("Ad filhal available nahi. Aapki progress safe hai.")
                }
            }
        )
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
    val config by VipPassRuntimeConfig.values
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
    val progress = (state.adsWatchedToday.coerceIn(0, config.tier4Ads) / config.tier4Ads.toFloat())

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
                Text("Watch up to 5 rewarded ads to unlock more tools for 24 hours. Basic playback and Vault stay free.", color = VipMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
            Surface(
                color = VipSurfaceRaised,
                shape = RoundedCornerShape(22.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VipBorder)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Today's progress", color = VipText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${state.adsWatchedToday}/${config.tier4Ads} ADS", color = VipCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("Tier 1 • Starter", "${config.tier1Ads} ads • 6 Pro tools", config.tier1Ads),
                    Triple("Tier 2 • Plus", "${config.tier2Ads} ads • 10 Pro tools", config.tier2Ads),
                    Triple("Tier 3 • Elite", "${config.tier3Ads} ads • 14 Pro tools", config.tier3Ads),
                    Triple("Tier 4 • Diamond", "${config.tier4Ads} ads • All 20 Pro tools", config.tier4Ads)
                ).forEach { tier ->
                    val reached = activeTier >= tier.third
                    Surface(
                        color = if (reached) VipGold.copy(alpha = 0.10f) else VipSurfaceRaised,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (reached) VipGold.copy(alpha = 0.55f) else VipBorder)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(tier.first, color = VipText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(tier.second, color = VipMuted, fontSize = 11.sp)
                            }
                            Text(if (reached) "UNLOCKED" else "LOCKED", color = if (reached) VipGold else VipMuted, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
            Button(
                onClick = onWatchAd,
                enabled = state.adsWatchedToday < config.tier4Ads,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack, disabledContainerColor = VipSurfaceRaised, disabledContentColor = VipMuted)
            ) {
                androidx.compose.material3.Icon(Icons.Default.PlayCircle, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(if (state.adsWatchedToday < config.tier4Ads) "Watch rewarded ad" else "Diamond progress complete", fontWeight = FontWeight.Bold)
            }
            Text(adStatus, color = VipCyan, fontSize = 11.sp, lineHeight = 16.sp)
            Text("This build uses Google's official test ad unit. Remote Config uses offline defaults until the Firebase project configuration is added.", color = VipMuted, fontSize = 10.sp, lineHeight = 15.sp)
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Close", color = VipMuted)
            }
        }
    }
}
