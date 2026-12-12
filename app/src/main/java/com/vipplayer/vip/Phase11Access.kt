package com.vipplayer.vip

/**
 * Central access policy for Phase 11 tools.
 *
 * Tier 1 unlocks tools 1-6; Tier 2 unlocks tools 7-9.
 * This is a local convenience gate only. It is not a tamper-proof entitlement
 * system because the current rewarded-ad flow is client-side and has no server verification.
 */
object Phase11Access {
    const val TOOL_COUNT = 9

    fun requiredTier(toolNumber: Int): Int? = when {
        toolNumber !in 1..TOOL_COUNT -> null
        toolNumber <= 6 -> 1
        else -> 2
    }

    fun isUnlocked(toolNumber: Int, state: VipPassState, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val required = requiredTier(toolNumber) ?: return false
        if (state.expiresAtMillis <= nowMillis) return false
        if (state.tier < required) return false
        return true
    }

    fun remainingTools(state: VipPassState, nowMillis: Long = System.currentTimeMillis()): Int {
        if (state.expiresAtMillis <= nowMillis) return 0
        return when (state.tier.coerceIn(0, 4)) {
            1 -> 6
            2, 3, 4 -> TOOL_COUNT
            else -> 0
        }
    }
}
