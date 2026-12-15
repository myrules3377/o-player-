package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase13AccessTest {
    @Test fun allPhaseThirteenToolsAreFreeAndDoNotRequireRewardedUnlocks() {
        assertEquals(12, Phase13Access.TOOL_COUNT)
        for (tool in 19..30) {
            assertEquals(null, Phase13Access.requiredTier(tool))
            assertTrue(Phase13Access.isUnlocked(tool, VipPassState(), 1_000L))
            assertTrue(Phase13Access.isUnlocked(tool, VipPassState(), 86_401_000L))
            assertFalse(tool in RewardedFeatureCatalog.lockedToolIds)
        }
        assertEquals(null, Phase13Access.requiredTier(18))
        assertEquals(null, Phase13Access.requiredTier(31))
    }
}
