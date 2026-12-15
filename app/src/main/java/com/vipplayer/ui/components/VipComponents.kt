package com.vipplayer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.sp
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipText
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.language.appText

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .shadow(elevation = 12.dp, shape = RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(VipSurface.copy(alpha = 0.92f))
            .border(BorderStroke(1.dp, VipBorder), RoundedCornerShape(24.dp))
            .padding(18.dp),
        content = { content() }
    )
}

@Composable
fun VipGoldButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val haptics = rememberVipHaptics()
    val buttonTextColor = if (VipBlack.luminance() > 0.5f) VipText else VipBlack
    Button(
        onClick = {
            haptics.confirm()
            onClick()
        },
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(vertical = 16.dp, horizontal = 22.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = VipGold,
            contentColor = buttonTextColor,
            disabledContainerColor = VipGold.copy(alpha = 0.25f),
            disabledContentColor = buttonTextColor.copy(alpha = 0.5f)
        )
    ) {
        Text(text = appText(text), fontSize = 15.sp, style = MaterialTheme.typography.labelLarge)
    }
}
