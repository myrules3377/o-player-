package com.vipplayer.vip

object Phase12Access {
    const val FIRST_TOOL = 10
    const val LAST_TOOL = 18

    fun requiredTier(toolNumber: Int): Int? = when (toolNumber) {
        10 -> 2
        in 11..14 -> 3
        in 15..18 -> 4
        else -> null
    }

    fun isUnlocked(toolNumber: Int, state: VipPassState, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val tier = requiredTier(toolNumber) ?: return false
        return state.expiresAtMillis > nowMillis && state.tier >= tier
    }
}
