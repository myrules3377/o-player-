package com.vipplayer.ui.tools

import com.vipplayer.ui.player.VideoPlayerScreen

import com.vipplayer.ui.language.appText
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText
import com.vipplayer.vip.Phase15Access
import com.vipplayer.vip.VipPassState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

private data class CreatorTool(val id: Int, val title: String, val detail: String)
private val creatorTools = listOf(
    CreatorTool(41, "Media quality inspector", "Inspect duration, resolution, frame rate, bitrate and media codecs."),
    CreatorTool(42, "Boomerang loop maker", "Create a short forward-and-reverse video loop."),
    CreatorTool(43, "30-second video splitter", "Split a long video into WhatsApp-ready parts."),
    CreatorTool(44, "Music spectrum status video", "Render an audio-reactive spectrum video from an MP3."),
    CreatorTool(45, "HD thumbnail / poster maker", "Capture a video frame and add a clean title overlay."),
    CreatorTool(46, "Video-to-photo burst", "Save one frame per second into your Gallery."),
    CreatorTool(47, "Privacy metadata cleaner", "Export a clean video copy without location/device metadata tracks."),
    CreatorTool(48, "Batch smart renamer", "Rename selected MediaStore files with date and quality labels."),
    CreatorTool(49, "Audio-to-video converter", "Combine one audio file with 1–50 photos into an offline MP4."),
    CreatorTool(50, "Video-to-audio converter", "Extract and convert a video's audio track to an AAC M4A file.")
)

/**
 * Phase 15 Creator Lab. Local-only processing; selected files remain on device.
 * Rendering uses Media3 Transformer with bounded frame generation and local MediaStore output.
 * Source files are staged only in app cache and are never overwritten.
 */
@Composable
fun Phase15ToolsScreen(
    vipPassState: VipPassState,
    onBack: () -> Unit,
    onOpenVipPass: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(creatorTools.first()) }
    var video by remember { mutableStateOf<Uri?>(null) }
    var photos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var soundtrack by remember { mutableStateOf<Uri?>(null) }
    var batch by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Creator Lab • Select a tool to begin.") }
    var generatedVideo by remember { mutableStateOf<Uri?>(null) }
    var mediaReport by remember { mutableStateOf<String?>(null) }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            video = uri
            mediaReport = null
            status = "Video selected: ${uri.lastPathSegment ?: "source"}"
        }
    }
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.size > 50) {
            photos = uris.take(50)
            status = "Only the first 50 selected photos were kept. Choose between 1 and 50 photos."
        } else {
            photos = uris
            status = if (uris.isEmpty()) "No photos selected." else "${uris.size} photos selected."
        }
        photos.forEach { uri -> runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
    }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            soundtrack = uri
            status = "Soundtrack selected."
        }
    }
    val pickBatch = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        batch = uris
        uris.forEach { uri -> runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        status = if (uris.isEmpty()) "No files selected." else "${uris.size} files selected."
    }

    generatedVideo?.let { output ->
        VideoPlayerScreen(
            videoUri = output.toString(),
            title = "Created video",
            onBack = { generatedVideo = null; status = "Created video is saved in Movies/O Player." }
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(VipBlack),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = VipText)
                }
                Column(Modifier.weight(1f)) {
                    Text(appText("PHASE 15 • CREATOR LAB"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                    Text(appText("Tools 41–50 • 10 creator tools"), color = VipText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(appText("Native Android media APIs • offline-first • no FFmpeg"), color = VipCyan, fontSize = 11.sp)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(appText("SOURCE VIDEO"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                OutlinedButton(onClick = { pickVideo.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (video == null) "Choose video" else "Change video")
                }
                Text(video?.lastPathSegment ?: "No video selected", color = VipMuted, fontSize = 10.sp)
            }
        }
        item { Text(appText("CREATOR TOOLS"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black) }
        items(creatorTools) { tool ->
            val unlocked = Phase15Access.isUnlocked(tool.id, vipPassState)
            Card(
                modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) {
                    if (unlocked) selected = tool else onOpenVipPass()
                },
                colors = CardDefaults.cardColors(containerColor = if (selected.id == tool.id) VipSurfaceRaised else VipSurface),
                border = BorderStroke(1.dp, if (selected.id == tool.id) VipCyan else VipBorder),
                shape = RoundedCornerShape(15.dp)
            ) {
                Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(appText("%02d").format(tool.id), color = VipGold, fontWeight = FontWeight.Black, modifier = Modifier.padding(end = 12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(tool.title, color = VipText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(tool.detail, color = VipMuted, fontSize = 10.sp)
                    }
                    Icon(
                        if (unlocked) Icons.Default.CheckCircle else Icons.Default.Lock,
                        contentDescription = if (unlocked) "Unlocked" else "Locked",
                        tint = if (unlocked) VipCyan else VipGold
                    )
                }
            }
        }
        item {
            Text(appText("ACTION"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
            when (selected.id) {
                41 -> Button(
                    onClick = {
                        val source = video
                        if (source == null) status = "Choose a source video first."
                        else scope.launch {
                            busy = true
                            mediaReport = null
                            status = "Reading media tracks and quality information…"
                            val result = withContext(Dispatchers.IO) { runCatching { inspectMediaQuality(context, source) } }
                            mediaReport = result.getOrNull()
                            status = if (result.isSuccess) "Media inspection complete. Original file was not changed."
                                else "Inspection failed: ${result.exceptionOrNull()?.message ?: "unsupported media"}"
                            busy = false
                        }
                    }, enabled = !busy && video != null, modifier = Modifier.fillMaxWidth()
                ) { Text(appText("Inspect media quality")) }
                43 -> Button(
                    onClick = {
                        val source = video
                        if (source == null) status = "Choose a source video first."
                        else scope.launch {
                            busy = true
                            status = "Splitting video into approximately 30-second parts…"
                            val result = withContext(Dispatchers.IO) { runCatching { splitIntoThirtySecondParts(context, source) } }
                            status = result.fold({ "Saved ${it} video parts to Movies/O Player." }, { "Split failed: ${it.message ?: "unsupported source"}" })
                            busy = false
                        }
                    }, enabled = !busy && video != null, modifier = Modifier.fillMaxWidth()
                ) { Text(appText("Create 30-second parts")) }
                45 -> Button(
                    onClick = {
                        val source = video
                        if (source == null) status = "Choose a source video first."
                        else scope.launch {
                            busy = true
                            status = "Creating HD poster…"
                            val result = withContext(Dispatchers.IO) { runCatching { createPoster(context, source) } }
                            status = result.fold({ "Poster saved to Pictures/O Player." }, { "Poster failed: ${it.message ?: "unknown error"}" })
                            busy = false
                        }
                    }, enabled = !busy && video != null, modifier = Modifier.fillMaxWidth()
                ) { Text(appText("Create HD poster")) }
                46 -> Button(
                    onClick = {
                        val source = video
                        if (source == null) status = "Choose a source video first."
                        else scope.launch {
                            busy = true
                            status = "Extracting one frame per second…"
                            val result = withContext(Dispatchers.IO) { runCatching { extractOneFramePerSecond(context, source) } }
                            status = result.fold({ "Saved ${it} frames to Pictures/O Player Frames." }, { "Frame extraction failed: ${it.message ?: "unknown error"}" })
                            busy = false
                        }
                    }, enabled = !busy && video != null, modifier = Modifier.fillMaxWidth()
                ) { Text(appText("Extract frames every 1 second")) }
                47 -> Button(
                    onClick = {
                        val source = video
                        if (source == null) status = "Choose a source video first."
                        else scope.launch {
                            busy = true
                            status = "Removing container metadata tracks…"
                            val result = withContext(Dispatchers.IO) { runCatching { exportCleanVideo(context, source) } }
                            status = result.fold({ "Clean copy saved to Movies/O Player." }, { "Clean export failed: ${it.message ?: "unknown error"}" })
                            busy = false
                        }
                    }, enabled = !busy && video != null, modifier = Modifier.fillMaxWidth()
                ) { Text(appText("Export privacy-clean copy")) }
                48 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickBatch.launch(arrayOf("video/*", "audio/*", "image/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (batch.isEmpty()) "Choose files to rename" else "Change selection (${batch.size})")
                    }
                    Button(
                        onClick = {
                            if (batch.isEmpty()) status = "Select one or more MediaStore files."
                            else scope.launch {
                                busy = true
                                val result = withContext(Dispatchers.IO) { runCatching { batchRenameMediaStore(context, batch) } }
                                status = result.fold({ "Renamed ${it} of ${batch.size} selected files." }, { "Rename failed: ${it.message ?: "permission denied"}" })
                                busy = false
                            }
                        }, enabled = !busy && batch.isNotEmpty(), modifier = Modifier.fillMaxWidth()
                    ) { Text(appText("Apply date + quality prefixes")) }
                }
                49 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickPhotos.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (photos.isEmpty()) "Choose 1–50 pictures" else "Change pictures (${photos.size}/50)")
                    }
                    OutlinedButton(onClick = { pickAudio.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (soundtrack == null) "Choose audio file" else "Change audio file")
                    }
                    Button(
                        onClick = {
                            val audio = soundtrack
                            if (photos.isEmpty()) status = "Choose at least one picture."
                            else if (audio == null) status = "Choose an audio file first."
                            else scope.launch {
                                busy = true
                                status = "Rendering your audio slideshow offline…"
                                val result = runCatching { renderPhotoSlideshow(context, photos, audio) }
                                result.onSuccess { generatedVideo = it }
                                status = result.fold(
                                    { "Video created. Opening full-screen player… Original audio and pictures are unchanged." },
                                    { "Audio-to-video conversion failed: ${it.message ?: "unsupported media"}" }
                                )
                                busy = false
                            }
                        },
                        enabled = !busy && photos.isNotEmpty() && soundtrack != null,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(appText("Convert audio + pictures to MP4")) }
                    Text(appText("1–50 pictures • 3 seconds per picture • AAC soundtrack • offline processing."), color = VipMuted, fontSize = 10.sp)
                }
                50 -> Button(
                    onClick = {
                        val source = video
                        if (source == null) status = "Choose a source video first."
                        else scope.launch {
                            busy = true
                            status = "Extracting audio and encoding an AAC M4A file offline…"
                            val result = runCatching { extractAudioFromVideo(context, source) }
                            status = result.fold(
                                { "Audio saved to Music/O Player. The original video is unchanged." },
                                { "Video-to-audio conversion failed: ${it.message ?: "unsupported video"}" }
                            )
                            busy = false
                        }
                    },
                    enabled = !busy && video != null,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(appText("Extract audio to M4A")) }
                42 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(appText("Choose a short source video (maximum 6 seconds). Output is a silent forward-and-reverse loop."), color = VipMuted, fontSize = 11.sp, lineHeight = 16.sp)
                    Button(onClick = {
                        val source = video
                        if (source == null) status = "Choose a source video first."
                        else scope.launch {
                            busy = true
                            status = "Preparing reverse frames and rendering boomerang…"
                            val result = runCatching { renderBoomerang(context, source) }
                            result.onSuccess { generatedVideo = it }
                            status = result.fold({ "Boomerang created. Opening full-screen player…" }, { "Boomerang failed: ${it.message ?: "unsupported video"}" })
                            busy = false
                        }
                    }, enabled = !busy && video != null, modifier = Modifier.fillMaxWidth()) {
                        Text(appText("Render boomerang MP4"))
                    }
                }
                44 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickAudio.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (soundtrack == null) "Choose audio (1–30 seconds)" else "Change audio")
                    }
                    Button(onClick = {
                        val source = soundtrack
                        if (source == null) status = "Choose an audio file first."
                        else scope.launch {
                            busy = true
                            status = "Decoding audio and rendering spectrum frames…"
                            val result = runCatching { renderMusicSpectrum(context, source) }
                            result.onSuccess { generatedVideo = it }
                            status = result.fold({ "Music spectrum created. Opening full-screen player…" }, { "Spectrum export failed: ${it.message ?: "unsupported audio"}" })
                            busy = false
                        }
                    }, enabled = !busy && soundtrack != null, modifier = Modifier.fillMaxWidth()) {
                        Text(appText("Render music spectrum MP4"))
                    }
                    Text(appText("PCM audio analysis • 24 frequency bands • soundtrack retained."), color = VipMuted, fontSize = 10.sp)
                }
            }
        }
        mediaReport?.let { report ->
            item {
                Surface(Modifier.fillMaxWidth(), color = VipSurfaceRaised, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, VipCyan.copy(alpha = .35f))) {
                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(appText("MEDIA QUALITY REPORT"), color = VipGold, fontWeight = FontWeight.Black, fontSize = 10.sp)
                        Text(report, color = VipText, fontSize = 11.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
        item {
            if (busy) {
                androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = VipCyan)
                Spacer(Modifier.height(4.dp))
            }
            Surface(Modifier.fillMaxWidth(), color = VipSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, VipBorder)) {
                Text(status, Modifier.padding(13.dp), color = VipText, fontSize = 11.sp, lineHeight = 17.sp)
            }
        }
        item {
            Text(appText("All processing is local. Selected originals are not overwritten. MediaStore and document-provider permissions are respected."), color = VipMuted, fontSize = 10.sp, lineHeight = 15.sp)
        }
    }
}

private fun inspectMediaQuality(context: Context, source: Uri): String {
    val retriever = MediaMetadataRetriever()
    val extractor = MediaExtractor()
    try {
        retriever.setDataSource(context, source)
        extractor.setDataSource(context, source, null)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val bitRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
        val tracks = (0 until extractor.trackCount).mapNotNull { index ->
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: return@mapNotNull null
            val details = buildList {
                add(mime)
                if (format.containsKey(android.media.MediaFormat.KEY_WIDTH) && format.containsKey(android.media.MediaFormat.KEY_HEIGHT)) {
                    add("${format.getInteger(android.media.MediaFormat.KEY_WIDTH)}×${format.getInteger(android.media.MediaFormat.KEY_HEIGHT)}")
                }
                if (format.containsKey(android.media.MediaFormat.KEY_FRAME_RATE)) add("${format.getInteger(android.media.MediaFormat.KEY_FRAME_RATE)} fps")
                if (format.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) add("${format.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)} Hz")
                if (format.containsKey(android.media.MediaFormat.KEY_CHANNEL_COUNT)) add("${format.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT)} channels")
                if (format.containsKey(android.media.MediaFormat.KEY_BIT_RATE)) add("${format.getInteger(android.media.MediaFormat.KEY_BIT_RATE) / 1000} kbps")
            }
            "Track ${index + 1}: " + details.joinToString(" • ")
        }
        val duration = "%02d:%02d".format(durationMs / 60_000L, (durationMs / 1000L) % 60L)
        return buildString {
            appendLine("Duration: $duration")
            appendLine("Video size: ${if (width > 0 && height > 0) "${width}×${height}" else "Not reported"}")
            appendLine("Rotation: ${rotation}°")
            appendLine("Overall bitrate: ${bitRate?.let { "${it / 1000} kbps" } ?: "Not reported"}")
            append(tracks.ifEmpty { listOf("No readable media tracks were reported.") }.joinToString("\n"))
        }
    } finally {
        runCatching { retriever.release() }
        runCatching { extractor.release() }
    }
}

private fun createPoster(context: Context, source: Uri) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, source)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        require(durationMs > 0L) { "Video duration is unavailable." }
        val frame = retriever.getFrameAtTime((durationMs / 2L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: error("No video frame could be decoded.")
        val bitmap = frame.copy(Bitmap.Config.ARGB_8888, true)
        frame.recycle()
        val canvas = Canvas(bitmap)
        val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(150, 0, 0, 0) }
        canvas.drawRect(0f, bitmap.height * .72f, bitmap.width.toFloat(), bitmap.height.toFloat(), shade)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = (bitmap.width * .055f).coerceAtLeast(22f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(4f, 1f, 2f, android.graphics.Color.BLACK)
        }
        canvas.drawText("O PLAYER • HD", bitmap.width * .05f, bitmap.height * .90f, textPaint)
        saveBitmapToGallery(context, bitmap, "OPlayer_Poster_${System.currentTimeMillis()}.jpg")
        bitmap.recycle()
    } finally {
        retriever.release()
    }
}

private fun extractOneFramePerSecond(context: Context, source: Uri): Int {
    val retriever = MediaMetadataRetriever()
    var saved = 0
    try {
        retriever.setDataSource(context, source)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        require(durationMs > 0L) { "Video duration is unavailable." }
        var second = 0L
        while (second < durationMs) {
            val frame = retriever.getFrameAtTime(second * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (frame != null) {
                saveBitmapToGallery(context, frame, "OPlayer_Frame_${second}s_${System.currentTimeMillis()}.jpg")
                frame.recycle()
                saved++
            }
            second += 1_000L
        }
    } finally {
        retriever.release()
    }
    return saved
}

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, name: String) {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/O Player")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Gallery destination could not be created.")
    try {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)) { "JPEG encoding failed." }
        } ?: error("Gallery output stream unavailable.")
        if (Build.VERSION.SDK_INT >= 29) {
            context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }
    } catch (error: Throwable) {
        context.contentResolver.delete(uri, null, null)
        throw error
    }
}

private fun splitIntoThirtySecondParts(context: Context, source: Uri): Int {
    val probe = MediaExtractor()
    val durationUs: Long
    val videoTrack: Int
    try {
        probe.setDataSource(context, source, null)
        durationUs = probe.getTrackFormat((0 until probe.trackCount).first { probe.getTrackFormat(it).getString(android.media.MediaFormat.KEY_MIME)?.startsWith("video/") == true })
            .getLong(android.media.MediaFormat.KEY_DURATION)
        videoTrack = (0 until probe.trackCount).first { probe.getTrackFormat(it).getString(android.media.MediaFormat.KEY_MIME)?.startsWith("video/") == true }
    } finally {
        probe.release()
    }
    require(durationUs > 0L) { "Video duration is unavailable." }
    val boundaries = mutableListOf(0L)
    val scan = MediaExtractor()
    try {
        scan.setDataSource(context, source, null)
        scan.selectTrack(videoTrack)
        var nextTarget = 30_000_000L
        while (true) {
            val time = scan.sampleTime
            if (time < 0L) break
            if (scan.sampleTrackIndex == videoTrack && (scan.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0 && time >= nextTarget) {
                boundaries.add(time)
                nextTarget = time + 30_000_000L
            }
            if (!scan.advance()) break
        }
    } finally {
        scan.release()
    }
    boundaries.add(durationUs)
    var parts = 0
    for (part in 0 until boundaries.lastIndex) {
        val startUs = boundaries[part]
        val endUs = boundaries[part + 1]
        if (endUs <= startUs) continue
        val extractor = MediaExtractor()
        val outputUri: Uri
        val displayName = "OPlayer_Part_${part + 1}_${System.currentTimeMillis()}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/O Player")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        outputUri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create output part.")
        var muxer: MediaMuxer? = null
        var outputDescriptor: android.os.ParcelFileDescriptor? = null
        try {
            extractor.setDataSource(context, source, null)
            outputDescriptor = context.contentResolver.openFileDescriptor(outputUri, "w")
                ?: error("Output descriptor unavailable.")
            muxer = MediaMuxer(outputDescriptor.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val map = mutableMapOf<Int, Int>()
            for (track in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(track)
                val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) map[track] = muxer.addTrack(format)
            }
            require(map.isNotEmpty()) { "No supported audio/video tracks." }
            muxer.start()
            map.keys.forEach { extractor.selectTrack(it) }
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val buffer = java.nio.ByteBuffer.allocate(2 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            while (true) {
                val track = extractor.sampleTrackIndex
                val time = extractor.sampleTime
                if (track < 0 || time < 0L || time >= endUs) break
                if (time >= startUs && track in map) {
                    buffer.clear()
                    val size = extractor.readSampleData(buffer, 0)
                    if (size > 0) {
                        info.set(0, size, time - startUs, extractor.sampleFlags)
                        muxer.writeSampleData(map.getValue(track), buffer, info)
                    }
                }
                if (!extractor.advance()) break
            }
            muxer.stop()
            muxer.release()
            muxer = null
            if (Build.VERSION.SDK_INT >= 29) {
                context.contentResolver.update(outputUri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            }
            parts++
        } catch (error: Throwable) {
            runCatching { muxer?.release() }
            context.contentResolver.delete(outputUri, null, null)
            throw error
        } finally {
            runCatching { outputDescriptor?.close() }
            extractor.release()
        }
    }
    return parts
}

private fun exportCleanVideo(context: Context, source: Uri) {
    val extractor = MediaExtractor()
    val outputName = "OPlayer_Clean_${System.currentTimeMillis()}.mp4"
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, outputName)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/O Player")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
    }
    val outputUri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Could not create clean export.")
    var muxer: MediaMuxer? = null
    try {
        extractor.setDataSource(context, source, null)
        val descriptor = context.contentResolver.openFileDescriptor(outputUri, "w") ?: error("Output descriptor unavailable.")
        descriptor.use {
            muxer = MediaMuxer(it.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val map = mutableMapOf<Int, Int>()
            for (track in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(track)
                val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) map[track] = muxer!!.addTrack(format)
            }
            require(map.isNotEmpty()) { "No compatible media tracks found." }
            muxer!!.start()
            map.keys.forEach { extractor.selectTrack(it) }
            val buffer = java.nio.ByteBuffer.allocate(2 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            while (true) {
                val track = extractor.sampleTrackIndex
                if (track < 0) break
                if (track in map) {
                    buffer.clear()
                    val size = extractor.readSampleData(buffer, 0)
                    if (size > 0) {
                        info.set(0, size, extractor.sampleTime.coerceAtLeast(0L), extractor.sampleFlags)
                        muxer!!.writeSampleData(map.getValue(track), buffer, info)
                    }
                }
                if (!extractor.advance()) break
            }
            muxer!!.stop()
        }
        muxer?.release()
        muxer = null
        if (Build.VERSION.SDK_INT >= 29) {
            context.contentResolver.update(outputUri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        }
    } catch (error: Throwable) {
        runCatching { muxer?.release() }
        context.contentResolver.delete(outputUri, null, null)
        throw error
    } finally {
        extractor.release()
    }
}

private fun batchRenameMediaStore(context: Context, selected: List<Uri>): Int {
    var renamed = 0
    selected.forEachIndexed { index, uri ->
        val name = context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val old = cursor.getString(0) ?: return@use null
                val date = if (!cursor.isNull(1)) cursor.getLong(1) else System.currentTimeMillis() / 1000L
                old to date
            } else null
        } ?: return@forEachIndexed
        val oldName = name.first
        val ext = oldName.substringAfterLast('.', "").let { if (it.isBlank()) "" else ".$it" }
        val base = oldName.removeSuffix(ext)
        if (base.startsWith("OPlayer_")) return@forEachIndexed
        val datePrefix = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(name.second * 1000L))
        val quality = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                when {
                    max(width, height) >= 3840 -> "4K"
                    max(width, height) >= 1280 -> "HD"
                    else -> "MEDIA"
                }
            } finally { retriever.release() }
        }.getOrDefault("MEDIA")
        val newName = "${datePrefix}_${quality}_${base}${ext}".take(220)
        val update = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, newName) }
        if (context.contentResolver.update(uri, update, null, null) > 0) renamed++
    }
    return renamed
}
