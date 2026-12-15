package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase13AccessTest {
    @Test fun everyPhaseThirteenRewardedToolRequiresAValidUnlock() {
        assertEquals(12, Phase13Access.TOOL_COUNT)
        for (tool in 19..30) {
            assertEquals(0, Phase13Access.requiredTier(tool))
            assertFalse(Phase13Access.isUnlocked(tool, VipPassState(), 1_000L))
            val unlocked = VipPassState(rewardedTools = mapOf(tool to 86_401_000L))
            assertTrue(Phase13Access.isUnlocked(tool, unlocked, 1_000L))
            assertFalse(Phase13Access.isUnlocked(tool, unlocked, 86_401_000L))
        }
        assertEquals(null, Phase13Access.requiredTier(18))
        assertEquals(null, Phase13Access.requiredTier(31))
    }
}