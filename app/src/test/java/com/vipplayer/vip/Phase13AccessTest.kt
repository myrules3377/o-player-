package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase13AccessTest {
    @Test fun everyPhaseThirteenToolIsFreeAndAvailable() {
        assertEquals(12, Phase13Access.TOOL_COUNT)
        for (tool in 19..30) {
            assertEquals(0, Phase13Access.requiredTier(tool))
            assertTrue(Phase13Access.isUnlocked(tool, VipPassState(), 1_000L))
        }
        assertEquals(null, Phase13Access.requiredTier(18))
        assertEquals(null, Phase13Access.requiredTier(31))
    }
}