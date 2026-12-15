package com.vipplayer.vip

object Phase13Access {
    const val FIRST_TOOL = 19
    const val LAST_TOOL = 30
    const val FREE_TOOL_LAST = 18
    const val TOOL_COUNT = LAST_TOOL - FIRST_TOOL + 1
    fun requiredTier(toolNumber: Int): Int? = if (toolNumber in FIRST_TOOL..LAST_TOOL) 0 else null
    fun isUnlocked(toolNumber: Int, state: VipPassState, nowMillis: Long = System.currentTimeMillis()): Boolean =
        state.isToolUnlocked(toolNumber, nowMillis)
}