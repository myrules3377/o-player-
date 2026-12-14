package com.vipplayer.vip

/** Phase 15 Creator Lab access policy. Tools 41–50 require Tier 4. */
object Phase15Access {
    const val FIRST_TOOL = 41
    const val LAST_TOOL = 50
    const val TOOL_COUNT = LAST_TOOL - FIRST_TOOL + 1

    fun requiredTier(toolNumber: Int): Int? =
        if (toolNumber in FIRST_TOOL..LAST_TOOL) 4 else null

    fun isUnlocked(
        toolNumber: Int,
        state: VipPassState,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val tier = requiredTier(toolNumber) ?: return false
        return state.expiresAtMillis > nowMillis && state.tier >= tier
    }
}
