package com.vipplayer.analytics

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Privacy-conscious aggregate product analytics. Never send media names, file paths,
 * account identifiers, email addresses, or other personal content.
 */
object AnalyticsManager {
    private const val TAG = "OPlayerAnalytics"

    private fun analytics(context: Context): FirebaseAnalytics? = runCatching {
        FirebaseAnalytics.getInstance(context.applicationContext)
    }.onFailure {
        Log.w(TAG, "Firebase Analytics is not available", it)
    }.getOrNull()

    fun logAppOpen(context: Context) {
        analytics(context)?.logEvent("oplayer_app_open", Bundle())
    }

    fun logAppSession(context: Context, durationMillis: Long) {
        val seconds = (durationMillis / 1000L).coerceAtLeast(0L)
        if (seconds == 0L) return
        val params = Bundle().apply {
            putLong("duration_seconds", seconds)
            putDouble("duration_minutes", seconds / 60.0)
        }
        analytics(context)?.logEvent("oplayer_session_summary", params)
    }

    fun logFeatureUsed(context: Context, featureName: String) {
        val params = Bundle().apply {
            putString("feature_name", featureName.take(36))
        }
        analytics(context)?.logEvent("oplayer_feature_used", params)
    }

    fun logAdShown(context: Context, format: String) {
        val params = Bundle().apply {
            putString("ad_format", format.take(24))
        }
        analytics(context)?.logEvent("oplayer_ad_shown", params)
    }

    fun logAdImpression(
        context: Context,
        format: String,
        adUnitId: String,
        valueMicros: Long,
        currencyCode: String
    ) {
        val params = Bundle().apply {
            putString("ad_format", format.take(24))
            putString("ad_unit_id", adUnitId.take(100))
            putLong("value_micros", valueMicros)
            putString("currency", currencyCode.take(8))
        }
        analytics(context)?.logEvent("oplayer_ad_impression", params)
    }

    fun logAdRewardEarned(context: Context, rewardType: String) {
        val params = Bundle().apply {
            putString("reward_type", rewardType.take(32))
        }
        analytics(context)?.logEvent("oplayer_ad_reward_earned", params)
    }
}
