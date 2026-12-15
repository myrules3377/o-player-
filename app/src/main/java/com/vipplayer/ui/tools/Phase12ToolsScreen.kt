package com.vipplayer.ui.tools

import com.vipplayer.ui.language.appText
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vipplayer.playback.AudioPlaybackService
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.vipplayer.ui.theme.*
import com.vipplayer.vip.Phase12Access
import com.vipplayer.vip.Phase13Access
import com.vipplayer.vip.VipPassState
import com.vipplayer.vip.VipPassStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.math.max

private data class P12Tool(val id: Int, val title: String, val description: String, val status: String)
private val p12Tools = listOf(
    P12Tool(10, "Ringtone cutter", "Trim a supported local audio track.", "WORKING"),
    P12Tool(11, "Voice changer", "Preview and export pitch/speed-adjusted audio.", "WORKING"),
    P12Tool(12, "Thumbnail grid", "Preview and save a 3 × 3 PNG contact sheet.", "WORKING"),
    P12Tool(13, "Media compressor", "Export a downscaled H.264/AAC video copy.", "WORKING"),
    P12Tool(14, "Own-media watermark crop", "Adjust frame edges on videos you own; no third-party watermark erasing.", "WORKING"),
    P12Tool(15, "Shake dialer shortcut", "While this screen is open, shake to open the dialer.", "WORKING • FOREGROUND"),
    P12Tool(16, "Slow / fast export", "Export video at half or double speed.", "WORKING"),
    P12Tool(17, "Screen-off audio", "Background playback with a media notification.", "WORKING"),
    P12Tool(18, "Gesture shortcuts", "Configure swipe controls and double-tap seeking.", "WORKING")
)

@Composable
fun Phase12ToolsScreen(vipPassState: VipPassState, onBack: () -> Unit, onOpenVipPass: () -> Unit, onRequestRewardUnlock: (Int) -> Unit = { onOpenVipPass() }) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var effectiveVipPassState by remember(vipPassState) { mutableStateOf(vipPassState) }
    LaunchedEffect(Unit) {
        runCatching { VipPassStore.ensureVoiceChangerTrial(context) }
        effectiveVipPassState = runCatching { VipPassStore.read(context) }.getOrDefault(effectiveVipPassState)
    }
    var selected by remember { mutableStateOf<P12Tool?>(null) }
    var showPhase13 by remember { mutableStateOf(false) }
    if (showPhase13) {
        Phase13ToolsScreen(
            vipPassState = effectiveVipPassState,
            onBack = { showPhase13 = false },
            onOpenVipPass = onOpenVipPass,
            onRequestRewardUnlock = onRequestRewardUnlock
        )
        return
    }
    var audioUri by remember { mutableStateOf<Uri?>(null) }
    var voiceUri by remember { mutableStateOf<Uri?>(null) }
    var voiceReady by remember { mutableStateOf(false) }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf("Select a tool to get started.") }
    var startSec by remember { mutableFloatStateOf(0f) }
    var endSec by remember { mutableFloatStateOf(15f) }
    var pitch by remember { mutableFloatStateOf(1f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var busy by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    val frames = remember { mutableStateListOf<Bitmap>() }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingVideoFile by remember { mutableStateOf<File?>(null) }
    var pendingVoiceFile by remember { mutableStateOf<File?>(null) }
    var audioDurationSec by remember { mutableFloatStateOf(15f) }
    var cropLeft by remember { mutableFloatStateOf(-0.88f) }
    var cropRight by remember { mutableFloatStateOf(0.88f) }
    var cropBottom by remember { mutableFloatStateOf(-0.88f) }
    var cropTop by remember { mutableFloatStateOf(0.88f) }

    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            audioUri = uri
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch {
                val duration = withContext(Dispatchers.IO) {
                    runCatching {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, uri)
                            (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 15_000L) / 1000f
                        } finally { retriever.release() }
                    }.getOrDefault(15f).coerceAtLeast(1f)
                }
                audioDurationSec = duration
                startSec = 0f
                endSec = minOf(15f, duration)
                message = "Audio selected • " + duration.toInt() + " sec."
            }
        }
    }
    val pickVoiceMedia = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            voiceUri = uri
            voiceReady = false
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
            message = "Media selected. Preview the audio, then tap Next to change its voice."
        }
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            videoUri = uri
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            frames.forEach { bitmap -> if (!bitmap.isRecycled) bitmap.recycle() }
            frames.clear()
            message = "Video source selected. Choose any video tool below."
        }
    }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mp4")) { target ->
        val source = pendingFile
        if (target != null && source != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(target)?.use { out ->
                            FileInputStream(source).use { input -> input.copyTo(out) }
                        } ?: error("Destination could not be opened.")
                    }
                }
                message = if (result.isSuccess) "Ringtone saved." else "Save failed: " + (result.exceptionOrNull()?.message ?: "unknown error")
                source.delete()
                pendingFile = null
            }
        } else {
            source?.delete()
            pendingFile = null
        }
    }

    val saveVoiceFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mp4")) { target ->
        val source = pendingVoiceFile
        if (target != null && source != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(target)?.use { out ->
                            FileInputStream(source).use { input -> input.copyTo(out) }
                        } ?: error("Destination could not be opened.")
                    }
                }
                message = if (result.isSuccess) "Voice-changed audio exported." else "Save failed: " + (result.exceptionOrNull()?.message ?: "unknown error")
                source.delete()
                pendingVoiceFile = null
            }
        } else {
            source?.delete()
            pendingVoiceFile = null
        }
    }

    val saveContactSheet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { target ->
        if (target != null) {
            val snapshot = frames.toList()
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val sheet = createContactSheet(snapshot)
                        try {
                            context.contentResolver.openOutputStream(target)?.use { output ->
                                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, output)) { "PNG encoding failed." }
                            } ?: error("Destination could not be opened.")
                        } finally {
                            sheet.recycle()
                        }
                    }
                }
                message = if (result.isSuccess) "Thumbnail contact sheet saved as PNG." else "PNG save failed: " + (result.exceptionOrNull()?.message ?: "unknown error")
            }
        }
    }

    val saveVideo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { target ->
        val source = pendingVideoFile
        if (target != null && source != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(target)?.use { out ->
                            FileInputStream(source).use { input -> input.copyTo(out) }
                        } ?: error("Destination could not be opened.")
                    }
                }
                message = if (result.isSuccess) "Video export saved." else "Save failed: " + (result.exceptionOrNull()?.message ?: "unknown error")
                source.delete()
                pendingVideoFile = null
            }
        } else {
            source?.delete()
            pendingVideoFile = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer?.stop() }
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
            frames.forEach { bitmap -> if (!bitmap.isRecycled) bitmap.recycle() }
            pendingFile?.delete()
            pendingVideoFile?.delete()
            pendingVoiceFile?.delete()
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(VipBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = VipText) }
                Column(Modifier.weight(1f)) {
                    Text(appText("PHASE 12 • CREATOR TOOLS"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Text(appText("Tools 10–18"), color = VipText, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(message, color = VipMuted, fontSize = 12.sp)
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VipSurfaceRaised), shape = RoundedCornerShape(15.dp)) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(appText("SHARED VIDEO SOURCE"), color = VipGold, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    Text(videoUri?.lastPathSegment ?: "Choose one video for compressor, crop, speed and thumbnail tools.", color = VipText, fontSize = 11.sp)
                    OutlinedButton(onClick = { pickVideo.launch(arrayOf("video/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(appText(if (videoUri == null) "Choose video" else "Change video"))
                    }
                }
            }
        }
        item {
            Card(
                Modifier.fillMaxWidth().clickable { showPhase13 = true },
                colors = CardDefaults.cardColors(containerColor = VipSurfaceRaised),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, VipCyan.copy(alpha = .45f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(appText("PHASE 13 • VIDEO EDITING STUDIO"), color = VipCyan, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Text(appText("Tools 19–30 • 12 editing operations"), color = VipText, fontWeight = FontWeight.Bold)
                    Text(appText("Rotate, crop, trim, merge, audio, filters, watermarks and export."), color = VipMuted, fontSize = 11.sp)
                    Text(appText("VIDEO STUDIO • FREE"), color = VipGold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        items(p12Tools.size) { index ->
            val tool = p12Tools[index]
            val unlocked = Phase12Access.isUnlocked(tool.id, effectiveVipPassState)
            Card(
                Modifier.fillMaxWidth().clickable {
                    if (unlocked) {
                        selected = tool
                        if (tool.id == 11) pickVoiceMedia.launch(arrayOf("audio/*", "video/*"))
                    } else onRequestRewardUnlock(tool.id)
                },
                colors = CardDefaults.cardColors(containerColor = VipSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (unlocked) VipGold.copy(alpha = .35f) else VipBorder)
            ) {
                Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(if (unlocked) Icons.Default.LockOpen else Icons.Default.Lock, null, tint = if (unlocked) VipCyan else VipMuted)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(tool.id.toString() + ". " + tool.title, color = VipText, fontWeight = FontWeight.SemiBold)
                        Text(tool.description, color = VipMuted, fontSize = 11.sp)
                        Text(tool.status, color = if (tool.status == "WORKING") VipCyan else VipGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        selected?.let { tool ->
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VipSurfaceRaised), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(appText("SELECTED TOOL • ") + tool.title, color = VipGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(tool.description, color = VipMuted, fontSize = 11.sp)
                        Text(tool.status, color = VipCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (Phase12Access.isUnlocked(10, effectiveVipPassState)) item {
            Text(appText("RINGTONE CUTTER"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Button(onClick = { pickAudio.launch(arrayOf("audio/*")) }) { Text(appText("Choose audio")) }
            if (audioUri != null) {
                Text(appText("Start: ") + startSec.toInt() + " sec", color = VipText)
                Slider(startSec, { startSec = it.coerceAtMost(endSec - 1f) }, valueRange = 0f..(audioDurationSec - 1f).coerceAtLeast(0f))
                Text(appText("End: ") + endSec.toInt() + " sec • total " + audioDurationSec.toInt() + " sec", color = VipText)
                Slider(endSec, { endSec = max(startSec + 1f, it) }, valueRange = (startSec + 1f).coerceAtMost(audioDurationSec)..audioDurationSec)
                Button(enabled = !busy, onClick = {
                    val source = audioUri ?: return@Button
                    busy = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                val output = File(context.cacheDir, "ringtone_" + SystemClock.elapsedRealtime() + ".m4a")
                                cutAudio(context, source, startSec.toLong(), endSec.toLong(), output)
                                output
                            }
                        }
                        busy = false
                        if (result.isSuccess) {
                            pendingFile = result.getOrNull()
                            saveFile.launch("OPlayer_Ringtone.m4a")
                        } else message = "Cut failed: " + (result.exceptionOrNull()?.message ?: "unsupported file")
                    }
                }) { Text(appText("Trim and save")) }
            }
        }
        if (Phase12Access.isUnlocked(11, effectiveVipPassState)) item {
            Text(appText("VOICE CHANGER • AUDIO + VIDEO"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Text(voiceUri?.lastPathSegment ?: "Choose an audio or video file from your device.", color = VipText, fontSize = 11.sp)
            if (!voiceReady) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickVoiceMedia.launch(arrayOf("audio/*", "video/*")) }, enabled = !busy) {
                        Text(appText(if (voiceUri == null) "Choose media" else "Change media"))
                    }
                    Button(onClick = {
                        val source = voiceUri ?: return@Button
                        runCatching { mediaPlayer?.release() }
                        mediaPlayer = null
                        runCatching {
                            MediaPlayer().also { nextPlayer ->
                                nextPlayer.setDataSource(context, source)
                                nextPlayer.setOnPreparedListener { mp ->
                                    runCatching { mp.start() }
                                        .onSuccess { message = "Original media audio preview playing." }
                                        .onFailure { message = "Playback could not start: " + (it.message ?: "media error") }
                                }
                                nextPlayer.setOnErrorListener { _, _, _ -> message = "Preview failed: this file may not contain a playable audio track."; true }
                                nextPlayer.prepareAsync()
                                mediaPlayer = nextPlayer
                            }
                        }.onFailure {
                            runCatching { mediaPlayer?.release() }
                            mediaPlayer = null
                            message = "Preview could not open this file: " + (it.message ?: "unsupported media")
                        }
                        if (mediaPlayer != null) message = "Preparing original audio preview…"
                    }, enabled = voiceUri != null && !busy) { Text(appText("Listen")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { runCatching { mediaPlayer?.pause() }; message = "Preview paused." }, enabled = mediaPlayer != null) { Text(appText("Pause")) }
                    Button(onClick = {
                        runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
                        mediaPlayer = null
                        voiceReady = true
                        message = "Next step: adjust pitch and speed, preview the result, then export."
                    }, enabled = voiceUri != null && !busy) { Text(appText("Next")) }
                }
            } else {
                Text(appText("Pitch ") + "%.2f".format(pitch) + "×", color = VipText)
                Slider(pitch, { pitch = it }, valueRange = .7f..1.5f)
                Text(appText("Speed ") + "%.2f".format(speed) + "×", color = VipText)
                Slider(speed, { speed = it }, valueRange = .7f..1.5f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val source = voiceUri ?: return@Button
                        runCatching { mediaPlayer?.release() }
                        mediaPlayer = null
                        runCatching {
                            MediaPlayer().also { nextPlayer ->
                                nextPlayer.setDataSource(context, source)
                                nextPlayer.setOnPreparedListener { mp ->
                                    if (android.os.Build.VERSION.SDK_INT >= 23) {
                                        runCatching { mp.playbackParams = mp.playbackParams.setPitch(pitch).setSpeed(speed) }
                                    }
                                    runCatching { mp.start() }
                                        .onSuccess { message = "Voice-changed preview playing." }
                                        .onFailure { message = "Playback could not start: " + (it.message ?: "media error") }
                                }
                                nextPlayer.setOnErrorListener { _, _, _ -> message = "Preview failed for this media format."; true }
                                nextPlayer.prepareAsync()
                                mediaPlayer = nextPlayer
                            }
                        }.onFailure {
                            runCatching { mediaPlayer?.release() }
                            mediaPlayer = null
                            message = "Preview could not open this file: " + (it.message ?: "unsupported media")
                        }
                        if (mediaPlayer != null) message = "Preparing voice-changed preview…"
                    }) { Text(appText("Preview changed")) }
                    OutlinedButton(onClick = { runCatching { mediaPlayer?.pause() }; message = "Preview paused." }) { Text(appText("Pause")) }
                }
                Button(enabled = voiceUri != null && !busy, onClick = {
                    val source = voiceUri ?: return@Button
                    busy = true
                    message = "Rendering voice-changed audio…"
                    startVoiceExport(context, source, pitch, speed,
                        onComplete = { file -> busy = false; pendingVoiceFile = file; saveVoiceFile.launch("OPlayer_Voice_Changed.m4a") },
                        onFailure = { error -> busy = false; message = "Voice export failed: " + error }
                    )
                }) { Text(appText("Export changed audio")) }
                OutlinedButton(onClick = {
                    runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
                    mediaPlayer = null
                    voiceReady = false
                    voiceUri = null
                    pickVoiceMedia.launch(arrayOf("audio/*", "video/*"))
                }, enabled = !busy) { Text(appText("Choose another file")) }
            }
            Text(appText("On-device processing • video input exports its audio track as AAC. Original media stays unchanged."), color = VipMuted, fontSize = 10.sp)
        }
        if (Phase12Access.isUnlocked(17, effectiveVipPassState)) item {
            Text(appText("SCREEN-OFF AUDIO"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Text(appText("Play the selected audio through Android's media playback foreground service."), color = VipMuted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val source = audioUri
                    if (source == null) pickAudio.launch(arrayOf("audio/*"))
                    else {
                        val serviceIntent = Intent(context, AudioPlaybackService::class.java)
                            .putExtra(AudioPlaybackService.EXTRA_MEDIA_URI, source.toString())
                        runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
                            .onSuccess { message = "Background audio playback started." }
                            .onFailure { message = "Could not start background playback: " + (it.message ?: "service error") }
                    }
                }) { Text(appText("Start background audio")) }
                OutlinedButton(onClick = {
                    context.stopService(Intent(context, AudioPlaybackService::class.java))
                    message = "Background audio stopped."
                }) { Text(appText("Stop")) }
            }
        }
        if (Phase12Access.isUnlocked(15, effectiveVipPassState)) item { ShakePanicPanel() }
        if (Phase12Access.isUnlocked(18, effectiveVipPassState)) item { GestureShortcutsPanel() }
        if (Phase12Access.isUnlocked(12, effectiveVipPassState)) item {
            Text(appText("VIDEO THUMBNAIL GRID"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Button(enabled = videoUri != null && !busy, onClick = {
                val source = videoUri ?: return@Button
                busy = true
                frames.forEach { bitmap -> if (!bitmap.isRecycled) bitmap.recycle() }
                frames.clear()
                scope.launch {
                    val result = withContext(Dispatchers.IO) { makeFrames(context, source) }
                    frames.addAll(result)
                    busy = false
                    message = "Thumbnail frames generated: " + result.size
                }
            }) { Text(appText("Generate thumbnail grid")) }
        }
        if (Phase12Access.isUnlocked(13, effectiveVipPassState)) item {
            Text(appText("VIDEO EXPORT STUDIO"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Text(appText("Choose a video above, then export a smaller, cropped, slower or faster copy."), color = VipMuted, fontSize = 11.sp)
            if (Phase12Access.isUnlocked(14, effectiveVipPassState)) {
                Text(appText("Crop your own video • Left ") + "%.2f".format(cropLeft) + " / Right " + "%.2f".format(cropRight), color = VipText, fontSize = 10.sp)
                Slider(cropLeft, { cropLeft = it }, valueRange = -1f..-0.05f)
                Slider(cropRight, { cropRight = it }, valueRange = 0.05f..1f)
                Text(appText("Bottom ") + "%.2f".format(cropBottom) + " / Top " + "%.2f".format(cropTop), color = VipText, fontSize = 10.sp)
                Slider(cropBottom, { cropBottom = it }, valueRange = -1f..-0.05f)
                Slider(cropTop, { cropTop = it }, valueRange = 0.05f..1f)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(enabled = videoUri != null && !busy, onClick = {
                    val source = videoUri ?: return@Button
                    busy = true
                    message = "Compressing video…"
                    startTransformerExport(context, source, "compress",
                        onComplete = { file -> busy = false; pendingVideoFile = file; saveVideo.launch("OPlayer_Compressed.mp4") },
                        onFailure = { error -> busy = false; message = "Export failed: " + error }
                    )
                }) { Text(appText("Compress")) }
                if (Phase12Access.isUnlocked(14, effectiveVipPassState)) Button(enabled = videoUri != null && !busy, onClick = {
                    val source = videoUri ?: return@Button
                    busy = true
                    message = "Cropping video…"
                    startTransformerExport(context, source, "crop", cropLeft = cropLeft, cropRight = cropRight, cropBottom = cropBottom, cropTop = cropTop,
                        onComplete = { file -> busy = false; pendingVideoFile = file; saveVideo.launch("OPlayer_Cropped.mp4") },
                        onFailure = { error -> busy = false; message = "Export failed: " + error }
                    )
                }) { Text(appText("Crop")) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (Phase12Access.isUnlocked(16, effectiveVipPassState)) Button(enabled = videoUri != null && !busy, onClick = {
                    val source = videoUri ?: return@Button
                    busy = true
                    message = "Creating slow-motion export…"
                    startTransformerExport(context, source, "slow",
                        onComplete = { file -> busy = false; pendingVideoFile = file; saveVideo.launch("OPlayer_Slow.mp4") },
                        onFailure = { error -> busy = false; message = "Export failed: " + error }
                    )
                }) { Text(appText("Slow export")) }
                if (Phase12Access.isUnlocked(16, effectiveVipPassState)) Button(enabled = videoUri != null && !busy, onClick = {
                    val source = videoUri ?: return@Button
                    busy = true
                    message = "Creating fast export…"
                    startTransformerExport(context, source, "fast",
                        onComplete = { file -> busy = false; pendingVideoFile = file; saveVideo.launch("OPlayer_Fast.mp4") },
                        onFailure = { error -> busy = false; message = "Export failed: " + error }
                    )
                }) { Text(appText("Fast export")) }
            }
        }
        if (busy) item { CircularProgressIndicator(color = VipCyan) }
        if (frames.isNotEmpty()) {
            item { Text(appText("3 × 3 CONTACT SHEET"), color = VipGold, fontWeight = FontWeight.Bold) }
            item {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    contentPadding = PaddingValues(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(frames) { bitmap ->
                        Image(bitmap.asImageBitmap(), contentDescription = "Video frame", modifier = Modifier.fillMaxWidth().height(82.dp))
                    }
                }
                Button(onClick = { saveContactSheet.launch("OPlayer_Thumbnail_Grid.png") }) { Text(appText("Save contact sheet PNG")) }
            }
        }
    }


}

private suspend fun makeFrames(context: Context, uri: Uri): List<Bitmap> = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: return@withContext emptyList()
        if (duration <= 0L) return@withContext emptyList()
        (0..8).mapNotNull { index ->
            val original = retriever.getFrameAtTime((duration * index / 8L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@mapNotNull null
            val scale = minOf(1f, 320f / original.width, 180f / original.height)
            if (scale >= 1f) original else {
                val scaled = Bitmap.createScaledBitmap(original, (original.width * scale).toInt().coerceAtLeast(1), (original.height * scale).toInt().coerceAtLeast(1), true)
                if (scaled !== original) original.recycle()
                scaled
            }
        }
    } catch (_: Exception) {
        emptyList()
    } finally {
        runCatching { retriever.release() }
    }
}

private fun cutAudio(context: Context, uri: Uri, startSec: Long, endSec: Long, output: File) {
    require(endSec > startSec) { "Invalid trim range." }
    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    var started = false
    var completed = false
    try {
        extractor.setDataSource(context, uri, null)
        val track = (0 until extractor.trackCount).firstOrNull { i ->
            extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: error("No audio track found.")
        val format = extractor.getTrackFormat(track)
        val mime = format.getString(MediaFormat.KEY_MIME)
        require(mime == "audio/mp4a-latm") { "This cutter currently supports AAC audio tracks only." }
        extractor.selectTrack(track)
        muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val outputTrack = muxer.addTrack(format)
        muxer.start()
        started = true
        val fromUs = startSec * 1_000_000L
        val toUs = endSec * 1_000_000L
        extractor.seekTo(fromUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val capacity = runCatching { format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }.getOrDefault(256 * 1024).coerceIn(16 * 1024, 4 * 1024 * 1024)
        val buffer = java.nio.ByteBuffer.allocate(capacity)
        val info = android.media.MediaCodec.BufferInfo()
        var samples = 0
        while (true) {
            buffer.clear()
            val pts = extractor.sampleTime
            if (pts < 0L || pts > toUs) break
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            if (pts >= fromUs) {
                info.offset = 0
                info.size = size
                info.presentationTimeUs = pts - fromUs
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(outputTrack, buffer, info)
                samples++
            }
            extractor.advance()
        }
        check(samples > 0) { "No samples found in this time range." }
        completed = true
    } finally {
        val muxerStopped = if (started) runCatching { muxer?.stop() }.isSuccess else false
        runCatching { muxer?.release() }
        runCatching { extractor.release() }
        if (!completed || !muxerStopped || !output.exists() || output.length() == 0L) output.delete()
    }
}


@OptIn(UnstableApi::class)
private fun startTransformerExport(
    context: Context,
    uri: Uri,
    mode: String,
    cropLeft: Float = -0.88f,
    cropRight: Float = 0.88f,
    cropBottom: Float = -0.88f,
    cropTop: Float = 0.88f,
    onComplete: (File) -> Unit,
    onFailure: (String) -> Unit
) {
    val output = File(context.cacheDir, "p12_" + SystemClock.elapsedRealtime() + ".mp4")
    val mediaItem = MediaItem.fromUri(uri)
    val editedBuilder = EditedMediaItem.Builder(mediaItem)
    when (mode) {
        "compress" -> editedBuilder.setEffects(Effects(emptyList(), listOf(Presentation.createForShortSide(720))))
        "crop" -> editedBuilder.setEffects(Effects(emptyList(), listOf(Crop(cropLeft, cropRight, cropBottom, cropTop))))
        "slow" -> editedBuilder.setSpeed(object : SpeedProvider {
            override fun getSpeed(presentationTimeUs: Long): Float = 0.5f
            override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
        })
        "fast" -> editedBuilder.setSpeed(object : SpeedProvider {
            override fun getSpeed(presentationTimeUs: Long): Float = 2f
            override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
        })
    }
    val edited = editedBuilder.build()
    val transformerBuilder = Transformer.Builder(context)
        .setVideoMimeType(MimeTypes.VIDEO_H264)
        .setAudioMimeType(MimeTypes.AUDIO_AAC)
    if (mode == "compress") {
        val compressionEncoder = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(1_500_000).build())
            .build()
        transformerBuilder.setEncoderFactory(compressionEncoder)
    }
    val transformer = try {
        transformerBuilder
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (output.exists() && output.length() > 0L) onComplete(output)
                    else onFailure("The encoder returned an empty output file.")
                }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    output.delete()
                    onFailure(exportException.message ?: "Media3 export error")
                }
            })
            .build()
    } catch (error: Exception) {
        output.delete()
        onFailure(error.message ?: "Could not initialize video encoder.")
        return
    }
    runCatching { transformer.start(edited, output.absolutePath) }
        .onFailure {
            output.delete()
            onFailure(it.message ?: "Could not start video export.")
        }
}


@Composable
private fun ShakePanicPanel() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(false) }
    var phoneNumber by remember { mutableStateOf("1122") }
    var sensorStatus by remember { mutableStateOf("Disabled") }

    DisposableEffect(enabled, phoneNumber) {
        if (!enabled) {
            sensorStatus = "Disabled"
            onDispose { }
        } else {
            val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (sensor == null) {
                sensorStatus = "Accelerometer unavailable on this device."
                onDispose { }
            } else {
                var lastTrigger = 0L
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]
                        val magnitude = kotlin.math.sqrt(x * x + y * y + z * z)
                        val now = SystemClock.elapsedRealtime()
                        if (magnitude > 23f && now - lastTrigger > 3000L) {
                            val number = phoneNumber.filter { it.isDigit() || it == '+' }
                            if (number.isNotBlank()) {
                                lastTrigger = now
                                runCatching {
                                    val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number))
                                    dial.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(dial)
                                }
                            }
                        }
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                val registered = manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                sensorStatus = if (registered) "Armed • shake opens the dialer; no call is placed." else "Sensor could not be started."
                onDispose { manager.unregisterListener(listener) }
            }
        }
    }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VipSurface), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(appText("SHAKE PANIC SHORTCUT"), color = VipGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(18) },
                label = { Text(appText("Emergency number")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(appText("Enable shake shortcut"), color = VipText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            Text(sensorStatus, color = VipMuted, fontSize = 10.sp)
            Text(appText("A shake only opens the phone dialer. You must review and confirm any call yourself."), color = VipMuted, fontSize = 10.sp)
        }
    }
}


@OptIn(UnstableApi::class)
private fun startVoiceExport(
    context: Context,
    uri: Uri,
    pitch: Float,
    speed: Float,
    onComplete: (File) -> Unit,
    onFailure: (String) -> Unit
) {
    val output = File(context.cacheDir, "p12_voice_" + SystemClock.elapsedRealtime() + ".m4a")
    val processor = SonicAudioProcessor().apply {
        setPitch(pitch.coerceIn(0.7f, 1.5f))
        setSpeed(speed.coerceIn(0.7f, 1.5f))
    }
    val edited = EditedMediaItem.Builder(MediaItem.fromUri(uri))
        .setRemoveVideo(true)
        .setEffects(Effects(listOf(processor), emptyList()))
        .build()
    val transformer = try {
        Transformer.Builder(context)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (output.exists() && output.length() > 0L) onComplete(output)
                    else onFailure("The encoder returned an empty audio file.")
                }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    output.delete()
                    onFailure(exportException.message ?: "Media3 audio export error")
                }
            })
            .build()
    } catch (error: Exception) {
        output.delete()
        onFailure(error.message ?: "Could not initialize audio encoder.")
        return
    }
    runCatching { transformer.start(edited, output.absolutePath) }
        .onFailure {
            output.delete()
            onFailure(it.message ?: "Could not start audio export.")
        }
}

private fun createContactSheet(frames: List<Bitmap>): Bitmap {
    require(frames.isNotEmpty()) { "No video frames are available." }
    val cellWidth = 320
    val cellHeight = 180
    val sheet = Bitmap.createBitmap(cellWidth * 3, cellHeight * 3, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(sheet)
    canvas.drawColor(android.graphics.Color.BLACK)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    frames.take(9).forEachIndexed { index, bitmap ->
        val row = index / 3
        val col = index % 3
        val scale = minOf(cellWidth.toFloat() / bitmap.width, cellHeight.toFloat() / bitmap.height)
        val width = (bitmap.width * scale).toInt()
        val height = (bitmap.height * scale).toInt()
        val left = col * cellWidth + (cellWidth - width) / 2
        val top = row * cellHeight + (cellHeight - height) / 2
        canvas.drawBitmap(bitmap, null, android.graphics.Rect(left, top, left + width, top + height), paint)
    }
    return sheet
}

@Composable
private fun GestureShortcutsPanel() {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("phase12_gesture_preferences", Context.MODE_PRIVATE) }
    var vertical by remember { mutableStateOf(prefs.getBoolean("vertical_controls", true)) }
    var horizontal by remember { mutableStateOf(prefs.getBoolean("horizontal_navigation", true)) }
    var doubleTap by remember { mutableStateOf(prefs.getBoolean("double_tap_seek", true)) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VipSurface), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(appText("GESTURE SHORTCUT SETTINGS"), color = VipGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("Vertical swipe"), color = VipText, fontSize = 12.sp)
                    Text(appText("Left: brightness • Right: volume"), color = VipMuted, fontSize = 10.sp)
                }
                Switch(vertical, { vertical = it; prefs.edit().putBoolean("vertical_controls", it).apply() })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("Horizontal swipe"), color = VipText, fontSize = 12.sp)
                    Text(appText("Next / previous video"), color = VipMuted, fontSize = 10.sp)
                }
                Switch(horizontal, { horizontal = it; prefs.edit().putBoolean("horizontal_navigation", it).apply() })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(appText("Double-tap seek"), color = VipText, fontSize = 12.sp)
                    Text(appText("Skip backward / forward 10 seconds"), color = VipMuted, fontSize = 10.sp)
                }
                Switch(doubleTap, { doubleTap = it; prefs.edit().putBoolean("double_tap_seek", it).apply() })
            }
            Text(appText("Settings apply to the video player immediately."), color = VipMuted, fontSize = 10.sp)
        }
    }
}
