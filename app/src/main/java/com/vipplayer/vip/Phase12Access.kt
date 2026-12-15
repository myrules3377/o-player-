package com.vipplayer.vip

/** All Phase 12 tools are available locally without advertising. */
object Phase12Access {
    const val FIRST_TOOL = 10
    const val LAST_TOOL = 18
    const val FREE_TOOL_LAST = LAST_TOOL
    fun requiredTier(toolNumber: Int): Int? = if (toolNumber in FIRST_TOOL..LAST_TOOL) 0 else null
    fun isUnlocked(toolNumber: Int, state: VipPassState, nowMillis: Long = System.currentTimeMillis()) = toolNumber in FIRST_TOOL..LAST_TOOL
}