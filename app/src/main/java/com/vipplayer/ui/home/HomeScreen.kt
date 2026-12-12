package com.vipplayer.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.activity.compose.BackHandler
import android.widget.Toast
import android.app.Activity
import android.os.SystemClock
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.analytics.AnalyticsManager
import androidx.compose.runtime.LaunchedEffect
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.security.PrivateVaultScreen
import com.vipplayer.ui.library.VideoLibraryScreen
import com.vipplayer.ui.security.SecurityCenterScreen
import com.vipplayer.ui.components.rememberVipHaptics
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText
import com.vipplayer.ui.player.VideoPlayerScreen
import com.vipplayer.ui.music.MusicLibraryScreen
import com.vipplayer.ui.storage.StorageToolsScreen
import com.vipplayer.ui.tools.Phase11ToolsScreen
import com.vipplayer.ui.theme.ThemeStoreScreen
import com.vipplayer.vip.VipPassSheet
import com.vipplayer.vip.VipPassState

private data class HomeDestination(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val destinations = listOf(
    HomeDestination("Home", Icons.Default.Home),
    HomeDestination("Videos", Icons.Default.VideoLibrary),
    HomeDestination("Music", Icons.Default.MusicNote),
    HomeDestination("Folders", Icons.Default.Folder),
    HomeDestination("Settings", Icons.Default.Settings),
    HomeDestination("Tools", Icons.Default.Storage),
    HomeDestination("Themes", Icons.Default.GraphicEq)
)

@Composable
fun HomeScreen(
    appLockEnabled: Boolean,
    decoyModeEnabled: Boolean,
    onAppLockToggle: (Boolean) -> Unit,
    onDecoyModeToggle: (Boolean) -> Unit,
    selectedTheme: String,
    unlockedThemes: Set<String>,
    adStatus: String,
    onThemeSelect: (String) -> Unit,
    onWatchRewardedAd: (String) -> Unit,
    vipPassState: VipPassState,
    vipAdStatus: String,
    onWatchVipAd: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showVault by remember { mutableStateOf(false) }
    var showVipPass by remember { mutableStateOf(false) }
    var activeQueue by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var activeIndex by remember { mutableIntStateOf(0) }
    var lastBackAt by remember { mutableStateOf(0L) }
    val context = LocalContext.current
    val activeVideo = activeQueue.getOrNull(activeIndex)

    LaunchedEffect(selectedTab) {
        val feature = destinations.getOrNull(selectedTab)?.label?.lowercase() ?: "unknown"
        AnalyticsManager.logFeatureUsed(context, feature)
    }
    LaunchedEffect(activeVideo?.first) {
        if (activeVideo != null) AnalyticsManager.logFeatureUsed(context, "video_player")
    }

    BackHandler(enabled = true) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBackAt < 1800L) {
            lastBackAt = 0L
            if (activeVideo != null) {
                activeQueue = emptyList()
                activeIndex = 0
            } else if (showVault) {
                showVault = false
            } else {
                (context as? Activity)?.finish()
            }
        } else {
            lastBackAt = now
            Toast.makeText(
                context,
                if (activeVideo != null) "Player band karne ke liye Back dobara press karein"
                else "O Player se exit karne ke liye Back dobara press karein",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    val haptics = rememberVipHaptics()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VipBlack)
            .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
    ) {
        if (activeVideo != null) {
            Box(Modifier.weight(1f)) {
                val video = activeVideo!!
                VideoPlayerScreen(videoUri = video.first, title = video.second, onBack = { activeQueue = emptyList(); activeIndex = 0 }, onNavigateVideo = { direction ->
                    val next = (activeIndex + direction).coerceIn(0, activeQueue.lastIndex)
                    if (next != activeIndex) activeIndex = next
                })
            }
        } else if (showVault) {
            Box(Modifier.weight(1f)) {
                PrivateVaultScreen(onBack = { showVault = false })
            }
        } else {
            AnimatedContent(
                targetState = selectedTab,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.985f)) togetherWith fadeOut()
                },
                label = "home-tab-content"
            ) { tab ->
                when (tab) {
                    0 -> if (decoyModeEnabled) DecoyDashboard() else HomeDashboard(onOpenVideos = { selectedTab = 1 }, onOpenMusic = { selectedTab = 2 }, onOpenVipPass = { showVipPass = true })
                    1 -> VideoLibraryScreen(onVideoSelected = { queue, index -> activeQueue = queue; activeIndex = index })
                    2 -> MusicLibraryScreen()
                    3 -> VideoLibraryScreen(showFoldersFirst = true, onVideoSelected = { queue, index -> activeQueue = queue; activeIndex = index })
                    5 -> Phase11ToolsScreen(vipPassState = vipPassState, onOpenVipPass = { showVipPass = true }, onOpenVault = { showVault = true })
                    6 -> ThemeStoreScreen(selectedTheme, unlockedThemes, adStatus, onThemeSelect, onWatchRewardedAd)
                    else -> SecurityCenterScreen(appLockEnabled, decoyModeEnabled, onAppLockToggle, onDecoyModeToggle) { showVault = true }
                }
            }
            AnimatedBottomNavigation(
                selectedIndex = selectedTab,
                onSelect = {
                    haptics.tap()
                    selectedTab = it
                }
            )
        }
        if (showVipPass) {
            VipPassSheet(
                state = vipPassState,
                adStatus = vipAdStatus,
                onWatchAd = onWatchVipAd,
                onDismiss = { showVipPass = false }
            )
        }
    }
}

@Composable
private fun HomeDashboard(
    onOpenVideos: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenVipPass: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp, end = 20.dp, top = 24.dp, bottom = 18.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("O PLAYER", color = VipGold, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.5.sp)
                    Text("Your media universe", color = VipText, style = MaterialTheme.typography.headlineMedium)
                }
                Surface(
                    modifier = Modifier.size(46.dp).clip(CircleShape),
                    color = VipSurfaceRaised,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VipBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Search, contentDescription = "Search", tint = VipCyan)
                    }
                }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("WELCOME TO VIP", color = VipCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                            Text("Everything you love, offline.", color = VipText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        }
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VipGold, modifier = Modifier.size(42.dp))
                    }
                    Text("Your private media space is ready. Add media access to discover videos and music on this device.", color = VipMuted, fontSize = 13.sp, lineHeight = 19.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAction("Explore videos", Icons.Default.VideoLibrary, Modifier.weight(1f), onOpenVideos)
                        QuickAction("Explore music", Icons.Default.LibraryMusic, Modifier.weight(1f), onOpenMusic)
                    }
                }
            }
        }
        item {
            QuickAction("Unlock VIP Pass", Icons.Default.GraphicEq, Modifier.fillMaxWidth(), onOpenVipPass)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Your library", color = VipText, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("ON DEVICE", color = VipMuted, fontSize = 10.sp, letterSpacing = 1.2.sp)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LibraryStatCard("VIDEO", "—", Icons.Default.VideoLibrary, VipCyan, Modifier.weight(1f), onOpenVideos)
                LibraryStatCard("AUDIO", "—", Icons.Default.MusicNote, VipGold, Modifier.weight(1f), onOpenMusic)
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(VipCyan.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = VipCyan)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Made for your device", color = VipText, fontWeight = FontWeight.SemiBold)
                        Text("Offline-first • Private • Smooth", color = VipMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(VipSurfaceRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = VipGold, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, color = VipText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LibraryStatCard(
    label: String,
    count: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(modifier = modifier.clickable(onClick = onClick)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            Text(count, color = VipText, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(label, color = VipMuted, fontSize = 10.sp, letterSpacing = 1.4.sp)
        }
    }
}

@Composable
private fun DecoyDashboard() {
    Column(Modifier.fillMaxSize().background(VipBlack).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(78.dp).clip(RoundedCornerShape(24.dp)).background(VipSurfaceRaised), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = VipCyan, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("My Media", color = VipText, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text("Your media library is ready when you are.", color = VipMuted, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        Text("Neutral home view • Decoy Mode", color = VipGold, fontSize = 11.sp)
    }
}

@Composable
private fun LibraryPlaceholder(title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxSize().background(VipBlack).padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(82.dp).clip(RoundedCornerShape(26.dp)).background(VipSurfaceRaised),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VipGold, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(title, color = VipText, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = VipMuted, fontSize = 14.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(12.dp))
        Text("Library tools are coming in the next phases.", color = VipCyan, fontSize = 11.sp)
    }
}

@Composable
private fun FloatingMiniPlayer() {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(VipGold.copy(alpha = 0.22f), VipCyan.copy(alpha = 0.12f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VipGold)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Nothing playing", color = VipText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Choose a video or track to begin", color = VipMuted, fontSize = 10.sp)
            }
            Icon(Icons.Default.PlayArrow, contentDescription = "Playback unavailable until media is selected", tint = VipMuted.copy(alpha = 0.45f), modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.SkipNext, contentDescription = null, tint = VipMuted.copy(alpha = 0.30f), modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun AnimatedBottomNavigation(selectedIndex: Int, onSelect: (Int) -> Unit) {
    Surface(color = VipSurface.copy(alpha = 0.98f), shadowElevation = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEachIndexed { index, destination ->
                val selected = selectedIndex == index
                val tint by animateColorAsState(
                    targetValue = if (selected) VipGold else VipMuted,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "nav-color"
                )
                Column(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(index) }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(destination.icon, contentDescription = destination.label, tint = tint, modifier = Modifier.size(if (selected) 23.dp else 21.dp))
                    Text(destination.label, color = tint, fontSize = 9.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    Box(
                        modifier = Modifier.width(if (selected) 16.dp else 4.dp).height(2.dp)
                            .clip(CircleShape).background(if (selected) VipGold else Color.Transparent)
                    )
                }
            }
        }
    }
}
