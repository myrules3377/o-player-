package com.vipplayer.ads

/** Ads are disabled in O Player; this compatibility object never loads or displays ads. */
object RewardedThemeAds {
    fun preload(activity: android.app.Activity) = Unit
    fun show(activity: android.app.Activity, onRewardEarned: () -> Unit, onStatus: (String) -> Unit) {
        onStatus("Ads are disabled in this build.")
    }
}
