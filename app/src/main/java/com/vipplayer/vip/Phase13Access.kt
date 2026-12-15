package com.vipplayer.vip

/**
 * Phase 13 access policy: tools 19–24 are free; tools 25–30 use the one-ad VIP pass.
 * VIP state is a local convenience gate, not server-verified entitlement.
 */
object Phase13Access {
    const val FIRST_TOOL = 19
    const val LAST_TOOL = 30
    const val FREE_TOOL_LAST = 24
    const val TOOL_COUNT = LAST_TOOL - FIRST_TOOL + 1

    fun requiredTier(toolNumber: Int): Int? = when (toolNumber) {
        in FIRST_TOOL..FREE_TOOL_LAST -> 0
        in 25..LAST_TOOL -> 1
        else -> null
    }

    fun isUnlocked(
        toolNumber: Int,
        state: VipPassState,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val requiredTier = requiredTier(toolNumber) ?: return false
        if (requiredTier == 0) return true
        return state.expiresAtMillis > nowMillis && state.tier >= requiredTier
    }
}
