package com.vipplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.lifecycleScope
import com.vipplayer.ui.onboarding.OnboardingScreen
import com.vipplayer.ui.permissions.MediaPermissionScreen
import com.vipplayer.ui.splash.SplashScreen
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipPlayerTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val android.content.Context.dataStore by preferencesDataStore(name = "oplayer_preferences")
private val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        window.decorView.systemUiVisibility = 0

        setContent {
            VipPlayerTheme {
                PhaseOneRoot(
                    onOnboardingFinished = {
                        lifecycleScope.launch {
                            dataStore.edit { it[ONBOARDING_DONE] = true }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PhaseOneRoot(onOnboardingFinished: () -> Unit) {
    val context = LocalContext.current
    var route by remember { mutableStateOf("splash") }

    LaunchedEffect(Unit) {
        delay(1250)
        val complete = context.dataStore.data.first()[ONBOARDING_DONE] ?: false
        route = if (complete) "permissions" else "onboarding"
    }

    Crossfade(targetState = route, animationSpec = tween(350), label = "phase-one-route") { screen ->
        when (screen) {
            "splash" -> SplashScreen()
            "onboarding" -> OnboardingScreen {
                onOnboardingFinished()
                route = "permissions"
            }
            "permissions" -> MediaPermissionScreen(
                onContinue = { route = "complete" },
                onSkip = { route = "complete" }
            )
            else -> PhaseOneCompleteScreen()
        }
    }
}

@Composable
private fun PhaseOneCompleteScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VipBlack)
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
        ) {
            androidx.compose.material3.Text(
                text = "You're all set",
                color = com.vipplayer.ui.theme.VipGold,
                style = androidx.compose.material3.MaterialTheme.typography.headlineMedium
            )
            androidx.compose.material3.Text(
                text = "Your offline media space is ready.",
                color = com.vipplayer.ui.theme.VipMuted
            )
        }
    }
}
