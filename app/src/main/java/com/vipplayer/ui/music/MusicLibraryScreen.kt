package com.vipplayer.ui.music

import com.vipplayer.ui.language.appText
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.components.VipGoldButton
import com.vipplayer.ui.music.AudioStudioScreen
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class AudioEntry(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long
) {
    val uri get() = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
}

private data class LyricLine(val timeMs: Long, val text: String)

@Composable
fun MusicLibraryScreen(initialSearchQuery: String = "") {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hostActivity = context as? android.app.Activity

    // Keep the audio workspace free of Android status/navigation overlays.
    DisposableEffect(hostActivity) {
        val window = hostActivity?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    var screenStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    var tracks by remember { mutableStateOf<List<AudioEntry>>(emptyList()) }
    var searchQuery by remember(initialSearchQuery) { mutableStateOf(initialSearchQuery) }
    var loading by remember { mutableStateOf(true) }
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    var selectedIndex by remember { mutableIntStateOf(-1) }
    var isPlaying by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatEnabled by remember { mutableStateOf(false) }
    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var lyricsMessage by remember { mutableStateOf("Load an .LRC lyrics file to view synchronized lyrics.") }
    var showLyrics by remember { mutableStateOf(false) }
    var showStudio by remember { mutableStateOf(false) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || hasAudioPermission(context)
        permissionMessage = if (hasPermission) null else "Audio access was not allowed. Tap Allow to try again."
    }

    val player = remember(context) { ExoPlayer.Builder(context).build() }
    val lyricsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Unable to read lyrics file")
            }.onSuccess { raw ->
                lyrics = parseLrc(raw)
                lyricsMessage = if (lyrics.isEmpty()) "No timestamped lyrics found in this file." else "Lyrics loaded • ${lyrics.size} lines"
                showLyrics = true
            }.onFailure {
                lyricsMessage = "Could not read this lyrics file."
            }
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            loading = true
            val scan = runCatching { withContext(Dispatchers.IO) { loadAudio(context) } }
            tracks = scan.getOrDefault(emptyList())
            permissionMessage = scan.exceptionOrNull()?.let { "Could not scan audio: ${it.javaClass.simpleName}" }
            loading = false
        } else loading = false
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                selectedIndex = player.currentMediaItemIndex
                duration = player.duration.coerceAtLeast(0L)
            }
            override fun onPlaybackStateChanged(state: Int) {
                duration = player.duration.coerceAtLeast(0L)
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Observe the host lifecycle so UI polling is suspended while the app is backgrounded.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> screenStarted = true
                Lifecycle.Event.ON_STOP -> screenStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(player, screenStarted) {
        while (screenStarted) {
            runCatching {
                position = player.currentPosition.coerceAtLeast(0L)
                duration = player.duration.coerceAtLeast(0L)
            }
            delay(400)
        }
    }

    val currentTrack = tracks.getOrNull(selectedIndex)
    val visibleTracks = remember(tracks, searchQuery) {
        tracks.mapIndexed { index, track -> index to track }.filter { (_, track) ->
            searchQuery.isBlank() || track.title.contains(searchQuery.trim(), true) ||
                track.artist.contains(searchQuery.trim(), true) ||
                track.album.contains(searchQuery.trim(), true)
        }
    }
    val activeLyric = lyrics.lastOrNull { it.timeMs <= position }?.text

    Column(Modifier.fillMaxSize().background(VipBlack)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(appText("VIP MUSIC STUDIO"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("Your music"), color = VipText, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text(if (hasPermission) "${tracks.size} tracks on this device" else "Local audio library", color = VipMuted, fontSize = 12.sp)
                }
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(VipSurfaceRaised), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Album, contentDescription = null, tint = VipCyan, modifier = Modifier.size(25.dp))
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(appText("Search title, artist or album"), color = VipMuted, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VipCyan) }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showLyrics && !showStudio, onClick = { showLyrics = false; showStudio = false }, label = { Text(appText("Library")) })
                FilterChip(selected = showLyrics, onClick = { showLyrics = true; showStudio = false }, label = { Text(appText("Lyrics")) })
                FilterChip(selected = showStudio, onClick = { showStudio = true }, label = { Text(appText("Studio")) })
            }
        }

        when {
            showStudio -> AudioStudioScreen(
                audioSessionId = player.audioSessionId,
                currentTrackUri = currentTrack?.uri,
                currentTitle = currentTrack?.title.orEmpty(),
                currentArtist = currentTrack?.artist.orEmpty(),
                onBack = { showStudio = false }
            )
            loading -> MusicMessage("Scanning audio files…", "Your music stays on this device.")
            !hasPermission -> {
                Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = VipGold, modifier = Modifier.size(42.dp))
                        Text(appText("Allow access to your music"), color = VipText, fontWeight = FontWeight.Bold)
                        Text(appText("Android will show its permission dialog. Your audio stays on this device."), color = VipMuted, fontSize = 12.sp)
                        permissionMessage?.let { Text(it, color = VipGold, fontSize = 12.sp) }
                        VipGoldButton(text = "Allow audio access") {
                            val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
                            audioPermissionLauncher.launch(permission)
                        }
                    }
                }
            }
            showLyrics -> {
                Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(appText("SYNCED LYRICS"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        androidx.compose.material3.TextButton(onClick = { lyricsPicker.launch(arrayOf("text/*", "application/octet-stream")) }) {
                            Text(appText("Load .LRC"), color = VipCyan)
                        }
                    }
                    Text(lyricsMessage, color = VipMuted, fontSize = 12.sp)
                    if (lyrics.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(appText("Lyrics will appear here when an LRC file is loaded."), color = VipMuted, fontSize = 13.sp)
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(13.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                            itemsIndexed(lyrics) { index, line ->
                                Text(
                                    line.text,
                                    color = if (line.text == activeLyric) VipGold else VipMuted,
                                    fontSize = if (line.text == activeLyric) 19.sp else 15.sp,
                                    fontWeight = if (line.text == activeLyric) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
            permissionMessage != null -> MusicMessage("Couldn't load audio", permissionMessage ?: "Try again.")
            tracks.isEmpty() -> MusicMessage("No music found", "Add audio files to your device and refresh the library.")
            visibleTracks.isEmpty() -> MusicMessage("No matches found", "Try another title, artist or album.")
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(visibleTracks, key = { _, item -> item.second.id }) { _, entry ->
                    val index = entry.first
                    val track = entry.second
                    AudioTrackRow(
                        track = track,
                        selected = selectedIndex == index,
                        playing = isPlaying && selectedIndex == index,
                        onClick = {
                            if (selectedIndex == index) {
                                if (player.isPlaying) player.pause() else player.play()
                            } else {
                                player.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) }, index, 0L)
                                player.prepare()
                                player.play()
                            }
                        },
                        onPlayNext = {
                            if (player.mediaItemCount == 0) {
                                player.setMediaItem(MediaItem.fromUri(track.uri))
                                player.prepare()
                                player.play()
                            } else {
                                val insertAt = (player.currentMediaItemIndex + 1).coerceIn(0, player.mediaItemCount)
                                player.addMediaItem(insertAt, MediaItem.fromUri(track.uri))
                            }
                        },
                        onShare = {
                            runCatching {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "audio/*"
                                    putExtra(Intent.EXTRA_STREAM, track.uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share audio"))
                            }.onFailure { permissionMessage = "Unable to share this audio file." }
                        },
                        onSwipeLeft = {
                            val next = (index + 1).coerceAtMost(tracks.lastIndex)
                            if (next != index) {
                                player.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) }, next, 0L)
                                player.prepare()
                                player.play()
                            }
                        },
                        onSwipeRight = {
                            val previous = (index - 1).coerceAtLeast(0)
                            if (previous != index) {
                                player.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) }, previous, 0L)
                                player.prepare()
                                player.play()
                            }
                        }
                    )
                }
            }
        }

        if (currentTrack != null && !showStudio) {
            MusicNowPlayingCard(
                title = currentTrack.title,
                artist = currentTrack.artist,
                isPlaying = isPlaying,
                position = position,
                duration = duration,
                shuffleEnabled = shuffleEnabled,
                repeatEnabled = repeatEnabled,
                activeLyric = activeLyric,
                onSeek = { player.seekTo(it) },
                onPlayPause = { if (player.isPlaying) player.pause() else player.play() },
                onPrevious = { if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else player.seekTo(0L) },
                onNext = { if (player.hasNextMediaItem()) player.seekToNextMediaItem() },
                onShuffle = {
                    shuffleEnabled = !shuffleEnabled
                    player.shuffleModeEnabled = shuffleEnabled
                },
                onRepeat = {
                    repeatEnabled = !repeatEnabled
                    player.repeatMode = if (repeatEnabled) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
                },
                onLyrics = { showLyrics = true }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AudioTrackRow(
    track: AudioEntry,
    selected: Boolean,
    playing: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onShare: () -> Unit,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
) {
    var horizontalDrag by remember { mutableStateOf(0f) }
    var showActions by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    GlassCard(
        Modifier.fillMaxWidth()
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragStart = { horizontalDrag = 0f },
                    onHorizontalDrag = { change, amount ->
                        horizontalDrag += amount
                        change.consume()
                    },
                    onDragEnd = {
                        when {
                            horizontalDrag < -65f -> onSwipeLeft()
                            horizontalDrag > 65f -> onSwipeRight()
                        }
                        horizontalDrag = 0f
                    },
                    onDragCancel = { horizontalDrag = 0f }
                )
            }
            .combinedClickable(onClick = { showActions = true }, onLongClick = { showActions = true })
    ) {
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(VipCyan.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.MusicNote, contentDescription = null, tint = if (selected) VipGold else VipCyan)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(track.title, color = if (selected) VipGold else VipText, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(track.artist + " • " + track.album, color = VipMuted, fontSize = 11.sp, maxLines = 1)
                }
                Text(formatAudioTime(track.durationMs), color = VipMuted, fontSize = 10.sp)
            }
            DropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                DropdownMenuItem(text = { Text(appText(if (playing) "Pause" else "Play now")) }, onClick = { showActions = false; onClick() })
                DropdownMenuItem(text = { Text(appText("Play next")) }, onClick = { showActions = false; onPlayNext() })
                DropdownMenuItem(text = { Text(appText("Share")) }, onClick = { showActions = false; onShare() })
                DropdownMenuItem(text = { Text(appText("Details")) }, onClick = { showActions = false; showDetails = true })
            }
        }
    }
    if (showDetails) {
        AlertDialog(
            onDismissRequest = { showDetails = false },
            title = { Text(track.title, color = VipText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(appText("Artist") + ": " + track.artist, color = VipMuted, fontSize = 12.sp)
                    Text(appText("Album") + ": " + track.album, color = VipMuted, fontSize = 12.sp)
                    Text(appText("Duration") + ": " + formatAudioTime(track.durationMs), color = VipMuted, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showDetails = false }) { Text(appText("Close")) } }
        )
    }
}

@Composable
private fun MusicNowPlayingCard(
    title: String,
    artist: String,
    isPlaying: Boolean,
    position: Long,
    duration: Long,
    shuffleEnabled: Boolean,
    repeatEnabled: Boolean,
    activeLyric: String?,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onLyrics: () -> Unit
) {
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("NOW PLAYING"), color = VipGold, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.6.sp)
                    Text(title, color = VipText, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(artist, color = VipMuted, fontSize = 11.sp, maxLines = 1)
                }
                IconButton(onClick = onLyrics) { Icon(Icons.Default.Lyrics, contentDescription = "Lyrics", tint = VipCyan) }
            }
            AudioVisualizer(isPlaying, Modifier.fillMaxWidth().height(34.dp))
            if (!activeLyric.isNullOrBlank()) {
                Text(activeLyric, color = VipCyan, fontSize = 11.sp, maxLines = 1)
            }
            Slider(
                value = if (duration > 0L) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..duration.coerceAtLeast(1L).toFloat()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatAudioTime(position), color = VipMuted, fontSize = 9.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onShuffle) { Icon(Icons.Default.Shuffle, contentDescription = "Shuffle", tint = if (shuffleEnabled) VipGold else VipMuted) }
                IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = VipText) }
                IconButton(onClick = onPlayPause, modifier = Modifier.size(44.dp).background(VipGold, CircleShape)) {
                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = if (isPlaying) "Pause" else "Play", tint = VipBlack)
                }
                IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = VipText) }
                IconButton(onClick = onRepeat) { Icon(Icons.Default.Repeat, contentDescription = "Repeat", tint = if (repeatEnabled) VipGold else VipMuted) }
                Spacer(Modifier.weight(1f))
                Text(formatAudioTime(duration), color = VipMuted, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun AudioVisualizer(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "audio-visualizer")
    val phases = (0 until 28).map { index ->
        val value by transition.animateFloat(
            initialValue = 0.18f,
            targetValue = 0.35f + ((index * 7) % 10) / 14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420 + (index % 5) * 110, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar-$index"
        )
        value
    }
    val goldBarColor = VipGold
    val cyanBarColor = VipCyan
    Canvas(modifier) {
        val gap = size.width * 0.012f
        val barWidth = (size.width - gap * (phases.size - 1)) / phases.size
        phases.forEachIndexed { index, phase ->
            val fraction = if (isPlaying) phase else 0.12f + (index % 3) * 0.025f
            val barHeight = size.height * fraction
            val x = index * (barWidth + gap)
            drawRoundRect(
                color = if (index % 3 == 0) goldBarColor else cyanBarColor,
                topLeft = androidx.compose.ui.geometry.Offset(x, (size.height - barHeight) / 2f),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
            )
        }
    }
}

@Composable
private fun MusicMessage(title: String, subtitle: String) {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = VipGold, modifier = Modifier.size(42.dp))
            Text(title, color = VipText, fontWeight = FontWeight.Bold)
            Text(subtitle, color = VipMuted, fontSize = 12.sp)
        }
    }
}

private fun hasAudioPermission(context: Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

private fun loadAudio(context: Context): List<AudioEntry> {
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.DURATION
    )
    val result = mutableListOf<AudioEntry>()
    context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        projection,
        MediaStore.Audio.Media.IS_MUSIC + " != 0",
        null,
        MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC"
    )?.use { cursor ->
        val id = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val title = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val album = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        val duration = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        while (cursor.moveToNext()) {
            result += AudioEntry(
                id = cursor.getLong(id),
                title = cursor.getString(title) ?: "Unknown title",
                artist = cursor.getString(artist)?.takeUnless { it == "<unknown>" } ?: "Unknown artist",
                album = cursor.getString(album)?.takeUnless { it == "<unknown>" } ?: "Unknown album",
                durationMs = cursor.getLong(duration)
            )
        }
    }
    return result
}

private fun parseLrc(raw: String): List<LyricLine> {
    val pattern = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?\\](.*)")
    return raw.lineSequence().flatMap { line ->
        pattern.findAll(line).mapNotNull { match ->
            val minutes = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val seconds = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
            val fraction = match.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            LyricLine((minutes * 60L + seconds) * 1000L + fraction, match.groupValues[4].trim())
        }
    }.filter { it.text.isNotBlank() }.sortedBy { it.timeMs }.toList()
}

private fun formatAudioTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return String.format("%d:%02d", total / 60L, total % 60L)
}
