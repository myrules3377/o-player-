package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase12AccessTest {
    @Test fun rewardedToolsRequireUnlockAndExpireAfterTwentyFourHours() {
        for (tool in 10..18) {
            assertEquals(0, Phase12Access.requiredTier(tool))
            assertFalse(Phase12Access.isUnlocked(tool, VipPassState(), 1_000L))
            val unlocked = VipPassState(rewardedTools = mapOf(tool to 86_401_000L))
            assertTrue(Phase12Access.isUnlocked(tool, unlocked, 1_000L))
            assertFalse(Phase12Access.isUnlocked(tool, unlocked, 86_401_000L))
        }
        assertEquals(null, Phase12Access.requiredTier(9))
        assertEquals(null, Phase12Access.requiredTier(19))
    }
}