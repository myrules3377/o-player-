package com.vipplayer.vip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase11AccessTest {
    private val activeTier1 = VipPassState(adsWatchedToday = 2, tier = 1, expiresAtMillis = Long.MAX_VALUE)
    private val activeTier2 = VipPassState(adsWatchedToday = 3, tier = 2, expiresAtMillis = Long.MAX_VALUE)
    private val activeTier3 = VipPassState(adsWatchedToday = 4, tier = 3, expiresAtMillis = Long.MAX_VALUE)
    private val activeTier4 = VipPassState(adsWatchedToday = 5, tier = 4, expiresAtMillis = Long.MAX_VALUE)

    @Test fun tier1UnlocksFirstSixToolsOnly() {
        (1..6).forEach { assertTrue(Phase11Access.isUnlocked(it, activeTier1, 1L)) }
        (7..9).forEach { assertFalse(Phase11Access.isUnlocked(it, activeTier1, 1L)) }
        assertEquals(6, Phase11Access.remainingTools(activeTier1, 1L))
    }

    @Test fun tier2UnlocksAllNinePhase11Tools() {
        (1..9).forEach { assertTrue(Phase11Access.isUnlocked(it, activeTier2, 1L)) }
        assertEquals(9, Phase11Access.remainingTools(activeTier2, 1L))
    }

    @Test fun tier3AndTier4KeepAllPhase11ToolsUnlocked() {
        listOf(activeTier3, activeTier4).forEach { state ->
            (1..9).forEach { assertTrue(Phase11Access.isUnlocked(it, state, 1L)) }
            assertEquals(9, Phase11Access.remainingTools(state, 1L))
        }
    }

    @Test fun expiredPassUnlocksNothing() {
        val expired = VipPassState(adsWatchedToday = 5, tier = 4, expiresAtMillis = 100L)
        (1..9).forEach { assertFalse(Phase11Access.isUnlocked(it, expired, 100L)) }
        assertEquals(0, Phase11Access.remainingTools(expired, 100L))
    }

    @Test fun invalidToolNumbersAreAlwaysLocked() {
        listOf(-1, 0, 10, 99).forEach { assertFalse(Phase11Access.isUnlocked(it, activeTier4, 1L)) }
    }
}
