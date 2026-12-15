package com.vipplayer.vip

/** All Creator Lab tools are available locally without advertising. */
object Phase15Access {
    const val FIRST_TOOL = 41
    const val LAST_TOOL = 50
    const val TOOL_COUNT = LAST_TOOL - FIRST_TOOL + 1
    fun requiredTier(toolNumber: Int): Int? = if (toolNumber in FIRST_TOOL..LAST_TOOL) 0 else null
    fun isUnlocked(toolNumber: Int, state: VipPassState, nowMillis: Long = System.currentTimeMillis()) = toolNumber in FIRST_TOOL..LAST_TOOL
}