package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase12AccessTest {
    @Test
    fun accessPolicyMatchesFreeAndOneAdPlan() {
        for (tool in 10..14) assertEquals(0, Phase12Access.requiredTier(tool))
        for (tool in 15..18) assertEquals(1, Phase12Access.requiredTier(tool))
        assertEquals(null, Phase12Access.requiredTier(9))
        assertEquals(null, Phase12Access.requiredTier(19))
    }

    @Test
    fun freeToolsStayUnlockedWithoutVipPass() {
        val noPass = VipPassState()
        for (tool in 10..14) assertTrue("Free tool $tool should remain available", Phase12Access.isUnlocked(tool, noPass, 1_000L))
    }

    @Test
    fun oneAdPassUnlocksAllAdSupportedPhaseTwelveTools() {
        val activePass = VipPassState(tier = 4, expiresAtMillis = 2_000L)
        for (tool in 10..18) assertTrue("Tool $tool should unlock", Phase12Access.isUnlocked(tool, activePass, 1_000L))
    }

    @Test
    fun paidToolsRelockWhenPassExpiresOrIsInvalid() {
        val expired = VipPassState(tier = 4, expiresAtMillis = 999L)
        val noTier = VipPassState(tier = 0, expiresAtMillis = 2_000L)
        for (tool in 15..18) {
            assertFalse("Expired pass must not unlock tool $tool", Phase12Access.isUnlocked(tool, expired, 1_000L))
            assertFalse("No pass must not unlock tool $tool", Phase12Access.isUnlocked(tool, noTier, 1_000L))
        }
        for (tool in 10..14) {
            assertTrue("Free tool $tool must remain available", Phase12Access.isUnlocked(tool, expired, 1_000L))
            assertTrue("Free tool $tool must remain available", Phase12Access.isUnlocked(tool, noTier, 1_000L))
        }
    }
}
