package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase15AccessTest {
    @Test fun selectedCreatorLabToolsAreRewardedAndRemainingToolsStayFree() {
        for (tool in 41..48) assertEquals(0, Phase15Access.requiredTier(tool))
        assertEquals(null, Phase15Access.requiredTier(40))
        assertEquals(null, Phase15Access.requiredTier(49))
        assertEquals(null, Phase15Access.requiredTier(50))
        assertEquals(null, Phase15Access.requiredTier(51))
        assertEquals(8, Phase15Access.TOOL_COUNT)
        for (tool in 41..43) {
            assertFalse(Phase15Access.isUnlocked(tool, VipPassState(), 1_000L))
            assertTrue(Phase15Access.isUnlocked(tool, VipPassState(rewardedTools = mapOf(tool to 86_401_000L)), 1_000L))
        }
        for (tool in 44..48) assertTrue(Phase15Access.isUnlocked(tool, VipPassState(), 1_000L))
    }
}