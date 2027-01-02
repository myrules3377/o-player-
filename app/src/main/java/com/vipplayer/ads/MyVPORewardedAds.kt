package com.vipplayer.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * Centralized rewarded-ad loader for My VPO.
 * A feature is unlocked only from the SDK's earned-reward callback.
 */
object MyVPORewardedAds {
    private const val REWARDED_AD_UNIT_ID = "ca-app-pub-7725553923212656/9978668920"
    @Volatile private var rewardedAd: RewardedAd? = null
    @Volatile private var isLoading = false
    @Volatile private var initialized = false
    private val mainHandler = Handler(Looper.getMainLooper())

    fun initialize(context: Context) {
        if (initialized) return
        mainHandler.post {
            if (initialized) return@post
            MobileAds.initialize(context.applicationContext) {
                initialized = true
                load(context.applicationContext)
            }
        }
    }

    private fun load(context: Context) {
        if (!initialized || isLoading || rewardedAd != null) return
        isLoading = true
        RewardedAd.load(
            context,
            REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    isLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                    isLoading = false
                }
            }
        )
    }

    fun showRewarded(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        mainHandler.post {
            val ad = rewardedAd
            if (ad == null) {
                load(activity.applicationContext)
                onUnavailable("Rewarded ad is not ready. Please try again shortly.")
                return@post
            }
            rewardedAd = null
            var earned = false
            ad.fullScreenContentCallback = object : com.google.android.gms.ads.FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    load(activity.applicationContext)
                    if (!earned) {
                        // Closing early never grants the reward.
                    }
                }

                override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                    load(activity.applicationContext)
                    onUnavailable("Ad could not be shown. Please try again.")
                }
            }
            ad.show(activity) {
                earned = true
                onRewardEarned()
            }
        }
    }
}
