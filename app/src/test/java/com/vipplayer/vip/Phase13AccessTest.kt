package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase13AccessTest {
    @Test
    fun toolRangeAndAccessPolicyMatchFreeAndOneAdPlan() {
        assertEquals(12, Phase13Access.TOOL_COUNT)
        for (tool in 19..24) assertEquals(0, Phase13Access.requiredTier(tool))
        for (tool in 25..30) assertEquals(1, Phase13Access.requiredTier(tool))
        assertEquals(null, Phase13Access.requiredTier(18))
        assertEquals(null, Phase13Access.requiredTier(31))
    }

    @Test
    fun freeToolsAreAvailableWithoutVipPass() {
        val noPass = VipPassState()
        for (tool in 19..24) assertTrue("Free tool $tool should be available", Phase13Access.isUnlocked(tool, noPass, 1_000L))
    }

    @Test
    fun activeSingleAdPassUnlocksPaidPhaseThirteenTools() {
        val activePass = VipPassState(tier = 4, expiresAtMillis = 2_000L)
        for (tool in 19..30) assertTrue("Tool $tool should unlock with active pass", Phase13Access.isUnlocked(tool, activePass, 1_000L))
    }

    @Test
    fun paidToolsStayLockedWithoutAnActivePass() {
        val noPass = VipPassState()
        val expired = VipPassState(tier = 4, expiresAtMillis = 999L)
        for (tool in 25..30) {
            assertFalse("Tool $tool must stay locked without pass", Phase13Access.isUnlocked(tool, noPass, 1_000L))
            assertFalse("Tool $tool must relock after expiry", Phase13Access.isUnlocked(tool, expired, 1_000L))
        }
        for (tool in 19..24) {
            assertTrue("Free tool $tool must remain available", Phase13Access.isUnlocked(tool, noPass, 1_000L))
            assertTrue("Free tool $tool must remain available", Phase13Access.isUnlocked(tool, expired, 1_000L))
        }
    }
}
