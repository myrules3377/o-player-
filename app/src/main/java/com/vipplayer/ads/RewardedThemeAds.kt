package com.vipplayer.ads

import android.app.Activity
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.vipplayer.BuildConfig

/**
 * Rewarded ads for theme unlocks.
 *
 * The Theme Store preloads one ad while it is visible. A loaded RewardedAd is
 * single-use, so it is cleared after show and the next ad is prefetched after
 * the full-screen ad closes. A failed load never changes the user's progress.
 *
 * Call these methods on the main thread (Compose UI callbacks do this).
 */
object RewardedThemeAds {
    private const val TAG = "OPlayerAds"

    @Volatile
    private var cachedAd: RewardedAd? = null
    private var isLoading = false
    private var isShowing = false
    private var pendingShow: PendingShow? = null

    private data class PendingShow(
        val activity: Activity,
        val onRewardEarned: () -> Unit,
        val onStatus: (String) -> Unit
    )

    /** Preload one ad while the user is viewing the Theme Store. */
    fun preload(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (cachedAd != null || isLoading) return
        loadAd(activity)
    }

    fun show(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onStatus: (String) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onStatus("Ad cancelled because the screen is closing.")
            return
        }

        // Ignore duplicate taps while a request or full-screen ad is pending.
        if (pendingShow != null || isShowing) return

        cachedAd?.let { ad ->
            cachedAd = null // RewardedAd instances can only be shown once.
            displayAd(ad, PendingShow(activity, onRewardEarned, onStatus))
            return
        }

        pendingShow = PendingShow(activity, onRewardEarned, onStatus)
        onStatus("Rewarded ad is loading…")
        if (!isLoading) loadAd(activity)
    }

    private fun loadAd(activity: Activity) {
        if (isLoading || activity.isFinishing || activity.isDestroyed) return
        isLoading = true

        try {
            RewardedAd.load(
                activity,
                BuildConfig.REWARDED_AD_UNIT_ID,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        isLoading = false
                        val request = pendingShow
                        if (request == null) {
                            cachedAd = ad
                        } else {
                            pendingShow = null
                            if (request.activity.isFinishing || request.activity.isDestroyed) {
                                request.onStatus("Ad cancelled because the screen is closing.")
                                cachedAd = ad
                            } else {
                                displayAd(ad, request)
                            }
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoading = false
                        cachedAd = null
                        Log.w(
                            TAG,
                            "Rewarded ad failed: code=${error.code}, domain=${error.domain}, " +
                                "message=${error.message}, response=${error.responseInfo}"
                        )
                        val request = pendingShow
                        pendingShow = null
                        request?.onStatus(
                            if (error.code == 3) {
                                "Ad unavailable (NO_FILL). Google has no eligible ad inventory for this request."
                            } else {
                                "Ad unavailable. Your progress is saved; please try again later."
                            }
                        )
                    }
                }
            )
        } catch (error: Exception) {
            isLoading = false
            cachedAd = null
            Log.e(TAG, "Rewarded ad request could not start", error)
            val request = pendingShow
            pendingShow = null
            request?.onStatus("Ad unavailable. Your progress is saved; please try again later.")
        }
    }

    private fun displayAd(ad: RewardedAd, request: PendingShow) {
        val activity = request.activity
        if (activity.isFinishing || activity.isDestroyed) {
            request.onStatus("Ad cancelled because the screen is closing.")
            preload(activity)
            return
        }

        try {
            isShowing = true
            request.onStatus("Showing rewarded ad…")
            ad.fullScreenContentCallback =
                object : com.google.android.gms.ads.FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        isShowing = false
                        request.onStatus("Ad closed. Reward is granted only if Google confirmed it.")
                        preload(activity)
                    }

                    override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                        isShowing = false
                        Log.w(TAG, "Rewarded ad failed to show: code=${error.code}, message=${error.message}")
                        request.onStatus("Ad unavailable. Your progress is saved; please try again later.")
                        preload(activity)
                    }
                }
            ad.show(activity) {
                request.onRewardEarned()
                request.onStatus("Reward confirmed. Theme unlocked on this device.")
            }
        } catch (error: Exception) {
            isShowing = false
            Log.e(TAG, "Unable to show rewarded ad", error)
            request.onStatus("Ad unavailable. Your progress is saved; please try again later.")
            preload(activity)
        }
    }
}
