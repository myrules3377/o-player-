package com.vipplayer

import android.os.Bundle
import android.os.SystemClock
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.vipplayer.analytics.AnalyticsManager
import com.vipplayer.ads.RewardedThemeAds
import com.vipplayer.ui.home.HomeScreen
import com.vipplayer.ui.onboarding.OnboardingScreen
import com.vipplayer.ui.permissions.MediaPermissionScreen
import com.vipplayer.ui.security.AppLockGateScreen
import com.vipplayer.ui.splash.SplashScreen
import com.vipplayer.ui.theme.VipPlayerTheme
import com.vipplayer.vip.VipPassState
import com.vipplayer.vip.Phase11RemoteConfig
import com.vipplayer.vip.VipPassStore
import com.vipplayer.vip.RewardedVipPassAds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val android.content.Context.dataStore by preferencesDataStore(name = "oplayer_preferences")
private val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
private val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
private val DECOY_MODE_ENABLED = booleanPreferencesKey("decoy_mode_enabled")
private val SELECTED_THEME = stringPreferencesKey("selected_theme")
private val UNLOCKED_THEMES = stringSetPreferencesKey("unlocked_themes")
private val AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG or
    BiometricManager.Authenticators.DEVICE_CREDENTIAL

class MainActivity : FragmentActivity() {
    private var foregroundStartedAt: Long = 0L

    override fun onStart() {
        super.onStart()
        foregroundStartedAt = SystemClock.elapsedRealtime()
        AnalyticsManager.logAppOpen(this)
    }

    override fun onStop() {
        val startedAt = foregroundStartedAt
        foregroundStartedAt = 0L
        if (startedAt > 0L) {
            AnalyticsManager.logAppSession(this, SystemClock.elapsedRealtime() - startedAt)
        }
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        window.decorView.systemUiVisibility = 0

        // Age-appropriate ad request defaults. The Theme Store loads ads only after
        // an explicit tap, and this build uses Google's official test ad unit.
        val adConfig = RequestConfiguration.Builder()
            .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
            .setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE)
            .build()
        MobileAds.setRequestConfiguration(adConfig)
        MobileAds.initialize(this) {}

        setContent {
            VipPlayerTheme {
                OPlayerRoot(
                    activity = this,
                    onOnboardingFinished = {
                        lifecycleScope.launch { dataStore.edit { it[ONBOARDING_DONE] = true } }
                    },
                    onAuthenticate = { callback -> authenticate(callback) }
                )
            }
        }
    }

    private fun authenticate(onResult: (Boolean) -> Unit) {
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(AUTHENTICATORS) != BiometricManager.BIOMETRIC_SUCCESS) {
            onResult(false)
            return
        }
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("O Player security")
            .setSubtitle("Confirm your identity to continue")
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(false)
                }
            }
        )
        prompt.authenticate(promptInfo)
    }
}

@Composable
private fun OPlayerRoot(
    activity: FragmentActivity,
    onOnboardingFinished: () -> Unit,
    onAuthenticate: ((Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var route by remember { mutableStateOf("splash") }
    var appLockEnabled by remember { mutableStateOf(false) }
    var decoyModeEnabled by remember { mutableStateOf(false) }
    var selectedTheme by remember { mutableStateOf("midnight") }
    var unlockedThemes by remember { mutableStateOf(setOf("midnight")) }
    var adStatus by remember { mutableStateOf("Ads load only when you choose to unlock a theme.") }
    var vipPassState by remember { mutableStateOf(VipPassState()) }
    var vipAdStatus by remember { mutableStateOf("Rewarded ads load only after you tap Watch.") }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, appLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && appLockEnabled) {
                route = "locked"
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        delay(1250)
        Phase11RemoteConfig.initialize(context)
        val preferences = context.dataStore.data.first()
        vipPassState = runCatching { VipPassStore.read(context) }.getOrDefault(VipPassState())
        val complete = preferences[ONBOARDING_DONE] ?: false
        appLockEnabled = preferences[APP_LOCK_ENABLED] ?: false
        decoyModeEnabled = preferences[DECOY_MODE_ENABLED] ?: false
        selectedTheme = preferences[SELECTED_THEME] ?: "midnight"
        unlockedThemes = preferences[UNLOCKED_THEMES] ?: setOf("midnight")
        route = when {
            !complete -> "onboarding"
            appLockEnabled -> "locked"
            else -> "home"
        }
    }

    VipPlayerTheme(themeId = selectedTheme) {
        Crossfade(targetState = route, animationSpec = tween(350), label = "oplayer-route") { screen ->
            when (screen) {
                "splash" -> SplashScreen()
                "onboarding" -> OnboardingScreen {
                    onOnboardingFinished()
                    route = "home"
                }
                "permissions" -> MediaPermissionScreen(
                    onContinue = { route = "home" },
                    onSkip = { route = "home" }
                )
                "locked" -> AppLockGateScreen {
                    onAuthenticate { success -> if (success) route = "home" }
                }
                else -> HomeScreen(
                    appLockEnabled = appLockEnabled,
                    decoyModeEnabled = decoyModeEnabled,
                    onAppLockToggle = { enabled ->
                        onAuthenticate { success ->
                            if (success) {
                                appLockEnabled = enabled
                                scope.launch { context.dataStore.edit { it[APP_LOCK_ENABLED] = enabled } }
                            }
                        }
                    },
                    onDecoyModeToggle = { enabled ->
                        decoyModeEnabled = enabled
                        scope.launch { context.dataStore.edit { it[DECOY_MODE_ENABLED] = enabled } }
                    },
                    selectedTheme = selectedTheme,
                    unlockedThemes = unlockedThemes,
                    adStatus = adStatus,
                    onThemeSelect = { themeId ->
                        if (themeId == "midnight" || themeId in unlockedThemes) {
                            selectedTheme = themeId
                            scope.launch { context.dataStore.edit { it[SELECTED_THEME] = themeId } }
                        }
                    },
                    onWatchRewardedAd = { themeId ->
                        if (themeId !in unlockedThemes && themeId != "midnight") {
                            RewardedThemeAds.show(
                                activity = activity,
                                onRewardEarned = {
                                    AnalyticsManager.logAdRewardEarned(this@MainActivity, "theme_unlock")
                                    unlockedThemes = unlockedThemes + themeId
                                    scope.launch {
                                        context.dataStore.edit { it[UNLOCKED_THEMES] = unlockedThemes }
                                    }
                                },
                                onStatus = { status -> adStatus = status }
                            )
                        }
                    },
                    vipPassState = vipPassState,
                    vipAdStatus = vipAdStatus,
                    onWatchVipAd = {
                        RewardedVipPassAds.show(
                            activity = activity,
                            onRewardEarned = {
                                AnalyticsManager.logAdRewardEarned(this@MainActivity, "vip_pass")
                                scope.launch {
                                    vipPassState = runCatching {
                                        VipPassStore.recordVerifiedReward(context)
                                    }.getOrDefault(vipPassState)
                                }
                            },
                            onStatus = { status -> vipAdStatus = status }
                        )
                    }
                )
            }
        }
    }
}
