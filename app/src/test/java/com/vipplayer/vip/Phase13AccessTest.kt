package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase13AccessTest {
    @Test
    fun toolRangeAndTierMatchPhasePlan() {
        assertEquals(12, Phase13Access.TOOL_COUNT)
        assertEquals(4, Phase13Access.requiredTier(19))
        assertEquals(4, Phase13Access.requiredTier(30))
        assertEquals(null, Phase13Access.requiredTier(18))
        assertEquals(null, Phase13Access.requiredTier(31))
    }

    @Test
    fun onlyActiveDiamondPassUnlocksPhase13() {
        val diamond = VipPassState(tier = 4, expiresAtMillis = 2_000L)
        val elite = VipPassState(tier = 3, expiresAtMillis = 2_000L)
        val expired = VipPassState(tier = 4, expiresAtMillis = 999L)
        for (tool in 19..30) {
            assertTrue("Tool $tool should unlock for active Diamond", Phase13Access.isUnlocked(tool, diamond, 1_000L))
            assertFalse("Tool $tool must stay locked below Diamond", Phase13Access.isUnlocked(tool, elite, 1_000L))
            assertFalse("Tool $tool must stay locked after expiry", Phase13Access.isUnlocked(tool, expired, 1_000L))
        }
    }
}
