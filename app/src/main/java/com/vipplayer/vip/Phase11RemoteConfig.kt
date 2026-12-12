package com.vipplayer.vip

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import androidx.compose.runtime.mutableStateOf

data class VipPassConfigValues(
    val tier1Ads: Int = 2,
    val tier2Ads: Int = 3,
    val tier3Ads: Int = 4,
    val tier4Ads: Int = 5,
    val vipHours: Int = 24
)

/** Remote Config with safe offline defaults; no Firebase project file is required to build. */
object VipPassRuntimeConfig {
    val values = mutableStateOf(VipPassConfigValues())
}

object Phase11RemoteConfig {
    private val defaults = mapOf(
        "tier1_ads" to 2L,
        "tier2_ads" to 3L,
        "tier3_ads" to 4L,
        "tier4_ads" to 5L,
        "vip_hours" to 24L
    )

    fun initialize(context: Context) {
        runCatching {
            val app = FirebaseApp.getApps(context).firstOrNull()
                ?: FirebaseApp.initializeApp(context)
                ?: return
            val remote = FirebaseRemoteConfig.getInstance(app)
            remote.setDefaultsAsync(defaults)
            remote.setConfigSettingsAsync(
                FirebaseRemoteConfigSettings.Builder()
                    .setMinimumFetchIntervalInSeconds(3600)
                    .build()
            )
            remote.fetchAndActivate().addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val tier1 = remote.getLong("tier1_ads").toInt().coerceIn(1, 2)
                    val tier2 = remote.getLong("tier2_ads").toInt().coerceIn(tier1 + 1, 3)
                    val tier3 = remote.getLong("tier3_ads").toInt().coerceIn(tier2 + 1, 4)
                    val tier4 = remote.getLong("tier4_ads").toInt().coerceIn(tier3 + 1, 5)
                    val hours = remote.getLong("vip_hours").toInt().coerceIn(1, 168)
                    VipPassRuntimeConfig.values.value = VipPassConfigValues(tier1, tier2, tier3, tier4, hours)
                }
            }
        }
    }
}
