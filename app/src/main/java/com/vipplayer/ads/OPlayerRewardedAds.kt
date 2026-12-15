package com.vipplayer.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.vipplayer.BuildConfig
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Rewarded-only access. A tool is unlocked by the caller only from the earned-reward callback.
 * Debug builds always use Google's official test IDs; release builds use the publisher's IDs.
 */
object OPlayerRewardedAds {
    private const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    private const val LIVE_APP_ID = "ca-app-pub-7725553923212656~6502458340"
    private const val TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"
    private const val LIVE_REWARDED_ID = "ca-app-pub-7725553923212656/9978668920"

    private val initialized = AtomicBoolean(false)
    private val initializing = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val appId: String
        get() = if (BuildConfig.DEBUG) TEST_APP_ID else LIVE_APP_ID

    private val rewardedUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_ID else LIVE_REWARDED_ID

    fun initialize(context: Context) {
        if (initialized.get() || !initializing.compareAndSet(false, true)) return
        initScope.launch {
            runCatching {
                MobileAds.setRequestConfiguration(
                    RequestConfiguration.Builder()
                        .setMaxAdContentRating(RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_G)
                        .setPublisherPrivacyPersonalizationState(
                            RequestConfiguration.PublisherPrivacyPersonalizationState.DISABLED
                        )
                        .build()
                )
                MobileAds.initialize(
                    context.applicationContext,
                    InitializationConfig.Builder(appId).build()
                ) {
                    initialized.set(true)
                    initializing.set(false)
                }
            }.onFailure {
                initializing.set(false)
            }
        }
    }

    fun showRewarded(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        if (!initialized.get()) {
            initialize(activity.applicationContext)
            onUnavailable("Ads are starting. Please try again in a moment.")
            return
        }

        runCatching {
            RewardedAd.load(
                AdRequest.Builder(rewardedUnitId).build(),
                object : AdLoadCallback<RewardedAd> {
                    override fun onAdLoaded(ad: RewardedAd) {
                        // GMA Next-Gen invokes callbacks off the UI thread.
                        mainHandler.post {
                            ad.adEventCallback = object : RewardedAdEventCallback {
                                override fun onAdFailedToShowFullScreenContent(
                                    fullScreenContentError: FullScreenContentError
                                ) {
                                    mainHandler.post {
                                        onUnavailable("Ad could not be shown. Your tool was not unlocked.")
                                    }
                                }
                            }
                            runCatching {
                                ad.show(activity) {
                                    mainHandler.post { onRewardEarned() }
                                }
                            }.onFailure {
                                onUnavailable("Ad could not be opened. Your tool was not unlocked.")
                            }
                        }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        mainHandler.post {
                            onUnavailable("Rewarded ad is not available right now. Please try later.")
                        }
                    }
                }
            )
        }.onFailure {
            onUnavailable("Rewarded ad could not be loaded. Please try later.")
        }
    }
}
