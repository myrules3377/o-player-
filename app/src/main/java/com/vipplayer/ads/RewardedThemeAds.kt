package com.vipplayer.ads

import android.app.Activity
import android.util.Log
import com.vipplayer.BuildConfig
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/** Explicit opt-in rewarded ads for theme unlocks. Debug uses Google test inventory; release uses the publisher unit. */
object RewardedThemeAds {

    fun show(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onStatus: (String) -> Unit
    ) {
        onStatus("Loading rewarded ad…")
        RewardedAd.load(
            activity,
            BuildConfig.REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    if (activity.isFinishing || activity.isDestroyed) {
                        onStatus("Ad cancelled because the screen is closing.")
                        return
                    }
                    ad.fullScreenContentCallback = object :
                        com.google.android.gms.ads.FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            onStatus("Ad closed. Reward is granted only if Google confirmed it.")
                        }

                        override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                            onStatus("Ad could not be shown: ${error.message}")
                        }
                    }
                    ad.show(activity) {
                        onRewardEarned()
                        onStatus("Reward earned. Theme unlocked on this device.")
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w("OPlayerAds", "Rewarded ad failed: code=${error.code}, domain=${error.domain}, message=${error.message}, response=${error.responseInfo}")
                    onStatus("Ad unavailable (code ${error.code}). Check internet or AdMob ad serving and try again.")
                }
            }
        )
    }
}
