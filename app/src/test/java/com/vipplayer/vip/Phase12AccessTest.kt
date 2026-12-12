package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase12AccessTest {
    @Test
    fun tierBoundariesMatchThePhasePlan() {
        assertEquals(2, Phase12Access.requiredTier(10))
        for (tool in 11..14) assertEquals(3, Phase12Access.requiredTier(tool))
        for (tool in 15..18) assertEquals(4, Phase12Access.requiredTier(tool))
        assertEquals(null, Phase12Access.requiredTier(9))
        assertEquals(null, Phase12Access.requiredTier(19))
    }

    @Test
    fun tierTwoUnlocksOnlyToolTen() {
        val state = VipPassState(tier = 2, expiresAtMillis = 2_000L)
        assertTrue(Phase12Access.isUnlocked(10, state, nowMillis = 1_000L))
        assertFalse(Phase12Access.isUnlocked(11, state, nowMillis = 1_000L))
        assertFalse(Phase12Access.isUnlocked(18, state, nowMillis = 1_000L))
    }

    @Test
    fun tierThreeUnlocksToolsTenThroughFourteen() {
        val state = VipPassState(tier = 3, expiresAtMillis = 2_000L)
        for (tool in 10..14) assertTrue("Tool $tool should unlock", Phase12Access.isUnlocked(tool, state, nowMillis = 1_000L))
        for (tool in 15..18) assertFalse("Tool $tool must stay locked", Phase12Access.isUnlocked(tool, state, nowMillis = 1_000L))
    }

    @Test
    fun tierFourUnlocksAllPhaseTwelveTools() {
        val state = VipPassState(tier = 4, expiresAtMillis = 2_000L)
        for (tool in 10..18) assertTrue("Tool $tool should unlock", Phase12Access.isUnlocked(tool, state, nowMillis = 1_000L))
    }

    @Test
    fun expiredAndInvalidPassesUnlockNothing() {
        val expired = VipPassState(tier = 4, expiresAtMillis = 999L)
        val noTier = VipPassState(tier = 0, expiresAtMillis = 2_000L)
        for (tool in 10..18) {
            assertFalse(Phase12Access.isUnlocked(tool, expired, nowMillis = 1_000L))
            assertFalse(Phase12Access.isUnlocked(tool, noTier, nowMillis = 1_000L))
        }
    }
}
