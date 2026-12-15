package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase12AccessTest {
    @Test fun everyPhaseTwelveToolIsFreeAndAvailable() {
        for (tool in 10..18) {
            assertEquals(0, Phase12Access.requiredTier(tool))
            assertTrue(Phase12Access.isUnlocked(tool, VipPassState(), 1_000L))
        }
        assertEquals(null, Phase12Access.requiredTier(9))
        assertEquals(null, Phase12Access.requiredTier(19))
    }
}