package com.vipplayer.ui.home

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vipplayer.ads.OPlayerRewardedAds
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.components.rememberVipHaptics
import com.vipplayer.ui.library.VideoLibraryScreen
import com.vipplayer.ui.gallery.GalleryScreen
import com.vipplayer.ui.voice.OfflineVoiceStudioScreen
import com.vipplayer.ui.language.LanguageSettingsScreen
import com.vipplayer.ui.language.appText
import com.vipplayer.ui.music.MusicLibraryScreen
import com.vipplayer.ui.player.VideoPlayerScreen
import com.vipplayer.ui.security.EncryptedPrivateVaultScreen
import com.vipplayer.ui.security.SecurityCenterScreen
import com.vipplayer.ui.storage.StorageToolsScreen
import com.vipplayer.ui.tools.Phase13ToolsScreen
import com.vipplayer.ui.tools.Phase15ToolsScreen
import com.vipplayer.ui.theme.ThemeStoreScreen
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText
import com.vipplayer.ui.tools.Phase11ToolsScreen
import com.vipplayer.vip.VipPassState
import com.vipplayer.vip.VipPassStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private data class HomeDestination(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private data class MediaCounts(val videos: Int = 0, val audio: Int = 0)

private val destinations = listOf(
    HomeDestination("Home", Icons.Default.Home),
    HomeDestination("Videos", Icons.Default.VideoLibrary),
    HomeDestination("Gallery", Icons.Default.PhotoLibrary),
    HomeDestination("Music", Icons.Default.MusicNote),
    HomeDestination("Tools", Icons.Default.Storage),
    HomeDestination("More", Icons.Default.GraphicEq)
)

@Composable
fun HomeScreen(
    appLockEnabled: Boolean,
    appLanguage: String,
    onLanguageChange: (String) -> Unit,
    decoyModeEnabled: Boolean,
    onAppLockToggle: (Boolean) -> Unit,
    onDecoyModeToggle: (Boolean) -> Unit,
    selectedTheme: String,
    unlockedThemes: Set<String>,
    onThemeSelect: (String) -> Unit,
    vipPassState: VipPassState,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showVault by remember { mutableStateOf(false) }
    var showVideoEditor by remember { mutableStateOf(false) }
    var editorVideoUri by remember { mutableStateOf<String?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var searchTarget by remember { mutableStateOf("Videos") }
    var videoSearchQuery by remember { mutableStateOf("") }
    var audioSearchQuery by remember { mutableStateOf("") }
    var moreRoute by remember { mutableStateOf<String?>(null) }
    var activeQueue by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var activeIndex by remember { mutableIntStateOf(0) }
    var lastBackAt by remember { mutableStateOf(0L) }
    var currentVipPassState by remember(vipPassState) { mutableStateOf(vipPassState) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun requestToolUnlock(toolId: Int) {
        val activity = context as? Activity
        if (activity == null) {
            Toast.makeText(context, "Cannot open rewarded ad right now.", Toast.LENGTH_SHORT).show()
            return
        }
        OPlayerRewardedAds.showRewarded(activity, onRewardEarned = {
            scope.launch {
                runCatching { VipPassStore.unlockTool(context, toolId) }
                    .onSuccess {
                        currentVipPassState = VipPassStore.read(context)
                        Toast.makeText(context, "Tool unlocked for 24 hours.", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { Toast.makeText(context, "Could not save the unlock. Please try again.", Toast.LENGTH_SHORT).show() }
            }
        }, onUnavailable = { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        })
    }
    fun requestThemeUnlock(themeId: String) {
        val activity = context as? Activity
        if (activity == null) {
            Toast.makeText(context, "Cannot open rewarded ad right now.", Toast.LENGTH_SHORT).show()
            return
        }
        OPlayerRewardedAds.showRewarded(activity, onRewardEarned = {
            scope.launch {
                runCatching { VipPassStore.unlockTheme(context, themeId) }
                    .onSuccess {
                        currentVipPassState = VipPassStore.read(context)
                        Toast.makeText(context, "Theme unlocked for 24 hours.", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { Toast.makeText(context, "Could not save the unlock. Please try again.", Toast.LENGTH_SHORT).show() }
            }
        }, onUnavailable = { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        })
    }
    val activeVideo = activeQueue.getOrNull(activeIndex)
    val haptics = rememberVipHaptics()

    BackHandler(enabled = true) {
        when {
            showSearch -> showSearch = false
            showVideoEditor -> { showVideoEditor = false; editorVideoUri = null }
            showVault -> showVault = false
            activeVideo != null -> { activeQueue = emptyList(); activeIndex = 0 }
            selectedTab == 5 && moreRoute != null -> moreRoute = null
            selectedTab != 0 -> { selectedTab = 0; moreRoute = null }
            else -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackAt < 1800L) {
                    lastBackAt = 0L
                    (context as? Activity)?.finish()
                } else {
                    lastBackAt = now
                    Toast.makeText(context, "O Player se exit karne ke liye Back dobara press karein", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(VipBlack)
            .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    ) {
        when {
            showVideoEditor -> Box(Modifier.weight(1f)) {
                Phase13ToolsScreen(
                    vipPassState = currentVipPassState,
                    onBack = { showVideoEditor = false; editorVideoUri = null },
                    onOpenVipPass = { selectedTab = 4 },
                    initialVideoUri = editorVideoUri,
                    onRequestRewardUnlock = { requestToolUnlock(it) }
                )
            }
            activeVideo != null -> Box(Modifier.weight(1f)) {
                val video = activeVideo
                VideoPlayerScreen(
                    videoUri = video.first,
                    title = video.second,
                    onBack = { activeQueue = emptyList(); activeIndex = 0 },
                    onOpenEditor = {
                        editorVideoUri = video.first
                        showVideoEditor = true
                        activeQueue = emptyList()
                        activeIndex = 0
                    },
                    onNavigateVideo = { direction ->
                        val next = (activeIndex + direction).coerceIn(0, activeQueue.lastIndex)
                        if (next != activeIndex) activeIndex = next
                    }
                )
            }
            showVault -> Box(Modifier.weight(1f)) { EncryptedPrivateVaultScreen(onBack = { showVault = false }) }
            else -> {
                AnimatedContent(
                    targetState = selectedTab,
                    modifier = Modifier.weight(1f),
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.985f)) togetherWith fadeOut() },
                    label = "home-tab-content"
                ) { tab ->
                    when (tab) {
                        0 -> if (decoyModeEnabled) DecoyDashboard() else HomeDashboard(
                            onOpenVideos = { selectedTab = 1 },
                            onOpenMusic = { selectedTab = 3 },
                            onOpenVipPass = { selectedTab = 4 },
                            onOpenSearch = { showSearch = true }
                        )
                        1 -> VideoLibraryScreen(
                            initialSearchQuery = videoSearchQuery,
                            languageCode = appLanguage,
                            onVideoSelected = { queue, index -> activeQueue = queue; activeIndex = index }
                        )
                        2 -> GalleryScreen()
                        3 -> MusicLibraryScreen(initialSearchQuery = audioSearchQuery)
                        4 -> Phase11ToolsScreen(
                            vipPassState = vipPassState,
                            onOpenVipPass = { selectedTab = 4 },
                            onOpenVault = { showVault = true },
                            onRequestRewardUnlock = { requestToolUnlock(it) }
                        )
                        else -> {
                            val route = moreRoute
                            when (route) {
                                "folders" -> MoreSubScreen("Folders", onBack = { moreRoute = null }) { VideoLibraryScreen(showFoldersFirst = true, languageCode = appLanguage, onVideoSelected = { queue, index -> activeQueue = queue; activeIndex = index }) }
                                "gallery" -> MoreSubScreen("Pictures / Gallery", onBack = { moreRoute = null }) { GalleryScreen() }
                                "voice" -> MoreSubScreen("Offline Voice Studio", onBack = { moreRoute = null }) { OfflineVoiceStudioScreen(onBack = { moreRoute = null }) }
                                "security" -> MoreSubScreen("Security", onBack = { moreRoute = null }) { SecurityCenterScreen(appLockEnabled, decoyModeEnabled, onAppLockToggle, onDecoyModeToggle) { showVault = true } }
                                "themes" -> MoreSubScreen("Themes", onBack = { moreRoute = null }) { ThemeStoreScreen(selectedTheme, unlockedThemes, currentVipPassState, onThemeSelect, onRequestRewardUnlock = { requestThemeUnlock(it) }) }
                                "storage" -> MoreSubScreen("Storage", onBack = { moreRoute = null }) { StorageToolsScreen() }
                                "language" -> MoreSubScreen("Language", onBack = { moreRoute = null }) { LanguageSettingsScreen(appLanguage, onLanguageChange) }
                                "creator" -> MoreSubScreen("Creator Lab", onBack = { moreRoute = null }) {
                                    Phase15ToolsScreen(
                                        vipPassState = vipPassState,
                                        onBack = { moreRoute = null },
                                        onOpenVipPass = { selectedTab = 4 },
                                        onRequestRewardUnlock = { requestToolUnlock(it) }
                                    )
                                }
                                "vault" -> { LaunchedEffect(Unit) { showVault = true; moreRoute = null }; MoreHub(onOpen = { moreRoute = it }) }
                                else -> MoreHub(onOpen = { moreRoute = it })
                            }
                        }
                    }
                }
                AnimatedBottomNavigation(selectedIndex = selectedTab, onSelect = {
                    haptics.tap()
                    selectedTab = it
                    if (it != 5) moreRoute = null
                })
            }
        }
        if (showSearch) {
            SearchDialog(
                query = searchText,
                onQueryChange = { searchText = it },
                target = searchTarget,
                onTargetChange = { searchTarget = it },
                onDismiss = { showSearch = false },
                onSearch = {
                    if (searchTarget == "Videos") {
                        videoSearchQuery = searchText.trim()
                        selectedTab = 1
                    } else {
                        audioSearchQuery = searchText.trim()
                        selectedTab = 3
                    }
                    showSearch = false
                }
            )
        }
    }
}

@Composable
private fun HomeDashboard(
    onOpenVideos: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenVipPass: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val context = LocalContext.current
    var counts by remember { mutableStateOf(MediaCounts()) }
    var scanning by remember { mutableStateOf(true) }
    var scanMessage by remember { mutableStateOf("Checking your device library…") }

    suspend fun refreshCounts() {
        scanning = true
        val result = withContext(Dispatchers.IO) { readMediaCounts(context) }
        counts = result.first
        scanMessage = result.second
        scanning = false
    }

    LaunchedEffect(Unit) { refreshCounts() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("O PLAYER"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.6.sp)
                    Text(appText("Your media, beautifully."), color = VipText, style = MaterialTheme.typography.headlineMedium)
                    Text(appText("PRIVATE  •  OFFLINE-FIRST  •  YOURS"), color = VipMuted, fontSize = 9.sp, letterSpacing = 1.15.sp)
                }
                Surface(
                    modifier = Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onOpenSearch),
                    color = VipSurfaceRaised,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VipBorder),
                    shadowElevation = 6.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Search, contentDescription = "Search your library", tint = VipCyan, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF24202A), Color(0xFF101C25), VipSurfaceRaised)))
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(appText("O PLAYER • ALL FEATURES"), color = VipCyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.7.sp)
                            Text(appText("Everything in\none beautiful place."), color = VipText, fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Box(Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(VipGold.copy(alpha = .22f), VipCyan.copy(alpha = .12f)))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VipGold, modifier = Modifier.size(36.dp))
                        }
                    }
                    Text(appText("Your videos and music stay on this device. Explore your library or jump straight into your next session."), color = VipMuted, fontSize = 12.sp, lineHeight = 18.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Button(
                            onClick = onOpenVideos,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(appText("Explore videos"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onOpenMusic,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VipSurfaceRaised, contentColor = VipText),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(appText("Explore music"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("YOUR LIBRARY"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.7.sp)
                    Text(appText("On this device"), color = VipText, style = MaterialTheme.typography.titleLarge)
                }
                Text(if (scanning) "SCANNING" else "LOCAL MEDIA", color = VipMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                LibraryStatCard("VIDEOS", if (scanning) "…" else counts.videos.toString(), Icons.Default.VideoLibrary, VipCyan, Modifier.weight(1f), onOpenVideos)
                LibraryStatCard("AUDIO TRACKS", if (scanning) "…" else counts.audio.toString(), Icons.Default.MusicNote, VipGold, Modifier.weight(1f), onOpenMusic)
            }
            if (!scanning && scanMessage.isNotBlank()) {
                Text(scanMessage, color = VipMuted, fontSize = 9.sp, modifier = Modifier.padding(top = 7.dp, start = 3.dp))
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth().clickable(onClick = onOpenVipPass)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(VipGold.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VipGold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(appText("Explore all features"), color = VipText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(appText("All tools are available without ads"), color = VipMuted, fontSize = 10.sp)
                    }
                    Text(appText("VIEW"), color = VipCyan, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(VipCyan.copy(alpha = .10f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = VipCyan)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(appText("Designed around your privacy"), color = VipText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text(appText("Local library • No media upload • Smooth playback"), color = VipMuted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

private suspend fun readMediaCounts(context: Context): Pair<MediaCounts, String> {
    fun allowed(permission: String): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    val videoAllowed = when {
        Build.VERSION.SDK_INT >= 34 -> allowed(Manifest.permission.READ_MEDIA_VIDEO) || allowed(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 -> allowed(Manifest.permission.READ_MEDIA_VIDEO)
        else -> allowed(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val audioAllowed = if (Build.VERSION.SDK_INT >= 33) allowed(Manifest.permission.READ_MEDIA_AUDIO) else allowed(Manifest.permission.READ_EXTERNAL_STORAGE)
    fun count(uri: android.net.Uri): Int = runCatching {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { it.count } ?: 0
    }.getOrDefault(0)
    val videoCount = if (videoAllowed) count(MediaStore.Video.Media.EXTERNAL_CONTENT_URI) else 0
    val audioCount = if (audioAllowed) count(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI) else 0
    val message = when {
        !videoAllowed && !audioAllowed -> "Allow media access in the library tabs to show your counts."
        !videoAllowed -> "Video access not granted yet."
        !audioAllowed -> "Audio access not granted yet."
        else -> "Your media is indexed locally on this device."
    }
    return MediaCounts(videoCount, audioCount) to message
}

@Composable
private fun SearchDialog(
    query: String,
    onQueryChange: (String) -> Unit,
    target: String,
    onTargetChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSearch: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appText("Search videos & music"), color = VipText, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(appText("Title, artist or filename")) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = VipText,
                        unfocusedTextColor = VipText,
                        focusedIndicatorColor = VipCyan,
                        unfocusedIndicatorColor = VipBorder,
                        focusedLabelColor = VipCyan,
                        unfocusedLabelColor = VipMuted
                    )
                )
                Text(appText("SEARCH IN"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = target == "Videos", onClick = { onTargetChange("Videos") }, label = { Text(appText("Videos")) })
                    FilterChip(selected = target == "Music", onClick = { onTargetChange("Music") }, label = { Text(appText("Music")) })
                }
            }
        },
        confirmButton = { TextButton(onClick = onSearch, enabled = query.isNotBlank()) { Text(appText("Search device"), color = VipGold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(appText("Cancel"), color = VipMuted) } },
        containerColor = VipSurfaceRaised
    )
}

@Composable
private fun MoreHub(onOpen: (String) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            Text(appText("MORE"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text(appText("Your player, your way."), color = VipText, style = MaterialTheme.typography.headlineMedium)
            Text(appText("Manage your library, privacy and app experience."), color = VipMuted, fontSize = 12.sp)
        }
        item { MoreCard("Folders", "Browse videos by folder", Icons.Default.Folder) { onOpen("folders") } }
        item { MoreCard("Pictures / Gallery", "Browse photos stored on this device", Icons.Default.PhotoLibrary) { onOpen("gallery") } }
        item { MoreCard("Offline Voice Studio", "20 local voice styles • process WAV without internet", Icons.Default.GraphicEq) { onOpen("voice") } }
        item { MoreCard("Security & privacy", "App lock, decoy mode and private vault", Icons.Default.Lock) { onOpen("security") } }
        item { MoreCard("Themes", "Choose your visual style", Icons.Default.GraphicEq) { onOpen("themes") } }
        item { MoreCard("Storage tools", "Review device media and O Player cache", Icons.Default.Storage) { onOpen("storage") } }
        item { MoreCard("Language", "Choose your app language", Icons.Default.Language) { onOpen("language") } }
        item { MoreCard("Creator Lab", "Offline video and audio conversion tools", Icons.Default.VideoLibrary) { onOpen("creator") } }
    }
}

@Composable
private fun MoreCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(VipCyan.copy(alpha = .10f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = VipCyan)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(appText(title), color = VipText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(appText(subtitle), color = VipMuted, fontSize = 10.sp)
            }
            Text(appText("OPEN"), color = VipGold, fontSize = 9.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun MoreSubScreen(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.ArrowBack,
                contentDescription = "Back to More",
                tint = VipCyan,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(9.dp)
            )
            Text(appText(title), color = VipGold, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        Box(Modifier.weight(1f)) { content() }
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
    GlassCard(modifier.clickable(onClick = onClick)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(23.dp))
            Text(count, color = VipText, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(label, color = VipMuted, fontSize = 9.sp, letterSpacing = 1.1.sp)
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
        Text(appText("My Media"), color = VipText, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(appText("Your media library is ready when you are."), color = VipMuted, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        Text(appText("Neutral home view • Decoy Mode"), color = VipGold, fontSize = 11.sp)
    }
}

@Composable
private fun AnimatedBottomNavigation(selectedIndex: Int, onSelect: (Int) -> Unit) {
    Surface(color = VipSurface.copy(alpha = .98f), shadowElevation = 14.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp),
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
                    Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                        .clickable { onSelect(index) }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(destination.icon, contentDescription = destination.label, tint = tint, modifier = Modifier.size(if (selected) 23.dp else 21.dp))
                    Text(appText(destination.label), color = tint, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    Box(
                        Modifier.width(if (selected) 17.dp else 4.dp).height(2.dp)
                            .clip(CircleShape).background(if (selected) VipGold else Color.Transparent)
                    )
                }
            }
        }
    }
}
