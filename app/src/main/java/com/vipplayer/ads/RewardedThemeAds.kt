package com.vipplayer.ads

import android.app.Activity
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.OnPaidEventListener
import com.vipplayer.analytics.AnalyticsManager
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * Explicit opt-in rewarded ads for theme unlocks.
 * The Google demo ad unit is intentionally used until the owner configures
 * their own AdMob app and ad-unit IDs for a compliant production release.
 */
object RewardedThemeAds {
    const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    fun show(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onStatus: (String) -> Unit
    ) {
        onStatus("Loading Google test ad…")
        RewardedAd.load(
            activity,
            TEST_REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    if (activity.isFinishing || activity.isDestroyed) {
                        onStatus("Ad cancelled because the screen is closing.")
                        return
                    }
                    ad.setOnPaidEventListener(OnPaidEventListener { value ->
                        AnalyticsManager.logAdImpression(activity, "rewarded", ad.adUnitId, value.valueMicros, value.currencyCode)
                    })
                    ad.fullScreenContentCallback = object :
                        com.google.android.gms.ads.FullScreenContentCallback() {
                        override fun onAdShowedFullScreenContent() {
                            AnalyticsManager.logAdShown(activity, "rewarded")
                        }

                        override fun onAdDismissedFullScreenContent() {
                            onStatus("Ad closed. Reward is granted only if Google confirmed it.")
                        }

                        override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                            onStatus("Ad could not be shown: ${error.message}")
                        }
                    }
                    ad.show(activity) {
                        AnalyticsManager.logAdRewardEarned(activity, "theme_unlock")
                        onRewardEarned()
                        onStatus("Test reward earned. Theme unlocked on this device.")
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w("OPlayerAds", "Rewarded test ad failed: ${error.message}")
                    onStatus("Rewarded ad unavailable. Please try again later.")
                }
            }
        )
    }
}
