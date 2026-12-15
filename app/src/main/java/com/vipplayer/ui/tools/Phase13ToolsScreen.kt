package com.vipplayer.ui.tools

import com.vipplayer.ui.language.appText
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.*
import androidx.media3.transformer.Composition
import androidx.media3.transformer.*
import com.vipplayer.ui.theme.*
import com.vipplayer.vip.Phase13Access
import com.vipplayer.vip.Phase15Access
import com.vipplayer.vip.VipPassState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale
import kotlin.math.min

private data class P13Tool(val id: Int, val title: String, val detail: String)
private val p13Tools = listOf(
    P13Tool(19, "Rotate video", "Rotate the video in 90° steps."),
    P13Tool(20, "Mirror / flip", "Flip horizontally or vertically."),
    P13Tool(21, "Social media crop", "Crop to square, portrait, story or landscape."),
    P13Tool(22, "Precision trim / cut", "Set exact start and end points."),
    P13Tool(23, "Merge clips", "Join two to five clips in picker order."),
    P13Tool(24, "Mute original audio", "Remove the source video's audio track."),
    P13Tool(25, "Add / replace music", "Add a soundtrack or replace source audio."),
    P13Tool(26, "Color presets", "Warm, cool, vivid and monochrome looks."),
    P13Tool(27, "Color adjustments", "Brightness, contrast and saturation."),
    P13Tool(28, "Text watermark", "Burn text into the exported video."),
    P13Tool(29, "Image / logo watermark", "Overlay a selected image or logo."),
    P13Tool(30, "Resolution downscaler", "Export at 1080p, 720p or 480p.")
)

@Composable
fun Phase13ToolsScreen(vipPassState: VipPassState, onBack: () -> Unit, onOpenVipPass: () -> Unit, initialVideoUri: String? = null, onRequestRewardUnlock: (Int) -> Unit = { onOpenVipPass() }) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPhase15 by remember { mutableStateOf(false) }
    if (showPhase15) {
        Phase15ToolsScreen(vipPassState = vipPassState, onBack = { showPhase15 = false }, onOpenVipPass = onOpenVipPass, onRequestRewardUnlock = onRequestRewardUnlock)
        return
    }
    var selected by remember { mutableStateOf(p13Tools.first()) }
    var video by remember { mutableStateOf(initialVideoUri?.let { Uri.parse(it) }) }
    var music by remember { mutableStateOf<Uri?>(null) }
    var logo by remember { mutableStateOf<Uri?>(null) }
    var clips by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var duration by remember { mutableLongStateOf(60_000L) }
    var aspect by remember { mutableFloatStateOf(16f / 9f) }
    var startMs by remember { mutableFloatStateOf(0f) }
    var endMs by remember { mutableFloatStateOf(60_000f) }
    var rotation by remember { mutableIntStateOf(90) }
    var mirrorX by remember { mutableStateOf(true) }
    var mirrorY by remember { mutableStateOf(false) }
    var ratio by remember { mutableStateOf("9:16") }
    var replaceMusic by remember { mutableStateOf(true) }
    var preset by remember { mutableStateOf("Original") }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(0f) }
    var saturation by remember { mutableFloatStateOf(0f) }
    var resolution by remember { mutableIntStateOf(1080) }
    var watermark by remember { mutableStateOf("© O Player") }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Select a tool and choose a source video.") }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var transformer by remember { mutableStateOf<Transformer?>(null) }

    LaunchedEffect(initialVideoUri) {
        val initial = initialVideoUri?.let { Uri.parse(it) } ?: return@LaunchedEffect
        val result = withContext(Dispatchers.IO) { runCatching { p13Metadata(context, initial) } }
        result.onSuccess { meta ->
            duration = meta.first.coerceAtLeast(1_000L)
            aspect = meta.second
            startMs = 0f
            endMs = duration.toFloat()
            status = "Source ready • " + (duration / 1000L) + "s"
        }.onFailure { error ->
            status = "Video selected, but its metadata could not be read: " + (error.message ?: "unsupported source")
        }
    }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            video = uri
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { p13Metadata(context, uri) } }
                result.onSuccess { meta ->
                    duration = meta.first.coerceAtLeast(1_000L)
                    aspect = meta.second
                    startMs = 0f
                    endMs = duration.toFloat()
                    status = "Source ready • " + (duration / 1000L) + "s"
                }.onFailure { error ->
                    status = "Video selected, but its metadata could not be read: " + (error.message ?: "unsupported source")
                }
            }
        }
    }
    val pickClips = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { selectedUris ->
        clips = selectedUris.take(5)
        clips.forEach { runCatching { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        status = if (clips.size in 2..5) clips.size.toString() + " clips selected." else "Select 2–5 clips."
    }
    val pickMusic = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            music = uri
            status = "Music selected."
        }
    }
    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            logo = uri
            status = "Watermark image selected."
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { target ->
        val source = outputFile
        if (target != null && source != null) {
            outputFile = null
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(target)?.use { out ->
                            FileInputStream(source).use { input -> input.copyTo(out) }
                        } ?: error("Destination could not be opened.")
                    }
                }
                status = if (result.isSuccess) "MP4 saved successfully." else "Save failed: " + (result.exceptionOrNull()?.message ?: "unknown error")
                source.delete()
                outputFile = null
            }
        } else {
            source?.delete()
            outputFile = null
            status = "Save cancelled; temporary export removed."
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { transformer?.cancel() }
            outputFile?.delete()
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(VipBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = VipText) }
                Column(Modifier.weight(1f)) {
                    Text(appText("PHASE 13 • VIDEO STUDIO"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Text(appText("Tools 19–30 • 12 operations"), color = VipText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(appText("Media3 Transformer • local processing • no FFmpeg"), color = VipCyan, fontSize = 10.sp)
        }
        item {
            Text(appText("SOURCE VIDEO"), color = VipGold, fontWeight = FontWeight.Black, fontSize = 10.sp)
            OutlinedButton(onClick = { pickVideo.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (video == null) "Choose source video" else "Change source video")
            }
            Text(video?.lastPathSegment ?: "No video selected", color = VipMuted, fontSize = 10.sp)
        }
        item { Text(appText("SELECT TOOL"), color = VipGold, fontWeight = FontWeight.Black, fontSize = 10.sp) }
        items(p13Tools) { tool ->
            val unlocked = Phase13Access.isUnlocked(tool.id, vipPassState)
            Card(
                Modifier.fillMaxWidth().clickable(enabled = !busy) { if (unlocked) selected = tool else onRequestRewardUnlock(tool.id) },
                colors = CardDefaults.cardColors(containerColor = if (selected.id == tool.id) VipSurfaceRaised else VipSurface),
                border = BorderStroke(1.dp, if (selected.id == tool.id) VipCyan else VipBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(appText("%02d").format(tool.id), color = VipGold, fontWeight = FontWeight.Black, modifier = Modifier.padding(end = 12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tool.title, color = VipText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(tool.detail, color = VipMuted, fontSize = 10.sp)
                    }
                    Text(if (unlocked) "READY" else "LOCKED", color = if (unlocked) VipCyan else VipGold, fontSize = 8.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        item {
            Card(
                Modifier.fillMaxWidth().clickable {
                    if (Phase15Access.isUnlocked(41, vipPassState)) showPhase15 = true else onRequestRewardUnlock(41)
                },
                colors = CardDefaults.cardColors(containerColor = VipSurfaceRaised),
                border = BorderStroke(1.dp, VipCyan.copy(alpha = .45f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(appText("PHASE 15 • CREATOR LAB"), color = VipCyan, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    Text(appText("Tools 41–48 • 8 creator utilities"), color = VipText, fontWeight = FontWeight.Bold)
                    Text(appText("Media inspector, boomerang, 30s split, spectrum video, posters, frame extraction, metadata cleaning and batch rename."), color = VipMuted, fontSize = 11.sp)
                    Text(appText("ALL TOOLS AVAILABLE • OFFLINE"), color = VipGold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        item {
            Text(appText("EDIT SETTINGS"), color = VipGold, fontWeight = FontWeight.Black, fontSize = 10.sp)
            when (selected.id) {
                19 -> {
                    Text(appText("Rotation: ") + rotation + "° counter-clockwise", color = VipText, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(90, 180, 270).forEach { angle -> FilterChip(rotation == angle, { rotation = angle }, label = { Text(angle.toString() + "°") }) }
                    }
                }
                20 -> {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text(appText("Horizontal flip"), Modifier.weight(1f), color = VipText); Switch(mirrorX, { mirrorX = it }) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Text(appText("Vertical flip"), Modifier.weight(1f), color = VipText); Switch(mirrorY, { mirrorY = it }) }
                }
                21 -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1:1", "4:5", "9:16", "16:9").forEach { r -> FilterChip(ratio == r, { ratio = r }, label = { Text(r) }) }
                }
                22 -> {
                    Text(appText("Start: ") + (startMs / 1000f).toInt() + " sec", color = VipText, fontSize = 11.sp)
                    Slider(startMs, { startMs = it.coerceAtMost(endMs - 500f) }, valueRange = 0f..(duration - 500L).coerceAtLeast(0L).toFloat())
                    Text(appText("End: ") + (endMs / 1000f).toInt() + " sec", color = VipText, fontSize = 11.sp)
                    Slider(endMs, { endMs = it.coerceAtLeast(startMs + 500f) }, valueRange = 500f..duration.toFloat())
                }
                23 -> {
                    OutlinedButton(onClick = { pickClips.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth()) { Text(appText("Choose 2–5 clips")) }
                    Text(clips.size.toString() + " clips selected • picker order", color = VipCyan, fontSize = 11.sp)
                }
                24 -> Text(appText("The exported video will have its original audio track removed."), color = VipMuted, fontSize = 11.sp)
                25 -> {
                    OutlinedButton(onClick = { pickMusic.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) { Text(if (music == null) "Choose music" else "Change music") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(appText("Replace original audio"), Modifier.weight(1f), color = VipText, fontSize = 12.sp)
                        Switch(replaceMusic, { replaceMusic = it })
                    }
                    Text(appText("Off attempts to mix music with source audio; unsupported combinations return an export error."), color = VipMuted, fontSize = 10.sp)
                }
                26 -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Original", "Warm", "Cool", "Vivid", "Mono").forEach { f -> FilterChip(preset == f, { preset = f }, label = { Text(f) }) }
                }
                27 -> {
                    Text(appText("Brightness ") + "%.2f".format(Locale.US, brightness), color = VipText, fontSize = 11.sp)
                    Slider(brightness, { brightness = it }, valueRange = -1f..1f)
                    Text(appText("Contrast ") + "%.2f".format(Locale.US, contrast), color = VipText, fontSize = 11.sp)
                    Slider(contrast, { contrast = it }, valueRange = -1f..1f)
                    Text(appText("Saturation ") + "%.0f".format(Locale.US, saturation), color = VipText, fontSize = 11.sp)
                    Slider(saturation, { saturation = it }, valueRange = -100f..100f)
                }
                28 -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(watermark, { watermark = it.take(48) }, label = { Text(appText("Watermark text")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(appText("Applies across the full selected video. No fixed five-minute cutoff; export time depends on device and source resolution."), color = VipMuted, fontSize = 10.sp)
                }
                29 -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { pickLogo.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) { Text(if (logo == null) "Choose logo / image" else "Change watermark image") }
                    Text(appText("Applies your selected logo across the full video. Use logos and media you own or have permission to edit."), color = VipMuted, fontSize = 10.sp)
                }
                30 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1080, 720, 480).forEach { s -> FilterChip(resolution == s, { resolution = s }, label = { Text(s.toString() + "p") }) }
                    }
                    Text(appText("Aspect ratio is preserved; smaller sources are not upscaled."), color = VipMuted, fontSize = 10.sp)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VipSurfaceRaised), border = BorderStroke(1.dp, VipBorder)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(status, color = VipText, fontSize = 11.sp)
                    if (busy) {
                        LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth(), color = VipCyan)
                        Text(if (progress > 0) "Exporting • " + progress + "%" else "Preparing export…", color = VipCyan, fontSize = 10.sp)
                        OutlinedButton(onClick = {
                            runCatching { transformer?.cancel() }
                            transformer = null
                            busy = false
                            outputFile?.delete()
                            outputFile = null
                            status = "Export cancelled; temporary file removed."
                        }) { Text(appText("Cancel export")) }
                    } else {
                        Button(
                            enabled = Phase13Access.isUnlocked(selected.id, vipPassState) && (if (selected.id == 23) clips.size in 2..5 else video != null) && canP13Export(selected.id, music, logo, clips, startMs, endMs, watermark),
                            onClick = {
                                val source = video ?: clips.firstOrNull() ?: return@Button
                                busy = true
                                progress = 0
                                status = "Starting Media3 export…"
                                val output = File(context.cacheDir, "p13_" + selected.id + "_" + SystemClock.elapsedRealtime() + ".mp4")
                                outputFile = output
                                startP13Export(
                                    context, selected.id, source, clips, music, logo,
                                    startMs.toLong(), endMs.toLong(), rotation.toFloat(), mirrorX, mirrorY,
                                    ratio, aspect, replaceMusic, preset, brightness, contrast, saturation,
                                    watermark, resolution, output,
                                    { transformer = it },
                                    { progress = it },
                                    {
                                        transformer = null
                                        busy = false
                                        progress = 100
                                        status = "Export complete • " + (it.length() / 1024L) + " KB. Choose a save location."
                                        outputFile = it
                                        save.launch("OPlayer_Phase13_" + selected.id + ".mp4")
                                    },
                                    { error ->
                                        transformer = null
                                        busy = false
                                        output.delete()
                                        outputFile = null
                                        status = "Export failed: " + error
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(appText("Export MP4")) }
                    }
                }
            }
        }
        item { Text(appText("Local processing only. Original media remains unchanged; each export is a new MP4. Watermark tools add your own text/logo and do not remove other creators’ marks. Use media you own or are licensed to edit."), color = VipMuted, fontSize = 10.sp) }
    }
}

private fun canP13Export(id: Int, music: Uri?, logo: Uri?, clips: List<Uri>, start: Float, end: Float, text: String): Boolean = when (id) {
    22 -> end - start >= 500f
    23 -> clips.size in 2..5
    25 -> music != null
    28 -> text.isNotBlank()
    29 -> logo != null
    else -> true
}

private fun p13Metadata(context: Context, uri: Uri): Pair<Long, Float> {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val d = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 60_000L
        val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toFloatOrNull() ?: 16f
        val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toFloatOrNull() ?: 9f
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        d to if (rotation % 180 == 0) w / h.coerceAtLeast(1f) else h / w.coerceAtLeast(1f)
    } finally { retriever.release() }
}

@OptIn(UnstableApi::class)
private fun startP13Export(
    context: Context, id: Int, source: Uri, clips: List<Uri>, music: Uri?, logo: Uri?,
    startMs: Long, endMs: Long, rotation: Float, mirrorX: Boolean, mirrorY: Boolean,
    ratio: String, aspect: Float, replaceMusic: Boolean, preset: String,
    brightness: Float, contrast: Float, saturation: Float, watermark: String,
    resolution: Int, output: File, onTransformer: (Transformer) -> Unit,
    onProgress: (Int) -> Unit, onComplete: (File) -> Unit, onFailure: (String) -> Unit
) {
    runCatching {
        val effects = mutableListOf<androidx.media3.common.Effect>()
        when (id) {
            19, 20 -> effects += ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(if (id == 19) rotation else 0f)
                .setScale(if (id == 20 && mirrorX) -1f else 1f, if (id == 20 && mirrorY) -1f else 1f)
                .build()
            21 -> {
                val target = when (ratio) { "1:1" -> 1f; "4:5" -> .8f; "16:9" -> 16f / 9f; else -> 9f / 16f }
                val halfW = if (aspect > target) (target / aspect).coerceIn(.05f, 1f) else 1f
                val halfH = if (aspect > target) 1f else (aspect / target).coerceIn(.05f, 1f)
                effects += Crop(-halfW, halfW, -halfH, halfH)
            }
            26 -> when (preset) {
                "Warm" -> effects += HslAdjustment.Builder().adjustHue(12f).adjustSaturation(10f).adjustLightness(2f).build()
                "Cool" -> effects += HslAdjustment.Builder().adjustHue(-12f).adjustSaturation(5f).build()
                "Vivid" -> effects += HslAdjustment.Builder().adjustSaturation(28f).adjustLightness(2f).build()
                "Mono" -> effects += HslAdjustment.Builder().adjustSaturation(-100f).build()
            }
            27 -> {
                if (brightness != 0f) effects += Brightness(brightness.coerceIn(-1f, 1f))
                if (contrast != 0f) effects += Contrast(contrast.coerceIn(-1f, 1f))
                if (saturation != 0f) effects += HslAdjustment.Builder().adjustSaturation(saturation.coerceIn(-100f, 100f)).build()
            }
            28, 29 -> {
                val settings = StaticOverlaySettings.Builder().setBackgroundFrameAnchor(.88f, -.88f)
                    .setOverlayFrameAnchor(1f, -1f).setAlphaScale(.88f).build()
                val overlay: TextureOverlay = if (id == 28) {
                    val text = SpannableString(watermark).apply {
                        setSpan(ForegroundColorSpan(android.graphics.Color.WHITE), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    TextOverlay.createStaticTextOverlay(text, settings)
                } else BitmapOverlay.createStaticBitmapOverlay(context, logo ?: error("Choose a logo image."), settings)
                effects += OverlayEffect(listOf(overlay))
            }
            30 -> {
                val retriever = MediaMetadataRetriever()
                val shortSide = try {
                    retriever.setDataSource(context, source)
                    val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: resolution
                    val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: resolution
                    min(w, h)
                } finally { retriever.release() }
                effects += Presentation.createForShortSide(min(resolution, shortSide).coerceAtLeast(240))
            }
        }
        val edited = if (id == 23) null else {
            val item = if (id == 22) {
                require(endMs > startMs) { "End point must be after start point." }
                MediaItem.Builder().setUri(source).setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(endMs).build()
                ).build()
            } else MediaItem.fromUri(source)
            EditedMediaItem.Builder(item).setRemoveAudio(id == 24 || (id == 25 && replaceMusic))
                .setEffects(Effects(if (id == 25 && !replaceMusic) listOf(ToInt16PcmAudioProcessor()) else emptyList(), effects)).build()
        }
        val composition = when (id) {
            23 -> {
                require(clips.size in 2..5) { "Choose between two and five clips." }
                val items = clips.map { uri -> EditedMediaItem.Builder(MediaItem.fromUri(uri)).setEffects(Effects(listOf(ToInt16PcmAudioProcessor()), emptyList())).build() }
                Composition.Builder(listOf(EditedMediaItemSequence.withAudioAndVideoFrom(items))).build()
            }
            25 -> {
                val videoItem = edited ?: error("Video source unavailable.")
                val videoSequence = if (replaceMusic) EditedMediaItemSequence.withVideoFrom(listOf(videoItem))
                    else EditedMediaItemSequence.withAudioAndVideoFrom(listOf(videoItem))
                val musicItem = EditedMediaItem.Builder(MediaItem.fromUri(music ?: error("Choose a music track."))).setEffects(Effects(listOf(ToInt16PcmAudioProcessor()), emptyList())).build()
                val musicSequence = EditedMediaItemSequence.withAudioFrom(listOf(musicItem)).buildUpon().setIsLooping(true).build()
                Composition.Builder(listOf(videoSequence, musicSequence)).build()
            }
            else -> {
                val item = edited ?: error("Video unavailable.")
                val sequence = if (id == 24) EditedMediaItemSequence.withVideoFrom(listOf(item))
                    else EditedMediaItemSequence.withAudioAndVideoFrom(listOf(item))
                Composition.Builder(listOf(sequence)).build()
            }
        }
        val built = Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (output.exists() && output.length() > 0L) onComplete(output)
                    else onFailure("Media3 completed without a valid output file.")
                }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    output.delete()
                    onFailure(exportException.message ?: "Media3 export failed for this source.")
                }
            }).build()
        onTransformer(built)
        built.start(composition, output.absolutePath)
        val handler = Handler(Looper.getMainLooper())
        val holder = ProgressHolder()
        val poller = object : Runnable {
            override fun run() {
                val state = runCatching { built.getProgress(holder) }.getOrDefault(Transformer.PROGRESS_STATE_UNAVAILABLE)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress.coerceIn(0, 100))
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) handler.postDelayed(this, 400L)
            }
        }
        handler.post(poller)
    }.onFailure {
        output.delete()
        onFailure(it.message ?: "Unable to prepare Media3 export.")
    }
}
