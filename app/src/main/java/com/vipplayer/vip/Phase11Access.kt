package com.vipplayer.vip

/** All Phase 11 tools are available locally; no ad-based entitlement remains. */
object Phase11Access {
    const val TOOL_COUNT = 9
    fun requiredTier(toolNumber: Int): Int? = if (toolNumber in 1..TOOL_COUNT) 0 else null
    fun isUnlocked(toolNumber: Int, state: VipPassState, nowMillis: Long = System.currentTimeMillis()) = toolNumber in 1..TOOL_COUNT
    fun remainingTools(state: VipPassState, nowMillis: Long = System.currentTimeMillis()) = TOOL_COUNT
}