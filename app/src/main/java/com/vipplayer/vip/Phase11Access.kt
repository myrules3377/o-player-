package com.vipplayer.vip

/** Only the implemented Phase 11 vault is exposed; incomplete tools are not advertised as unlocked. */
object Phase11Access {
    const val TOOL_COUNT = 1
    const val VAULT_TOOL_ID = 5

    fun requiredTier(toolNumber: Int): Int? = if (toolNumber == VAULT_TOOL_ID) 0 else null

    fun isUnlocked(toolNumber: Int, state: VipPassState, nowMillis: Long = System.currentTimeMillis()): Boolean =
        toolNumber == VAULT_TOOL_ID

    fun remainingTools(state: VipPassState, nowMillis: Long = System.currentTimeMillis()): Int = TOOL_COUNT
}
