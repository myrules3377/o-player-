package com.vipplayer.ui.voice

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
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

private data class VoiceMediaItem(val uri: Uri, val name: String, val video: Boolean, val durationMs: Long)

private fun voiceMediaPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= 33) {
    arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
} else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

@OptIn(UnstableApi::class)
@Composable
fun OfflineVoiceStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mediaItems by remember { mutableStateOf<List<VoiceMediaItem>>(emptyList()) }
    var selectedMedia by remember { mutableStateOf<VoiceMediaItem?>(null) }
    var selected by remember { mutableStateOf(offlineVoicePresets.first()) }
    var activeTab by remember { mutableStateOf("Video") }
    var showStyles by remember { mutableStateOf(false) }
    var styleChosen by remember { mutableStateOf(false) }
    var granted by remember {
        mutableStateOf(voiceMediaPermissions().all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        })
    }
    var loading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Choose media from O Player's own library.") }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var transformer by remember { mutableStateOf<Transformer?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = voiceMediaPermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
        if (!granted) status = "Media permission is needed to browse your O Player library."
    }

    LaunchedEffect(granted) {
        if (!granted) return@LaunchedEffect
        loading = true
        mediaItems = withContext(Dispatchers.IO) {
            val found = mutableListOf<VoiceMediaItem>()
            fun query(uri: Uri, video: Boolean) {
                val idColumn = if (video) MediaStore.Video.Media._ID else MediaStore.Audio.Media._ID
                val nameColumn = if (video) MediaStore.Video.Media.DISPLAY_NAME else MediaStore.Audio.Media.DISPLAY_NAME
                val durationColumn = if (video) MediaStore.Video.Media.DURATION else MediaStore.Audio.Media.DURATION
                runCatching {
                    context.contentResolver.query(uri, arrayOf(idColumn, nameColumn, durationColumn), null, null,
                        if (video) MediaStore.Video.Media.DATE_ADDED + " DESC" else MediaStore.Audio.Media.DATE_ADDED + " DESC"
                    )?.use { cursor ->
                        val idIndex = cursor.getColumnIndexOrThrow(idColumn)
                        val nameIndex = cursor.getColumnIndexOrThrow(nameColumn)
                        val durationIndex = cursor.getColumnIndex(durationColumn)
                        while (cursor.moveToNext()) {
                            val id = cursor.getLong(idIndex)
                            val name = cursor.getString(nameIndex) ?: if (video) "Video" else "Audio"
                            val duration = if (durationIndex >= 0) cursor.getLong(durationIndex) else 0L
                            found += VoiceMediaItem(Uri.withAppendedPath(uri, id.toString()), name, video, duration)
                        }
                    }
                }
            }
            query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
            query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, false)
            found.sortedByDescending { it.durationMs }
        }
        loading = false
    }

    fun releasePlayer() {
        runCatching { player?.release() }
        player = null
    }

    fun preview(uri: Uri, effect: Boolean, preset: OfflineVoicePreset = selected) {
        releasePlayer()
        try {
            val next = MediaPlayer()
            next.setDataSource(context, uri)
            next.setOnPreparedListener { mp ->
                if (effect && Build.VERSION.SDK_INT >= 23) {
                    runCatching {
                        mp.playbackParams = mp.playbackParams
                            .setPitch(preset.pitch.coerceIn(0.65f, 1.5f))
                            .setSpeed(preset.speed.coerceIn(0.65f, 1.5f))
                    }
                }
                runCatching { mp.start() }
                    .onSuccess { status = if (effect) "Selected voice preview is playing." else "Original audio is playing." }
                    .onFailure { status = "Preview failed: ${it.message ?: "playback error"}" }
            }
            next.setOnCompletionListener { status = "Preview finished." }
            next.setOnErrorListener { _, _, _ -> status = "No compatible audio track was found."; true }
            next.prepareAsync()
            player = next
            status = "Preparing preview…"
        } catch (failure: Exception) {
            releasePlayer()
            status = "Could not play this media: ${failure.message ?: "unsupported format"}"
        }
    }

    fun exportFinal(item: VoiceMediaItem) {
        busy = true
        releasePlayer()
        status = if (item.video) "Rendering the changed audio and keeping the original video…" else "Rendering your voice effect…"
        val extension = if (item.video) ".mp4" else ".m4a"
        val output = File(context.cacheDir, "oplayer_voice_${SystemClock.elapsedRealtime()}$extension")
        outputFile = output
        val processor = SonicAudioProcessor().apply {
            setPitch(selected.pitch.coerceIn(0.65f, 1.5f))
            setSpeed(selected.speed.coerceIn(0.65f, 1.5f))
        }
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(item.uri))
            .setRemoveVideo(!item.video)
            .setRemoveAudio(false)
            .setEffects(Effects(listOf(processor), emptyList()))
            .build()
        try {
            val built = Transformer.Builder(context)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                        transformer = null
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                runCatching {
                                    check(output.exists() && output.length() > 0L) { "Export file is empty." }
                                    val collection = if (item.video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                                    val mime = if (item.video) "video/mp4" else "audio/mp4"
                                    val values = ContentValues().apply {
                                        put(MediaStore.MediaColumns.DISPLAY_NAME, "OPlayer_Voice_${System.currentTimeMillis()}$extension")
                                        put(MediaStore.MediaColumns.MIME_TYPE, mime)
                                        if (Build.VERSION.SDK_INT >= 29) {
                                            put(MediaStore.MediaColumns.RELATIVE_PATH, if (item.video) "Movies/O Player" else "Music/O Player")
                                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                                        }
                                    }
                                    val target = context.contentResolver.insert(collection, values) ?: error("Could not create output media.")
                                    try {
                                        context.contentResolver.openOutputStream(target, "w")?.use { stream ->
                                            FileInputStream(output).use { input -> input.copyTo(stream) }
                                        } ?: error("Could not open output stream.")
                                        if (Build.VERSION.SDK_INT >= 29) {
                                            context.contentResolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                                        }
                                        target
                                    } catch (failure: Exception) {
                                        runCatching { context.contentResolver.delete(target, null, null) }
                                        throw failure
                                    }
                                }
                            }
                            output.delete()
                            outputFile = null
                            busy = false
                            status = if (saved.isSuccess) {
                                if (item.video) "FINAL COMPLETE • New MP4 saved in Movies/O Player. Original video is unchanged."
                                else "FINAL COMPLETE • New M4A saved in Music/O Player. Original audio is unchanged."
                            } else "Save failed: ${saved.exceptionOrNull()?.message ?: "storage error"}"
                        }
                    }
                    override fun onError(composition: androidx.media3.transformer.Composition, exportResult: ExportResult, exportException: ExportException) {
                        transformer = null
                        busy = false
                        output.delete()
                        outputFile = null
                        status = "Final conversion failed: ${exportException.message ?: "unsupported media or encoder"}"
                    }
                }).build()
            transformer = built
            built.start(edited, output.absolutePath)
        } catch (failure: Exception) {
            transformer = null
            busy = false
            output.delete()
            outputFile = null
            status = "Could not start conversion: ${failure.message ?: "encoder unavailable"}"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            releasePlayer()
            runCatching { transformer?.cancel() }
            outputFile?.delete()
        }
    }

    Column(
        Modifier.fillMaxSize().background(VipBlack).padding(horizontal = 16.dp)
            .then(if (selectedMedia != null && showStyles && styleChosen) Modifier.verticalScroll(rememberScrollState()) else Modifier)
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !busy) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = VipText) }
            Column(Modifier.weight(1f)) {
                Text("OFFLINE VOICE STUDIO", color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                Text("23 voice styles • O Player library", color = VipText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VipCyan)
        }
        if (!granted) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Allow O Player to browse your local audio and videos.", color = VipText)
                        Button(onClick = { permissionLauncher.launch(voiceMediaPermissions()) }) { Text("Allow media access") }
                    }
                }
            }
        } else if (selectedMedia == null) {
            Text("SELECT MEDIA FROM O PLAYER", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                listOf("Video", "Audio").forEach { tab ->
                    FilterChip(selected = activeTab == tab, onClick = { activeTab = tab }, label = { Text(tab) })
                }
            }
            if (loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = VipCyan) }
            else {
                val visible = mediaItems.filter { if (activeTab == "Video") it.video else !it.video }
                if (visible.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No ${activeTab.lowercase()} found in your library.", color = VipMuted) }
                else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visible, key = { it.uri.toString() }) { item ->
                        GlassCard(Modifier.fillMaxWidth().clickable {
                            selectedMedia = item
                            showStyles = true
                            styleChosen = false
                            status = "Media selected. Choose one of the 23 voice styles below."
                        }) {
                            Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VipCyan)
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(item.name, color = VipText, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                    Text(if (item.video) "VIDEO • audio track will be changed; picture retained" else "AUDIO • offline conversion", color = VipMuted, fontSize = 10.sp)
                                }
                                Text("SELECT", color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        } else {
            val item = selectedMedia!!
            GlassCard(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                if (styleChosen) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (item.video) "VIDEO" else "AUDIO", color = VipGold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                            Text(item.name, color = VipText, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        TextButton(onClick = { selectedMedia = null; showStyles = false; styleChosen = false }, enabled = !busy) { Text("Change") }
                        TextButton(onClick = { preview(item.uri, false) }, enabled = !busy) { Text("Original") }
                    }
                } else {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (item.video) "SELECTED VIDEO" else "SELECTED AUDIO", color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text(item.name, color = VipText, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { selectedMedia = null; showStyles = false; styleChosen = false }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Change media", maxLines = 1) }
                            OutlinedButton(onClick = { preview(item.uri, false) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Original preview", maxLines = 1) }
                        }
                        Button(onClick = { showStyles = true; styleChosen = false; status = "Choose a voice style below, then continue to controls." }, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)) { Text("NEXT • VOICE STYLES") }
                    }
                }
            }
            if (showStyles) {
                if (!styleChosen) {
                    Text("CHOOSE A VOICE STYLE", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(vertical = 5.dp))
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(offlineVoicePresets, key = { it.id }) { preset ->
                            GlassCard(Modifier.fillMaxWidth().clickable(enabled = !busy) {
                                selected = preset
                                styleChosen = true
                                status = "Voice style selected. Starting preview."
                                preview(item.uri, true, preset)
                            }) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("◉", color = VipCyan)
                                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                        Text(preset.name, color = VipText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(preset.style, color = VipMuted, fontSize = 10.sp)
                                    }
                                    Text("SELECT", color = VipGold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                } else {
                    GlassCard(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VipCyan, modifier = Modifier.size(24.dp))
                            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                Text("ACTIVE VOICE STYLE", color = VipMuted, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                Text(selected.name, color = VipGold, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                                Text(selected.style, color = VipMuted, fontSize = 9.sp, maxLines = 1)
                            }
                            TextButton(onClick = { styleChosen = false; status = "Choose another voice style." }, enabled = !busy) { Text("Change") }
                        }
                    }
                    GlassCard(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text("VOICE EFFECT CONTROLS", color = VipGold, fontWeight = FontWeight.Black, fontSize = 9.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Pitch", color = VipMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                                        Text("%.2f".format(selected.pitch), color = VipText, fontSize = 10.sp)
                                    }
                                    Slider(
                                        value = selected.pitch,
                                        onValueChange = { selected = selected.copy(pitch = it) },
                                        valueRange = 0.65f..1.5f,
                                        modifier = Modifier.fillMaxWidth().height(42.dp)
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Speed", color = VipMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                                        Text("%.2f".format(selected.speed), color = VipText, fontSize = 10.sp)
                                    }
                                    Slider(
                                        value = selected.speed,
                                        onValueChange = { selected = selected.copy(speed = it) },
                                        valueRange = 0.65f..1.5f,
                                        modifier = Modifier.fillMaxWidth().height(42.dp)
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { preview(item.uri, true) }, enabled = !busy, modifier = Modifier.weight(1f).height(42.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("Preview", maxLines = 1) }
                                Button(onClick = { exportFinal(item) }, enabled = !busy, modifier = Modifier.weight(1f).height(42.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)) {
                                    Text(if (busy) "PROCESSING…" else "FINAL", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (status.isNotBlank()) Text(status, color = VipCyan, fontSize = 10.sp, modifier = Modifier.padding(vertical = 7.dp))
    }
}
