package com.vipplayer.vip

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipText
import kotlinx.coroutines.flow.first

private val Context.vipAccessDataStore by preferencesDataStore(name = "oplayer_vip_access")
private val TOOL_UNLOCKS = stringPreferencesKey("rewarded_tool_unlocks")
private val THEME_UNLOCKS = stringPreferencesKey("rewarded_theme_unlocks")
private val VOICE_CHANGER_TRIAL_STARTED = androidx.datastore.preferences.core.booleanPreferencesKey("voice_changer_trial_started")
private const val UNLOCK_DURATION_MILLIS = 24L * 60L * 60L * 1000L

object RewardedFeatureCatalog {
    val lockedToolIds: Set<Int> = (10..18).toSet() + setOf(41, 42, 43)
    val lockedThemeIds: Set<String> = setOf("ocean", "carbon", "violet", "crimson", "arctic", "forest", "rose", "graphite")
    const val UNLOCK_DURATION_HOURS = 24
}

data class VipPassState(
    val tier: Int = 0,
    val expiresAtMillis: Long = 0L,
    val rewardedTools: Map<Int, Long> = emptyMap(),
    val rewardedThemes: Map<String, Long> = emptyMap()
) {
    val isActive: Boolean get() = tier > 0 && expiresAtMillis > System.currentTimeMillis()
    val unlockedToolCount: Int get() = rewardedTools.count { it.value > System.currentTimeMillis() }
    fun isToolUnlocked(toolId: Int, nowMillis: Long = System.currentTimeMillis()): Boolean =
        toolId !in RewardedFeatureCatalog.lockedToolIds || (rewardedTools[toolId] ?: 0L) > nowMillis || isActive
    fun isThemeUnlocked(themeId: String, nowMillis: Long = System.currentTimeMillis()): Boolean =
        themeId !in RewardedFeatureCatalog.lockedThemeIds || (rewardedThemes[themeId] ?: 0L) > nowMillis || isActive
}

object VipPassStore {
    private fun parseUnlocks(raw: String?): Map<String, Long> =
        raw.orEmpty().split(';').mapNotNull { entry ->
            val parts = entry.split('=', limit = 2)
            if (parts.size != 2) null else parts[0] to parts[1].toLongOrNull()
        }.mapNotNull { (key, expiry) -> expiry?.let { key to it } }
            .filter { it.second > System.currentTimeMillis() }.toMap()

    private fun encodeUnlocks(values: Map<String, Long>): String =
        values.filterValues { it > System.currentTimeMillis() }.entries.joinToString(";") { "${it.key}=${it.value}" }

    suspend fun read(context: Context): VipPassState {
        val preferences = context.vipAccessDataStore.data.first()
        val tools = parseUnlocks(preferences[TOOL_UNLOCKS]).mapNotNull { (key, expiry) ->
            key.toIntOrNull()?.let { it to expiry }
        }.toMap()
        return VipPassState(rewardedTools = tools, rewardedThemes = parseUnlocks(preferences[THEME_UNLOCKS]))
    }

    suspend fun ensureVoiceChangerTrial(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        context.vipAccessDataStore.edit { preferences ->
            if (preferences[VOICE_CHANGER_TRIAL_STARTED] != true) {
                val current = parseUnlocks(preferences[TOOL_UNLOCKS]).toMutableMap()
                if ((current["11"] ?: 0L) <= nowMillis) {
                    current["11"] = nowMillis + UNLOCK_DURATION_MILLIS
                }
                preferences[TOOL_UNLOCKS] = encodeUnlocks(current)
                preferences[VOICE_CHANGER_TRIAL_STARTED] = true
            }
        }
    }

    suspend fun unlockTool(context: Context, toolId: Int, nowMillis: Long = System.currentTimeMillis()) {
        require(toolId in RewardedFeatureCatalog.lockedToolIds)
        context.vipAccessDataStore.edit { preferences ->
            val current = parseUnlocks(preferences[TOOL_UNLOCKS]).toMutableMap()
            current[toolId.toString()] = nowMillis + UNLOCK_DURATION_MILLIS
            preferences[TOOL_UNLOCKS] = encodeUnlocks(current)
        }
    }

    suspend fun unlockTheme(context: Context, themeId: String, nowMillis: Long = System.currentTimeMillis()) {
        require(themeId in RewardedFeatureCatalog.lockedThemeIds)
        context.vipAccessDataStore.edit { preferences ->
            val current = parseUnlocks(preferences[THEME_UNLOCKS]).toMutableMap()
            current[themeId] = nowMillis + UNLOCK_DURATION_MILLIS
            preferences[THEME_UNLOCKS] = encodeUnlocks(current)
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun VipPassSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = VipSurface, contentColor = VipText) {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("O PLAYER • VIP ACCESS", color = VipGold, style = MaterialTheme.typography.headlineSmall)
            Text("Core video and audio playback stays free. Selected Creator tools and premium themes can be unlocked for 24 hours after a completed rewarded ad.", color = VipMuted)
            Text("No unlock is granted when an ad is skipped, closed early, unavailable, or fails.", color = VipCyan)
            TextButton(onClick = onDismiss) { Text("Close", color = VipGold) }
        }
    }
}
