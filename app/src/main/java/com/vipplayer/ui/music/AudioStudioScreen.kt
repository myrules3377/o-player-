package com.vipplayer.ui.music

import com.vipplayer.ui.language.appText
import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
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
import androidx.media3.common.C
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
                Text(appText("VIP AUDIO STUDIO"), color = VipGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                Text(appText("Shape your sound"), color = VipText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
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
    var bassBoost by remember(audioSessionId) { mutableStateOf<BassBoost?>(null) }
    var presetReverb by remember(audioSessionId) { mutableStateOf<PresetReverb?>(null) }
    var enabled by remember(audioSessionId) { mutableStateOf(false) }
    var bassEnabled by remember(audioSessionId) { mutableStateOf(false) }
    var reverbEnabled by remember(audioSessionId) { mutableStateOf(false) }
    var error by remember(audioSessionId) { mutableStateOf<String?>(null) }
    val levels = remember(audioSessionId) { mutableStateListOf<Float>() }
    var range by remember(audioSessionId) { mutableStateOf(-1500f..1500f) }
    var presetNames by remember(audioSessionId) { mutableStateOf<List<String>>(emptyList()) }
    var presetExpanded by remember { mutableStateOf(false) }
    var chosenPreset by remember { mutableStateOf("Custom") }

    DisposableEffect(audioSessionId) {
        // Media3 uses AUDIO_SESSION_ID_UNSET (0) until an output audio session exists.
        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
            runCatching { Equalizer(0, audioSessionId) }
                .onSuccess { fx ->
                    equalizer = fx
                    runCatching {
                        val bandRange = fx.bandLevelRange
                        if (bandRange.size >= 2 && bandRange[0] < bandRange[1]) {
                            range = bandRange[0].toFloat()..bandRange[1].toFloat()
                        }
                        repeat(fx.numberOfBands.toInt()) { band ->
                            levels.add(fx.getBandLevel(band.toShort()).toFloat())
                        }
                        presetNames = (0 until fx.numberOfPresets.toInt())
                            .mapNotNull { index -> runCatching { fx.getPresetName(index.toShort()) }.getOrNull() }
                        fx.enabled = true
                        enabled = true
                    }.onFailure { failure ->
                        error = "Equalizer is unavailable: ${failure.message ?: "unsupported device effect"}"
                        runCatching { fx.release() }
                        equalizer = null
                        levels.clear()
                    }
                }
                .onFailure { error = "Equalizer is not supported on this device." }

            // Optional effects are independent: failure of one must not disable playback or the EQ.
            runCatching { BassBoost(0, audioSessionId) }
                .onSuccess { effect ->
                    bassBoost = effect
                    runCatching {
                        effect.setStrength(500)
                        effect.enabled = true
                        bassEnabled = true
                    }.onFailure {
                        error = "Bass Boost is unsupported on this device."
                        runCatching { effect.release() }
                        bassBoost = null
                    }
                }
                .onFailure { /* Unsupported audio effect: keep the rest of the studio available. */ }

            runCatching { PresetReverb(0, audioSessionId) }
                .onSuccess { effect ->
                    presetReverb = effect
                    runCatching {
                        effect.preset = PresetReverb.PRESET_LARGEHALL
                        effect.enabled = true
                        reverbEnabled = true
                    }.onFailure {
                        error = "Preset Reverb is unsupported on this device."
                        runCatching { effect.release() }
                        presetReverb = null
                    }
                }
                .onFailure { /* Reverb is optional and may not exist on low-end devices. */ }
        } else {
            error = "Start playing a track first. The audio session becomes available during playback."
        }

        onDispose {
            runCatching { equalizer?.enabled = false }
            runCatching { bassBoost?.enabled = false }
            runCatching { presetReverb?.enabled = false }
            runCatching { equalizer?.release() }
            runCatching { bassBoost?.release() }
            runCatching { presetReverb?.release() }
            equalizer = null
            bassBoost = null
            presetReverb = null
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(appText("5-BAND EQUALIZER"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                            Text(appText("Adjust the sound of the active player session."), color = VipMuted, fontSize = 12.sp)
                        }
                        androidx.compose.material3.Switch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                runCatching { equalizer?.enabled = checked }
                                    .onSuccess { enabled = checked }
                                    .onFailure { error = "Equalizer could not be updated on this device." }
                            },
                            enabled = equalizer != null
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(appText("Bass Boost"), color = VipText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        androidx.compose.material3.Switch(
                            checked = bassEnabled,
                            onCheckedChange = { checked ->
                                runCatching { bassBoost?.enabled = checked }
                                    .onSuccess { bassEnabled = checked }
                                    .onFailure { error = "Bass Boost is unavailable on this device." }
                            },
                            enabled = bassBoost != null
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(appText("Preset Reverb"), color = VipText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        androidx.compose.material3.Switch(
                            checked = reverbEnabled,
                            onCheckedChange = { checked ->
                                runCatching { presetReverb?.enabled = checked }
                                    .onSuccess { reverbEnabled = checked }
                                    .onFailure { error = "Preset Reverb is unavailable on this device." }
                            },
                            enabled = presetReverb != null
                        )
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(appText("Sound preset"), color = VipText, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { presetExpanded = true }, enabled = equalizer != null) {
                        Text(chosenPreset + "  ▾", color = VipCyan)
                    }
                    DropdownMenu(expanded = presetExpanded, onDismissRequest = { presetExpanded = false }) {
                        DropdownMenuItem(text = { Text(appText("Custom")) }, onClick = { chosenPreset = "Custom"; presetExpanded = false })
                        presetNames.forEachIndexed { index, name ->
                            DropdownMenuItem(text = { Text(name) }, onClick = {
                                runCatching {
                                    val fx = equalizer ?: throw IllegalStateException("Equalizer is unavailable")
                                    fx.usePreset(index.toShort())
                                    levels.indices.forEach { band ->
                                        levels[band] = fx.getBandLevel(band.toShort()).toFloat()
                                    }
                                    chosenPreset = name
                                }.onFailure { error = "Could not apply this preset on the current device." }
                                presetExpanded = false
                            })
                        }
                    }
                    if (levels.isEmpty()) {
                        Text(appText("Equalizer bands will appear when a supported audio session is active."), color = VipMuted, fontSize = 12.sp)
                    }
                    levels.forEachIndexed { index, level ->
                        val centerHz = runCatching { equalizer?.getCenterFreq(index.toShort()) }.getOrNull()
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(centerHz?.let { if (it < 1000) "${it} Hz" else String.format(java.util.Locale.US, "%.1f kHz", it / 1000f) } ?: "Band ${index + 1}", color = VipText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                Text(appText("${level.toInt()} dB"), color = VipGold, fontSize = 11.sp)
                            }
                            Slider(
                                value = level.coerceIn(range.start, range.endInclusive),
                                onValueChange = { value ->
                                    levels[index] = value
                                    chosenPreset = "Custom"
                                    runCatching {
                                        equalizer?.setBandLevel(index.toShort(), value.toInt().toShort())
                                            ?: throw IllegalStateException("Equalizer is unavailable")
                                    }.onFailure { error = "Band update is not supported on this device." }
                                },
                                valueRange = range,
                                enabled = enabled && equalizer != null
                            )
                        }
                    }
                }
            }
        }
        if (error != null) item { Text(error!!, color = VipGold, fontSize = 12.sp) }
        item { Text(appText("Frequency bands are reported by the device audio effect. The app shows the exact supported band centers; hardware may not expose every frequency up to 20 kHz."), color = VipMuted, fontSize = 11.sp) }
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
                    Text(appText("TRACK DETAILS"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    OutlinedTextField(editedTitle, { editedTitle = it }, label = { Text(appText("Title")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(editedArtist, { editedArtist = it }, label = { Text(appText("Artist")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(editedAlbum, { editedAlbum = it }, label = { Text(appText("Album (optional)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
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
                    Text(appText("This edits Android MediaStore library fields. It does not rewrite embedded ID3 tags inside the audio file."), color = VipMuted, fontSize = 10.sp)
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
                    Text(appText("RINGTONE CUTTER"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    Text(sourceName, color = VipText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Button(onClick = { picker.launch(arrayOf("audio/*")) }, colors = ButtonDefaults.buttonColors(containerColor = VipSurfaceButton(), contentColor = VipText)) {
                        Icon(Icons.Default.ContentCut, contentDescription = null)
                        Text(appText("Choose audio file"))
                    }
                    if (durationMs > 0L) {
                        Text(appText("Start • ${formatStudioTime(startMs.toLong())}"), color = VipCyan, fontSize = 12.sp)
                        Slider(value = startMs, onValueChange = { startMs = it.coerceIn(0f, (endMs - 1000f).coerceAtLeast(0f)) }, valueRange = 0f..durationMs.toFloat())
                        Text(appText("End • ${formatStudioTime(endMs.toLong())}"), color = VipCyan, fontSize = 12.sp)
                        Slider(value = endMs, onValueChange = { endMs = it.coerceIn((startMs + 1000f).coerceAtMost(durationMs.toFloat()), durationMs.toFloat()) }, valueRange = 0f..durationMs.toFloat())
                        Text(appText("Clip length: ${formatStudioTime((endMs - startMs).toLong())}"), color = VipMuted, fontSize = 11.sp)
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
                    Text(appText("Exports an audio-only M4A clip to Music/O Player on Android 10+. This first version supports MP4/M4A-compatible audio codecs; it does not modify the original file."), color = VipMuted, fontSize = 10.sp)
                }
            }
        }
    }
}

private fun VipSurfaceButton() = android.graphics.Color.rgb(35, 39, 48).let { androidx.compose.ui.graphics.Color(it) }

private fun readAudioInfo(context: Context, uri: Uri): Pair<String, Long>? {
    val extractor = MediaExtractor()
    return try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            extractor.setDataSource(pfd.fileDescriptor)
            val track = (0 until extractor.trackCount).firstOrNull { index ->
                runCatching {
                    extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                }.getOrDefault(false)
            } ?: return null
            val durationMs = extractor.getTrackFormat(track)
                .getLong(MediaFormat.KEY_DURATION) / 1000L
            val name = context.contentResolver.query(
                uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: "Selected audio"
            name to durationMs
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { extractor.release() }
    }
}

private fun exportAudioClip(context: Context, source: Uri, startUs: Long, endUs: Long): Pair<Boolean, String> {
    if (Build.VERSION.SDK_INT < 29) return false to "Ringtone export requires Android 10 or later in this version."
    if (endUs <= startUs) return false to "End time must be after start time."

    var extractor: MediaExtractor? = null
    var muxer: MediaMuxer? = null
    var outputUri: Uri? = null
    var outputCommitted = false

    return try {
        val displayName = "OPlayer_Ringtone_${System.currentTimeMillis()}.m4a"
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/O Player")
            put(MediaStore.Audio.Media.IS_MUSIC, 0)
            put(MediaStore.Audio.Media.IS_RINGTONE, 1)
            put(MediaStore.Audio.Media.IS_NOTIFICATION, 0)
            put(MediaStore.Audio.Media.IS_ALARM, 0)
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        outputUri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Could not create the output file.")

        val outputDescriptor = context.contentResolver.openFileDescriptor(outputUri, "w")
            ?: throw IllegalStateException("Could not open the output file.")

        outputDescriptor.use { descriptor ->
            extractor = MediaExtractor()
            extractor!!.setDataSource(context, source, null)

            val audioTrack = (0 until extractor!!.trackCount).firstOrNull { index ->
                runCatching {
                    extractor!!.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                }.getOrDefault(false)
            } ?: throw IllegalArgumentException("No audio track found.")

            val format = extractor!!.getTrackFormat(audioTrack)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime != "audio/mp4a-latm") {
                throw IllegalArgumentException("This file uses $mime. Choose AAC audio in an M4A/MP4 file.")
            }

            extractor!!.selectTrack(audioTrack)
            extractor!!.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            muxer = MediaMuxer(descriptor.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer!!.addTrack(format)
            muxer!!.start()

            val maxInputSize = runCatching {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            }.getOrDefault(1024 * 1024).coerceIn(1024, 8 * 1024 * 1024)
            val buffer = ByteBuffer.allocate(maxInputSize)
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
                if (!extractor!!.advance()) break
            }

            if (written == 0) throw IllegalArgumentException("No audio samples were found in this time range.")
            muxer!!.stop()
        }

        val publishValues = ContentValues().apply {
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.IS_PENDING, 0)
        }
        val updated = context.contentResolver.update(outputUri, publishValues, null, null)
        if (updated <= 0) throw IllegalStateException("The clip was created but could not be published to MediaStore.")
        outputCommitted = true
        true to "Ringtone clip saved in Music/O Player."
    } catch (e: Exception) {
        false to (e.message ?: "Could not export this audio clip.")
    } finally {
        runCatching { muxer?.release() }
        runCatching { extractor?.release() }
        if (!outputCommitted) {
            outputUri?.let { uri -> runCatching { context.contentResolver.delete(uri, null, null) } }
        }
    }
}

private fun formatStudioTime(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.getDefault(), "%d:%02d", seconds / 60L, seconds % 60L)
}
