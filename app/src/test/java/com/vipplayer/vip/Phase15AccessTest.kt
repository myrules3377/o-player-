package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase15AccessTest {
    @Test fun allCreatorLabToolsAreFree() {
        for (tool in 41..48) assertEquals(0, Phase15Access.requiredTier(tool))
        assertEquals(null, Phase15Access.requiredTier(40))
        assertEquals(null, Phase15Access.requiredTier(49))
        assertEquals(null, Phase15Access.requiredTier(50))
        assertEquals(null, Phase15Access.requiredTier(51))
        assertEquals(8, Phase15Access.TOOL_COUNT)
    }

    @Test fun creatorLabToolsDoNotDependOnPassExpiryOrTier() {
        val noPass = VipPassState()
        val expired = VipPassState(tier = 4, expiresAtMillis = 999L)
        val lowerTier = VipPassState(tier = 1, expiresAtMillis = 2_000L)
        for (tool in 41..48) {
            assertTrue(Phase15Access.isUnlocked(tool, noPass, 1_000L))
            assertTrue(Phase15Access.isUnlocked(tool, expired, 1_000L))
            assertTrue(Phase15Access.isUnlocked(tool, lowerTier, 1_000L))
        }
        assertFalse(Phase15Access.isUnlocked(49, noPass, 1_000L))
        assertFalse(Phase15Access.isUnlocked(50, noPass, 1_000L))
        assertFalse(Phase15Access.isUnlocked(51, noPass, 1_000L))
    }
}
