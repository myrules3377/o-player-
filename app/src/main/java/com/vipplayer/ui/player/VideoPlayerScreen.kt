package com.vipplayer.ui.player

import com.vipplayer.ui.language.appText
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.common.PlaybackException
import androidx.media3.ui.PlayerView
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.AspectRatioFrameLayout
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipText
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    videoUri: String,
    title: String,
    onBack: () -> Unit,
    onNavigateVideo: (Int) -> Unit = {},
    onOpenEditor: () -> Unit = {}
) {
    val context = LocalContext.current
    val gesturePrefs = remember(context) { context.getSharedPreferences("phase12_gesture_preferences", android.content.Context.MODE_PRIVATE) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioManager = remember(context) { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    val hostActivity = context.findHostActivity()
    val systemBarsController = remember(hostActivity) { hostActivity?.window?.let { WindowInsetsControllerCompat(it, it.decorView) } }

    // Video playback follows the device sensors so rotating the phone enters landscape.
    // Restore the user's previous orientation policy and system bars when leaving the player.
    DisposableEffect(hostActivity) {
        val previousOrientation = hostActivity?.requestedOrientation
        hostActivity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        val window = hostActivity?.window
        val controller = systemBarsController
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (previousOrientation != null) {
                hostActivity?.requestedOrientation = previousOrientation
            }
        }
    }
    // Attach the listener before preparing so fast failures are never missed.
    val player = remember(videoUri) {
        ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true)).build()
    }
    var isPlaying by remember(player) { mutableStateOf(false) }
    var resumeAfterLifecyclePause by remember(player) { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var touchLocked by remember { mutableStateOf(false) }
    var duration by remember(player) { mutableLongStateOf(0L) }
    var position by remember(player) { mutableLongStateOf(0L) }
    var fitMode by remember { mutableStateOf(false) }
    var showProStudio by remember { mutableStateOf(false) }
    var subtitleEnabled by remember { mutableStateOf(true) }
    var subtitleSize by remember { mutableStateOf(0.055f) }
    var subtitleColor by remember { mutableStateOf(Color.White) }
    var subtitleBottomPadding by remember { mutableStateOf(0.08f) }
    var tracksVersion by remember { mutableStateOf(0) }
    var subtitleStatus by remember { mutableStateOf("No external subtitle loaded") }
    var playbackSpeed by remember { mutableStateOf(1f) }
    var gestureIndicator by remember { mutableStateOf<String?>(null) }
    var playbackError by remember(videoUri) { mutableStateOf<String?>(null) }
    var lastTapAt by remember { mutableLongStateOf(0L) }
    var showPlayerMenu by remember { mutableStateOf(false) }
    var pendingSingleTap by remember { mutableStateOf<Job?>(null) }
    val playerScope = rememberCoroutineScope()
    LaunchedEffect(controlsVisible, touchLocked) { if (!controlsVisible || touchLocked) showPlayerMenu = false }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val extension = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
            val mimeType = when (extension) {
                "srt" -> MimeTypes.APPLICATION_SUBRIP
                "vtt" -> MimeTypes.TEXT_VTT
                "ssa", "ass" -> MimeTypes.TEXT_SSA
                else -> null
            }
            if (mimeType == null) {
                subtitleStatus = "Unsupported file. Choose SRT, VTT, SSA or ASS."
            } else {
                try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
                val savedPosition = player.currentPosition
                val wasPlaying = player.isPlaying
                val subtitle = MediaItem.SubtitleConfiguration.Builder(uri).setMimeType(mimeType).setLanguage("und").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
                val item = MediaItem.Builder().setUri(Uri.parse(videoUri)).setSubtitleConfigurations(listOf(subtitle)).build()
                player.setMediaItem(item)
                player.prepare()
                player.seekTo(savedPosition)
                player.playWhenReady = wasPlaying
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitleEnabled).build()
                subtitleStatus = "Subtitle loaded: ." + extension
            }
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlayerError(error: PlaybackException) {
                playbackError = "This file could not be decoded (${error.errorCodeName}). The video may use a codec not supported by this device/player."
                isPlaying = false
            }
            override fun onPlaybackStateChanged(state: Int) {
                duration = player.duration.coerceAtLeast(0L)
            }
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                tracksVersion++
            }
        }
        player.addListener(listener)
        player.setMediaItem(MediaItem.fromUri(Uri.parse(videoUri)))
        player.prepare()
        player.playWhenReady = true
        onDispose {
            pendingSingleTap?.cancel()
            player.removeListener(listener)
            player.release()
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    resumeAfterLifecyclePause = player.isPlaying
                    player.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (resumeAfterLifecyclePause) player.play()
                    resumeAfterLifecyclePause = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            delay(500)
        }
    }

    Box(Modifier.fillMaxSize().background(VipBlack)) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    useController = false
                    this.player = player
                    setKeepContentOnPlayerReset(true)
                    subtitleView?.setApplyEmbeddedStyles(false)
                    subtitleView?.setStyle(CaptionStyleCompat(subtitleColor.toArgb(), android.graphics.Color.argb(150, 0, 0, 0), android.graphics.Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_OUTLINE, android.graphics.Color.BLACK, null))
                    subtitleView?.setFractionalTextSize(subtitleSize)
                    subtitleView?.setBottomPaddingFraction(subtitleBottomPadding)
                    resizeMode = if (fitMode) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            update = {
                it.player = player
                it.subtitleView?.setApplyEmbeddedStyles(false)
                it.subtitleView?.setStyle(CaptionStyleCompat(subtitleColor.toArgb(), android.graphics.Color.argb(150, 0, 0, 0), android.graphics.Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_OUTLINE, android.graphics.Color.BLACK, null))
                it.subtitleView?.setFractionalTextSize(subtitleSize)
                it.subtitleView?.setBottomPaddingFraction(subtitleBottomPadding)
                it.resizeMode = if (fitMode) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!touchLocked) {
            Box(
                Modifier.fillMaxSize().pointerInput(player, touchLocked) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalX = 0f
                        var totalY = 0f
                        var moved = false
                        var navigated = false
                        val isBrightnessSide = down.position.x < size.width / 2f
                        val startVolume = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
                        val maxVolume = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val currentBrightness = hostActivity?.window?.attributes?.screenBrightness ?: -1f
                        val startBrightness = if (currentBrightness in 0.01f..1f) currentBrightness else 0.5f
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y
                            if (kotlin.math.abs(totalX) + kotlin.math.abs(totalY) > 12f) moved = true
                            if (moved) {
                                if (kotlin.math.abs(totalX) > kotlin.math.abs(totalY) && kotlin.math.abs(totalX) > 36f && gesturePrefs.getBoolean("horizontal_navigation", true)) {
                                    if (!navigated) {
                                        onNavigateVideo(if (totalX < 0f) 1 else -1)
                                        gestureIndicator = if (totalX < 0f) "Next video" else "Previous video"
                                        navigated = true
                                    }
                                } else if (kotlin.math.abs(totalY) > kotlin.math.abs(totalX) && gesturePrefs.getBoolean("vertical_controls", true)) {
                                    if (isBrightnessSide) {
                                        val next = (startBrightness - totalY / size.height.toFloat()).coerceIn(0.01f, 1f)
                                        hostActivity?.window?.let { window ->
                                            val attributes = window.attributes
                                            attributes.screenBrightness = next
                                            window.attributes = attributes
                                        }
                                        gestureIndicator = "Brightness ${(next * 100).roundToInt()}%"
                                    } else {
                                        val next = (startVolume - (totalY / size.height.toFloat() * maxVolume * 1.5f).roundToInt()).coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, next, 0)
                                        gestureIndicator = "Volume ${next * 100 / maxVolume}%"
                                    }
                                }
                                change.consume()
                            }
                        }
                        if (!moved) {
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (lastTapAt != 0L && now - lastTapAt <= 350L) {
                                pendingSingleTap?.cancel()
                                pendingSingleTap = null
                                systemBarsController?.hide(WindowInsetsCompat.Type.systemBars())
                                controlsVisible = false
                                lastTapAt = 0L
                            } else {
                                lastTapAt = now
                                pendingSingleTap?.cancel()
                                pendingSingleTap = playerScope.launch {
                                    delay(350L)
                                    controlsVisible = !controlsVisible
                                    lastTapAt = 0L
                                    pendingSingleTap = null
                                }
                            }
                        }
                        gestureIndicator = null
                    }
                }
            )
        }

        if (playbackError != null) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(28.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.82f))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(appText("Playback not supported"), color = VipGold, fontWeight = FontWeight.Bold)
                Text(playbackError!!, color = VipText, fontSize = 12.sp)
                Text(appText("Try another video format or a device-supported codec. O Player does not install large third-party codec packs."), color = VipMuted, fontSize = 11.sp)
                TextButton(onClick = onBack) { Text(appText("Back to videos"), color = VipCyan) }
            }
        }

        if (gestureIndicator != null && !touchLocked) {
            Text(
                gestureIndicator!!,
                color = VipGold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }

        if (controlsVisible && !touchLocked) {
            Column(
                Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.58f))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = VipText)
                    }
                    Text(title, color = VipText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { showPlayerMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Player settings", tint = VipText)
                        }
                        DropdownMenu(expanded = showPlayerMenu, onDismissRequest = { showPlayerMenu = false }) {
                            DropdownMenuItem(text = { Text(appText("Subtitles and audio tracks")) }, onClick = { showPlayerMenu = false; showProStudio = true })
                            DropdownMenuItem(text = { Text(appText("Edit video")) }, onClick = { showPlayerMenu = false; onOpenEditor() })
                            DropdownMenuItem(text = { Text(appText("Playback speed: ${playbackSpeed}x")) }, onClick = { showPlayerMenu = false; showProStudio = true })
                            DropdownMenuItem(text = { Text(if (fitMode) "Screen fit: Zoom" else "Screen fit: Fit") }, onClick = { fitMode = !fitMode; showPlayerMenu = false })
                            DropdownMenuItem(text = { Text(appText("Lock touch controls")) }, onClick = { showPlayerMenu = false; touchLocked = true; controlsVisible = false })
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Slider(
                    value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                    onValueChange = { position = it.toLong() },
                    onValueChangeFinished = { player.seekTo(position) },
                    valueRange = 0f..duration.coerceAtLeast(1L).toFloat()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatTime(position) + " / " + formatTime(duration), color = VipMuted, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L)) }) {
                        Icon(Icons.Default.Replay10, contentDescription = "Back 10 seconds", tint = VipText)
                    }
                    IconButton(onClick = {
                        if (player.isPlaying) player.pause() else player.play()
                    }) {
                        Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = VipGold, modifier = Modifier.size(32.dp))
                    }
                    IconButton(onClick = { player.seekTo((player.currentPosition + 10_000L).coerceAtMost(duration)) }) {
                        Icon(Icons.Default.Forward10, contentDescription = "Forward 10 seconds", tint = VipText)
                    }
                    IconButton(onClick = { fitMode = !fitMode }) {
                        Icon(if (fitMode) Icons.Default.Fullscreen else Icons.Default.FitScreen,
                            contentDescription = "Resize mode", tint = VipCyan)
                    }
                    IconButton(onClick = { showProStudio = true }) {
                        Icon(Icons.Default.ClosedCaption, contentDescription = "Subtitle studio", tint = VipCyan)
                    }
                    IconButton(onClick = { showProStudio = true }) {
                        Icon(Icons.Default.Speed, contentDescription = "Playback speed", tint = VipGold)
                    }
                    IconButton(onClick = { touchLocked = true; controlsVisible = false }) {
                        Icon(Icons.Default.Lock, contentDescription = "Lock touch controls", tint = VipGold)
                    }
                }
            }
            if (fitMode) {
                Text(appText("Fit mode selected"), color = VipCyan, fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(14.dp))
            }
        }

        if (showProStudio) {
            ModalBottomSheet(onDismissRequest = { showProStudio = false }, containerColor = VipBlack, contentColor = VipText) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(appText("SUBTITLE & PLAYBACK STUDIO"), color = VipGold, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                    Text(subtitleStatus, color = VipMuted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { subtitlePicker.launch(arrayOf("*/*")) }) { Text(appText("Load subtitle"), color = VipCyan) }
                        TextButton(onClick = {
                            subtitleEnabled = !subtitleEnabled
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitleEnabled).build()
                            subtitleStatus = if (subtitleEnabled) "Subtitles enabled" else "Subtitles hidden"
                        }) { Text(if (subtitleEnabled) "Hide subtitles" else "Show subtitles", color = VipGold) }
                    }
                    Text(appText("Subtitle size"), color = VipText, fontWeight = FontWeight.SemiBold)
                    Slider(value = subtitleSize, onValueChange = { subtitleSize = it }, valueRange = 0.035f..0.09f)
                    Text(appText("Subtitle position"), color = VipText, fontWeight = FontWeight.SemiBold)
                    Slider(value = subtitleBottomPadding, onValueChange = { subtitleBottomPadding = it }, valueRange = 0f..0.25f)
                    Text(appText("Subtitle color"), color = VipText, fontWeight = FontWeight.SemiBold)
                    val subtitleGold = VipGold
                    val subtitleCyan = VipCyan
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { subtitleColor = Color.White }) { Text(appText("White"), color = Color.White) }
                        TextButton(onClick = { subtitleColor = subtitleGold }) { Text(appText("Gold"), color = subtitleGold) }
                        TextButton(onClick = { subtitleColor = subtitleCyan }) { Text(appText("Cyan"), color = subtitleCyan) }
                    }
                    Text(appText("Available tracks"), color = VipText, fontWeight = FontWeight.SemiBold)
                    val availableGroups = remember(tracksVersion) { player.currentTracks.groups }
                    if (availableGroups.isEmpty()) {
                        Text(appText("Track information appears when playback is ready."), color = VipMuted, fontSize = 11.sp)
                    } else {
                        availableGroups.forEachIndexed { groupIndex, group ->
                            val typeLabel = when (group.type) {
                                C.TRACK_TYPE_AUDIO -> "Audio"
                                C.TRACK_TYPE_TEXT -> "Subtitle"
                                else -> "Other"
                            }
                            if (group.type == C.TRACK_TYPE_AUDIO || group.type == C.TRACK_TYPE_TEXT) {
                                Text(typeLabel + " tracks", color = VipMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    repeat(group.length) { trackIndex ->
                                        val format = group.getTrackFormat(trackIndex)
                                        val label = format.label ?: format.language ?: (typeLabel + " " + (trackIndex + 1))
                                        TextButton(onClick = {
                                            val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex))
                                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                                .setOverrideForType(override).build()
                                            if (group.type == C.TRACK_TYPE_TEXT) subtitleEnabled = true
                                        }) {
                                            Text(label.take(14), color = if (group.isTrackSelected(trackIndex)) VipGold else VipCyan, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(appText("Playback speed"), color = VipText, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                            TextButton(onClick = { playbackSpeed = speed; player.setPlaybackSpeed(speed) }) {
                                Text(speed.toString() + "x", color = if (playbackSpeed == speed) VipGold else VipMuted, fontSize = 10.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }

        if (touchLocked) {
            Box(
                Modifier.align(Alignment.Center).size(64.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { touchLocked = false; controlsVisible = true }) {
                    Icon(Icons.Default.LockOpen, contentDescription = "Unlock touch controls",
                        tint = VipGold, modifier = Modifier.size(30.dp))
                }
            }
            Text(appText("Touch locked • Tap the lock to unlock"), color = VipText, fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp))
        }
    }
}

private fun formatTime(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainder = seconds % 60L
    return if (hours > 0) String.format("%d:%02d:%02d", hours, minutes, remainder)
    else String.format("%02d:%02d", minutes, remainder)
}

private tailrec fun android.content.Context.findHostActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
