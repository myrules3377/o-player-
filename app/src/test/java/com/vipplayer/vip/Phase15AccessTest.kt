package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase15AccessTest {
    @Test fun onlyCreatorLabToolsRequireDiamondTier() {
        assertEquals(4, Phase15Access.requiredTier(41))
        assertEquals(4, Phase15Access.requiredTier(48))
        assertEquals(4, Phase15Access.requiredTier(49))
        assertEquals(4, Phase15Access.requiredTier(50))
        assertEquals(null, Phase15Access.requiredTier(40))
        assertEquals(null, Phase15Access.requiredTier(51))
        assertEquals(10, Phase15Access.TOOL_COUNT)
    }

    @Test fun diamondPassMustBeActive() {
        val active = VipPassState(tier = 4, expiresAtMillis = 2_000L)
        val expired = VipPassState(tier = 4, expiresAtMillis = 999L)
        val lowerTier = VipPassState(tier = 3, expiresAtMillis = 2_000L)
        assertTrue(Phase15Access.isUnlocked(41, active, 1_000L))
        assertTrue(Phase15Access.isUnlocked(48, active, 1_000L))
        assertTrue(Phase15Access.isUnlocked(49, active, 1_000L))
        assertTrue(Phase15Access.isUnlocked(50, active, 1_000L))
        assertFalse(Phase15Access.isUnlocked(41, expired, 1_000L))
        assertFalse(Phase15Access.isUnlocked(41, lowerTier, 1_000L))
    }
}
