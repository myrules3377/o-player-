package com.vipplayer.ui.voice

import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

@OptIn(UnstableApi::class)
@Composable
fun OfflineVoiceStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(offlineVoicePresets.first()) }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceName by remember { mutableStateOf<String?>(null) }
    var nextStep by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Choose an audio or video file. All processing stays on this device.") }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var transformer by remember { mutableStateOf<Transformer?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }

    val openMedia = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            runCatching { player?.release() }
            player = null
            sourceUri = uri
            nextStep = false
            sourceName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment ?: "Selected media"
            status = "Media selected. Listen to the original audio, then tap Next."
        }
    }

    val saveAudio = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mp4")) { target ->
        val source = outputFile
        if (target != null && source != null) {
            scope.launch {
                busy = true
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(target, "w")?.use { out ->
                            FileInputStream(source).use { input -> input.copyTo(out) }
                        } ?: error("Could not open the selected save location.")
                    }
                }
                source.delete()
                outputFile = null
                busy = false
                status = if (result.isSuccess) "Voice-changed audio saved as a new M4A file. Original media was not changed."
                    else "Save failed: " + (result.exceptionOrNull()?.message ?: "storage error")
            }
        } else {
            source?.delete()
            outputFile = null
            status = "Save cancelled. Temporary export removed."
        }
    }

    fun preview(uri: Uri, applyEffect: Boolean) {
        runCatching { player?.release() }
        player = null
        try {
            val next = MediaPlayer()
            next.setDataSource(context, uri)
            next.setOnPreparedListener { mp ->
                if (applyEffect && android.os.Build.VERSION.SDK_INT >= 23) {
                    runCatching {
                        mp.playbackParams = mp.playbackParams
                            .setPitch(selected.pitch.coerceIn(0.7f, 1.5f))
                            .setSpeed(selected.speed.coerceIn(0.7f, 1.5f))
                    }
                }
                runCatching { mp.start() }
                    .onSuccess { status = if (applyEffect) "Voice style preview playing." else "Original audio preview playing." }
                    .onFailure { status = "Playback could not start: " + (it.message ?: "media error") }
            }
            next.setOnCompletionListener { status = "Preview finished." }
            next.setOnErrorListener { _, _, _ -> status = "Preview failed. This media may not contain a compatible audio track."; true }
            next.prepareAsync()
            player = next
            status = "Preparing audio preview…"
        } catch (failure: Exception) {
            runCatching { player?.release() }
            player = null
            status = "Preview could not open this media: " + (failure.message ?: "unsupported media")
        }
    }

    fun exportVoice(uri: Uri) {
        busy = true
        status = "Rendering voice style locally…"
        val output = File(context.cacheDir, "voice_studio_" + SystemClock.elapsedRealtime() + ".m4a")
        outputFile = output
        val processor = SonicAudioProcessor().apply {
            setPitch(selected.pitch.coerceIn(0.7f, 1.5f))
            setSpeed(selected.speed.coerceIn(0.7f, 1.5f))
        }
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(uri))
            .setRemoveVideo(true)
            .setEffects(Effects(listOf(processor), emptyList()))
            .build()
        try {
            val built = Transformer.Builder(context)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                        transformer = null
                        busy = false
                        if (output.exists() && output.length() > 0L) {
                            status = "Export complete • " + (output.length() / 1024L) + " KB. Save your new audio file."
                            saveAudio.launch("OPlayer_Voice_Studio.m4a")
                        } else {
                            output.delete()
                            outputFile = null
                            status = "Export completed without a valid audio file."
                        }
                    }
                    override fun onError(composition: androidx.media3.transformer.Composition, exportResult: ExportResult, exportException: ExportException) {
                        transformer = null
                        busy = false
                        output.delete()
                        outputFile = null
                        status = "Voice export failed: " + (exportException.message ?: "unsupported media or audio track")
                    }
                })
                .build()
            transformer = built
            built.start(edited, output.absolutePath)
        } catch (failure: Exception) {
            transformer = null
            busy = false
            output.delete()
            outputFile = null
            status = "Could not start voice export: " + (failure.message ?: "encoder unavailable")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { player?.release() }
            runCatching { transformer?.cancel() }
            outputFile?.delete()
        }
    }

    Column(Modifier.fillMaxSize().background(VipBlack).padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = VipText) }
            Column(Modifier.weight(1f)) {
                Text("OFFLINE VOICE STUDIO", color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                Text("20 voice styles • on-device DSP", color = VipText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VipCyan)
        }
        GlassCard(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("YOUR MEDIA", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text(sourceName ?: "No audio or video selected", color = VipText, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { openMedia.launch(arrayOf("audio/*", "video/*")) }, enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Text("  Choose media")
                    }
                    OutlinedButton(onClick = { sourceUri?.let { preview(it, false) } }, enabled = sourceUri != null && !busy) {
                        Text("Listen")
                    }
                }
                if (!nextStep) {
                    Button(onClick = { if (sourceUri != null) { runCatching { player?.pause() }; nextStep = true; status = "Choose a voice style, preview it, then export." } },
                        enabled = sourceUri != null && !busy, modifier = Modifier.fillMaxWidth()) { Text("Next") }
                } else {
                    Text("CHOOSE YOUR VOICE STYLE", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        if (nextStep) {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(offlineVoicePresets, key = { it.id }) { preset ->
                    GlassCard(Modifier.fillMaxWidth().clickable(enabled = !busy) { selected = preset }) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (selected.id == preset.id) "●" else "○", color = if (selected.id == preset.id) VipGold else VipMuted)
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(preset.name, color = if (selected.id == preset.id) VipGold else VipText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(preset.style, color = VipMuted, fontSize = 10.sp)
                            }
                            Text("P ${preset.pitch}  S ${preset.speed}", color = VipCyan, fontSize = 9.sp)
                        }
                    }
                }
            }
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(status, color = VipMuted, fontSize = 11.sp)
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = VipCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { sourceUri?.let { preview(it, true) } }, enabled = sourceUri != null && !busy,
                            modifier = Modifier.weight(1f)) { Text("Preview style") }
                        Button(onClick = { sourceUri?.let { exportVoice(it) } }, enabled = sourceUri != null && !busy,
                            modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)) {
                            Text("Export M4A")
                        }
                    }
                    OutlinedButton(onClick = { runCatching { player?.release() }; player = null; sourceUri = null; sourceName = null; nextStep = false; openMedia.launch(arrayOf("audio/*", "video/*")) },
                        enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Choose another file") }
                }
            }
        } else {
            Text(status, color = VipMuted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 10.dp))
        }
        Text("Supports device-decodable audio tracks from selected audio/video files. Exports a new AAC/M4A audio file. Offline DSP only; no AI cloning. Use media you own or have permission to edit.", color = VipMuted, fontSize = 9.sp, modifier = Modifier.padding(bottom = 8.dp))
    }
}
