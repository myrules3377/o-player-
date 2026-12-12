package com.vipplayer.ui.music

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.content.IntentSender
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StudioTab { EQUALIZER, TAGS, CUTTER }

@Composable
fun AudioStudioScreen(
    audioSessionId: Int,
    currentTrackUri: Uri?,
    currentTitle: String,
    currentArtist: String,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(StudioTab.EQUALIZER) }
    Column(Modifier.fillMaxSize().background(VipBlack)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = VipText) }
            Column(Modifier.weight(1f)) {
                Text("VIP AUDIO STUDIO", color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                Text("Shape your sound", color = VipText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            Icon(Icons.Default.Tune, contentDescription = null, tint = VipCyan)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioTab.entries.forEach { tab ->
                val label = when (tab) {
                    StudioTab.EQUALIZER -> "Equalizer"
                    StudioTab.TAGS -> "Tag Editor"
                    StudioTab.CUTTER -> "Ringtone Cutter"
                }
                TextButton(onClick = { selectedTab = tab }) {
                    Text(label, color = if (selectedTab == tab) VipGold else VipMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        when (selectedTab) {
            StudioTab.EQUALIZER -> EqualizerPanel(audioSessionId)
            StudioTab.TAGS -> TagEditorPanel(currentTrackUri, currentTitle, currentArtist)
            StudioTab.CUTTER -> RingtoneCutterPanel()
        }
    }
}

@Composable
private fun EqualizerPanel(audioSessionId: Int) {
    var equalizer by remember(audioSessionId) { mutableStateOf<Equalizer?>(null) }
    var enabled by remember(audioSessionId) { mutableStateOf(false) }
    var error by remember(audioSessionId) { mutableStateOf<String?>(null) }
    val levels = remember(audioSessionId) { mutableStateListOf<Float>() }
    var range by remember(audioSessionId) { mutableStateOf(ShortArray(2)) }
    var presetNames by remember(audioSessionId) { mutableStateOf<List<String>>(emptyList()) }
    var presetExpanded by remember { mutableStateOf(false) }
    var chosenPreset by remember { mutableStateOf("Custom") }

    DisposableEffect(audioSessionId) {
        if (audioSessionId > 0) {
            try {
                val fx = Equalizer(0, audioSessionId)
                equalizer = fx
                range = fx.bandLevelRange
                repeat(fx.numberOfBands.toInt()) { band -> levels.add(fx.getBandLevel(band.toShort()).toFloat()) }
                presetNames = (0 until fx.numberOfPresets.toInt()).map { fx.getPresetName(it.toShort()) }
                fx.enabled = true
                enabled = true
            } catch (e: Exception) {
                error = e.message ?: "Equalizer is not available on this device."
            }
        } else error = "Start playing a track first. The audio session becomes available during playback."
        onDispose {
            runCatching { equalizer?.release() }
            equalizer = null
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("5-BAND EQUALIZER", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                        Text("Adjust the sound of the active player session.", color = VipMuted, fontSize = 12.sp)
                    }
                    androidx.compose.material3.Switch(checked = enabled, onCheckedChange = {
                        enabled = it
                        runCatching { equalizer?.enabled = it }.onFailure { e -> error = e.message }
                    })
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sound preset", color = VipText, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { presetExpanded = true }) { Text(chosenPreset + "  ▾", color = VipCyan) }
                    DropdownMenu(expanded = presetExpanded, onDismissRequest = { presetExpanded = false }) {
                        DropdownMenuItem(text = { Text("Custom") }, onClick = { chosenPreset = "Custom"; presetExpanded = false })
                        presetNames.forEachIndexed { index, name ->
                            DropdownMenuItem(text = { Text(name) }, onClick = {
                                runCatching {
                                    equalizer?.usePreset(index.toShort())
                                    levels.indices.forEach { levels[it] = equalizer?.getBandLevel(it.toShort())?.toFloat() ?: levels[it] }
                                    chosenPreset = name
                                }.onFailure { error = it.message }
                                presetExpanded = false
                            })
                        }
                    }
                    if (levels.isEmpty()) Text("Equalizer bands will appear when a supported audio session is active.", color = VipMuted, fontSize = 12.sp)
                    levels.forEachIndexed { index, level ->
                        val centerHz = runCatching { equalizer?.getCenterFreq(index.toShort())?.div(1000) }.getOrNull()
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(centerHz?.let { "${it} kHz" } ?: "Band ${index + 1}", color = VipText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                Text("${level.toInt()} dB", color = VipGold, fontSize = 11.sp)
                            }
                            Slider(
                                value = level,
                                onValueChange = { value ->
                                    levels[index] = value
                                    chosenPreset = "Custom"
                                    runCatching { equalizer?.setBandLevel(index.toShort(), value.toInt().toShort()) }
                                        .onFailure { error = it.message }
                                },
                                valueRange = range[0].toFloat()..range[1].toFloat(),
                                enabled = enabled && equalizer != null
                            )
                        }
                    }
                }
            }
        }
        if (error != null) item { Text(error!!, color = VipGold, fontSize = 12.sp) }
        item { Text("Equalizer support and available bands depend on the Android device audio effects.", color = VipMuted, fontSize = 11.sp) }
    }
}

@Composable
private fun TagEditorPanel(trackUri: Uri?, title: String, artist: String) {
    val context = LocalContext.current
    var editedTitle by remember(trackUri, title) { mutableStateOf(title) }
    var editedArtist by remember(trackUri, artist) { mutableStateOf(artist) }
    var editedAlbum by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Choose a track in Music Library to edit its media-library details.") }
    var pendingSave by remember { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && trackUri != null) {
            saveMediaStoreTags(context, trackUri, editedTitle, editedArtist, editedAlbum)
                .also { message = if (it) "Media library details updated." else "Android did not allow this edit." }
        } else message = "Edit permission was not granted."
        pendingSave = false
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("TRACK DETAILS", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    OutlinedTextField(editedTitle, { editedTitle = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(editedArtist, { editedArtist = it }, label = { Text("Artist") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(editedAlbum, { editedAlbum = it }, label = { Text("Album (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = {
                            if (trackUri == null) {
                                message = "Play or select a track first."
                            } else if (Build.VERSION.SDK_INT >= 30) {
                                try {
                                    val request = MediaStore.createWriteRequest(context.contentResolver, listOf(trackUri))
                                    saveLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                                    pendingSave = true
                                } catch (e: Exception) { message = e.message ?: "Could not request edit access." }
                            } else {
                                val ok = saveMediaStoreTags(context, trackUri, editedTitle, editedArtist, editedAlbum)
                                message = if (ok) "Media library details updated." else "This Android version denied the media edit."
                            }
                        },
                        enabled = trackUri != null && !pendingSave,
                        colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.padding(3.dp))
                        Text(if (pendingSave) "Waiting for permission…" else "Save details")
                    }
                    Text(message, color = VipMuted, fontSize = 12.sp)
                    Text("This edits Android MediaStore library fields. It does not rewrite embedded ID3 tags inside the audio file.", color = VipMuted, fontSize = 10.sp)
                }
            }
        }
    }
}

private fun saveMediaStoreTags(context: Context, uri: Uri, title: String, artist: String, album: String): Boolean {
    return runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.TITLE, title.trim())
            put(MediaStore.Audio.Media.ARTIST, artist.trim())
            if (album.isNotBlank()) put(MediaStore.Audio.Media.ALBUM, album.trim())
        }
        context.contentResolver.update(uri, values, null, null) > 0
    }.getOrDefault(false)
}

@Composable
private fun RingtoneCutterPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceName by remember { mutableStateOf("No audio file selected") }
    var durationMs by remember { mutableStateOf(0L) }
    var startMs by remember { mutableStateOf(0f) }
    var endMs by remember { mutableStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Select an audio file to create a short M4A ringtone clip.") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            sourceUri = uri
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch {
                val info = withContext(Dispatchers.IO) { readAudioInfo(context, uri) }
                if (info != null) {
                    sourceName = info.first
                    durationMs = info.second
                    startMs = 0f
                    endMs = info.second.toFloat()
                    message = "Choose a start and end point, then export the selected audio."
                } else {
                    sourceUri = null
                    message = "Could not read this audio file. Choose a supported local audio file."
                }
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("RINGTONE CUTTER", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    Text(sourceName, color = VipText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Button(onClick = { picker.launch(arrayOf("audio/*")) }, colors = ButtonDefaults.buttonColors(containerColor = VipSurfaceButton(), contentColor = VipText)) {
                        Icon(Icons.Default.ContentCut, contentDescription = null)
                        Text("Choose audio file")
                    }
                    if (durationMs > 0L) {
                        Text("Start • ${formatStudioTime(startMs.toLong())}", color = VipCyan, fontSize = 12.sp)
                        Slider(value = startMs, onValueChange = { startMs = it.coerceIn(0f, (endMs - 1000f).coerceAtLeast(0f)) }, valueRange = 0f..durationMs.toFloat())
                        Text("End • ${formatStudioTime(endMs.toLong())}", color = VipCyan, fontSize = 12.sp)
                        Slider(value = endMs, onValueChange = { endMs = it.coerceIn((startMs + 1000f).coerceAtMost(durationMs.toFloat()), durationMs.toFloat()) }, valueRange = 0f..durationMs.toFloat())
                        Text("Clip length: ${formatStudioTime((endMs - startMs).toLong())}", color = VipMuted, fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            val uri = sourceUri ?: return@Button
                            busy = true
                            message = "Exporting audio clip…"
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { exportAudioClip(context, uri, startMs.toLong() * 1000L, endMs.toLong() * 1000L) }
                                message = result.second
                                busy = false
                            }
                        },
                        enabled = sourceUri != null && durationMs > 0L && endMs - startMs >= 1000f && !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)
                    ) {
                        if (busy) CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Save, contentDescription = null)
                        Text(if (busy) "Exporting…" else "Export ringtone clip")
                    }
                    Text(message, color = VipMuted, fontSize = 12.sp)
                    Text("Exports an audio-only M4A clip to Music/O Player on Android 10+. This first version supports MP4/M4A-compatible audio codecs; it does not modify the original file.", color = VipMuted, fontSize = 10.sp)
                }
            }
        }
    }
}

private fun VipSurfaceButton() = android.graphics.Color.rgb(35, 39, 48).let { androidx.compose.ui.graphics.Color(it) }

private fun readAudioInfo(context: Context, uri: Uri): Pair<String, Long>? = runCatching {
    val extractor = MediaExtractor()
    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
        extractor.setDataSource(pfd.fileDescriptor)
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: return null
        val format = extractor.getTrackFormat(track)
        val duration = format.getLong(MediaFormat.KEY_DURATION) / 1000L
        val name = context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "Selected audio"
        extractor.release()
        name to duration
    }
} .getOrNull()

private fun exportAudioClip(context: Context, source: Uri, startUs: Long, endUs: Long): Pair<Boolean, String> {
    if (Build.VERSION.SDK_INT < 29) return false to "Ringtone export requires Android 10 or later in this version."
    if (endUs <= startUs) return false to "End time must be after start time."
    var extractor: MediaExtractor? = null
    var muxer: MediaMuxer? = null
    var outputUri: Uri? = null
    return try {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "OPlayer_Ringtone_${System.currentTimeMillis()}.m4a")
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/O Player")
            put(MediaStore.Audio.Media.IS_MUSIC, 0)
            put(MediaStore.Audio.Media.IS_RINGTONE, 1)
        }
        outputUri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false to "Could not create the output file."
        val pfd = context.contentResolver.openFileDescriptor(outputUri, "w")
            ?: return false to "Could not open the output file."
        pfd.use { descriptor ->
            extractor = MediaExtractor()
            extractor!!.setDataSource(context, source, null)
            val audioTrack = (0 until extractor!!.trackCount).firstOrNull {
                extractor!!.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw IllegalArgumentException("No audio track found.")
            val format = extractor!!.getTrackFormat(audioTrack)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime != "audio/mp4a-latm") throw IllegalArgumentException("This file uses $mime. Choose AAC audio in an M4A/MP4 file.")
            extractor!!.selectTrack(audioTrack)
            extractor!!.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            muxer = MediaMuxer(descriptor.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer!!.addTrack(format)
            muxer!!.start()
            val buffer = ByteBuffer.allocate((format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 1024 * 1024)).coerceAtLeast(1024 * 1024))
            val info = MediaCodec.BufferInfo()
            var written = 0
            while (true) {
                buffer.clear()
                val size = extractor!!.readSampleData(buffer, 0)
                if (size < 0) break
                val sampleTime = extractor!!.sampleTime
                if (sampleTime >= endUs) break
                if (sampleTime >= startUs) {
                    info.offset = 0
                    info.size = size
                    info.presentationTimeUs = sampleTime - startUs
                    info.flags = extractor!!.sampleFlags
                    muxer!!.writeSampleData(0, buffer, info)
                    written++
                }
                extractor!!.advance()
            }
            muxer!!.stop()
            if (written == 0) throw IllegalArgumentException("No audio samples were found in this time range.")
        }
        true to "Ringtone clip saved in Music/O Player."
    } catch (e: Exception) {
        outputUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
        false to (e.message ?: "Could not export this audio clip.")
    } finally {
        runCatching { muxer?.release() }
        runCatching { extractor?.release() }
    }
}

private fun formatStudioTime(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.getDefault(), "%d:%02d", seconds / 60L, seconds % 60L)
}
