package com.vipplayer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

class VipHapticHelper internal constructor(
    private val perform: (HapticFeedbackType) -> Unit
) {
    fun tap() = perform(HapticFeedbackType.TextHandleMove)
    fun confirm() = perform(HapticFeedbackType.LongPress)
}

@Composable
fun rememberVipHaptics(): VipHapticHelper {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) {
        VipHapticHelper { type -> feedback.performHapticFeedback(type) }
    }
}
