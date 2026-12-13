package com.vipplayer.vip

/**
 * Phase 13 access policy. Tools 19–30 are Diamond-tier video editing tools.
 * VIP state is a local convenience gate, not server-verified entitlement.
 */
object Phase13Access {
    const val FIRST_TOOL = 19
    const val LAST_TOOL = 30
    const val TOOL_COUNT = LAST_TOOL - FIRST_TOOL + 1

    fun requiredTier(toolNumber: Int): Int? =
        if (toolNumber in FIRST_TOOL..LAST_TOOL) 4 else null

    fun isUnlocked(
        toolNumber: Int,
        state: VipPassState,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val requiredTier = requiredTier(toolNumber) ?: return false
        return state.expiresAtMillis > nowMillis && state.tier >= requiredTier
    }
}
