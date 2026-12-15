package com.vipplayer

import android.os.Bundle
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
import com.vipplayer.ui.home.HomeScreen
import com.vipplayer.ui.language.ProvideAppLanguage
import com.vipplayer.ui.onboarding.OnboardingScreen
import com.vipplayer.ui.permissions.MediaPermissionScreen
import com.vipplayer.ui.security.AppLockGateScreen
import com.vipplayer.ui.splash.SplashScreen
import com.vipplayer.ui.theme.VipPlayerTheme
import com.vipplayer.vip.VipPassState
import com.vipplayer.vip.VipPassStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val android.content.Context.dataStore by preferencesDataStore(name = "oplayer_preferences")
private const val DEFAULT_THEME_ID = "golden_white"
private val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
private val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
private val DECOY_MODE_ENABLED = booleanPreferencesKey("decoy_mode_enabled")
private val SELECTED_THEME = stringPreferencesKey("selected_theme")
private val APP_LANGUAGE = stringPreferencesKey("app_language")
private val UNLOCKED_THEMES = stringSetPreferencesKey("unlocked_themes")
private val AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG or
    BiometricManager.Authenticators.DEVICE_CREDENTIAL

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        window.decorView.systemUiVisibility = 0

        setContent {
            VipPlayerTheme {
                OPlayerRoot(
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
    var selectedTheme by remember { mutableStateOf(DEFAULT_THEME_ID) }
    var appLanguage by remember { mutableStateOf("en") }
    var unlockedThemes by remember { mutableStateOf(setOf("golden_white")) }
    var adStatus by remember { mutableStateOf("Rewarded ads are prepared when you open the Theme Store.") }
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
        val preferences = context.dataStore.data.first()
        vipPassState = runCatching { VipPassStore.read(context) }.getOrDefault(VipPassState())
        val complete = preferences[ONBOARDING_DONE] ?: false
        appLockEnabled = preferences[APP_LOCK_ENABLED] ?: false
        decoyModeEnabled = preferences[DECOY_MODE_ENABLED] ?: false
        selectedTheme = preferences[SELECTED_THEME] ?: DEFAULT_THEME_ID
        appLanguage = preferences[APP_LANGUAGE] ?: "en"
        unlockedThemes = preferences[UNLOCKED_THEMES] ?: setOf("golden_white")
        route = when {
            !complete -> "onboarding"
            appLockEnabled -> "locked"
            else -> "home"
        }
    }

    ProvideAppLanguage(appLanguage) {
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
                    appLanguage = appLanguage,
                    onLanguageChange = { code ->
                        appLanguage = code
                        scope.launch { context.dataStore.edit { it[APP_LANGUAGE] = code } }
                    },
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
                    adStatus = "",
                    onThemeSelect = { themeId ->
                        if (true) {
                            selectedTheme = themeId
                            scope.launch { context.dataStore.edit { it[SELECTED_THEME] = themeId } }
                        }
                    },
                    onWatchRewardedAd = {},
                    vipPassState = vipPassState,
                    vipAdStatus = "",
                    onWatchVipAd = {}
                )
            }
                }
    }
    }
}