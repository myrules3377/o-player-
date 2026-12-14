package com.vipplayer.vip

/**
 * Phase 12 access policy: tools 10–14 are free; tools 15–18 use the one-ad VIP pass.
 */
object Phase12Access {
    const val FIRST_TOOL = 10
    const val LAST_TOOL = 18
    const val FREE_TOOL_LAST = 14

    fun requiredTier(toolNumber: Int): Int? = when (toolNumber) {
        in FIRST_TOOL..FREE_TOOL_LAST -> 0
        in 15..LAST_TOOL -> 1
        else -> null
    }

    fun isUnlocked(toolNumber: Int, state: VipPassState, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val tier = requiredTier(toolNumber) ?: return false
        if (tier == 0) return true
        return state.expiresAtMillis > nowMillis && state.tier >= tier
    }
}
