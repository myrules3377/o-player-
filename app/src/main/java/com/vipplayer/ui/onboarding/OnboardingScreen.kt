package com.vipplayer.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.components.VipGoldButton
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipText

private data class OnboardingPage(
    val title: String,
    val description: String,
    val icon: ImageVector
)

private val pages = listOf(
    OnboardingPage(
        "Your media. Your control.",
        "A smooth offline-first home for your videos and music.",
        Icons.Default.Folder
    ),
    OnboardingPage(
        "A private space.",
        "Keep your personal media protected behind an app lock.",
        Icons.Default.Lock
    ),
    OnboardingPage(
        "A premium listening experience.",
        "Enjoy powerful playback tools with a clean, focused interface.",
        Icons.Default.Equalizer
    )
)

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VipBlack)
            .padding(horizontal = 26.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = if (page < pages.lastIndex) "SKIP" else "READY",
                modifier = Modifier.clickable { onFinished() }.padding(8.dp),
                color = VipMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                fadeIn(tween(280)) togetherWith fadeOut(tween(180))
            },
            label = "onboarding-page"
        ) { index ->
            val item = pages[index]
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (index == 1) VipCyan else VipGold,
                            modifier = Modifier.height(76.dp)
                        )
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = item.title,
                            color = VipText,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    text = item.description,
                    color = VipMuted,
                    fontSize = 15.sp,
                    lineHeight = 23.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.indices.forEach { index ->
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (index == page) VipGold else VipMuted.copy(alpha = 0.35f))
                            .height(7.dp)
                            .then(
                                if (index == page) Modifier.fillMaxWidth(0.08f)
                                else Modifier.height(7.dp).fillMaxWidth(0.035f)
                            )
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            VipGoldButton(
                text = if (page == pages.lastIndex) "Get started" else "Continue"
            ) {
                if (page < pages.lastIndex) page++ else onFinished()
            }
        }
    }
}
