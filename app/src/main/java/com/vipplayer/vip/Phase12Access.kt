package com.vipplayer.vip

object Phase12Access {
    const val FIRST_TOOL = 10
    const val LAST_TOOL = 18
    const val FREE_TOOL_LAST = 9
    fun requiredTier(toolNumber: Int): Int? = if (toolNumber in FIRST_TOOL..LAST_TOOL) 0 else null
    fun isUnlocked(toolNumber: Int, state: VipPassState, nowMillis: Long = System.currentTimeMillis()): Boolean =
        state.isToolUnlocked(toolNumber, nowMillis)
}