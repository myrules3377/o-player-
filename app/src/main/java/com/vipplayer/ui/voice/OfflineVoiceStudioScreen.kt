package com.vipplayer.ui.voice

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
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OfflineVoiceStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(offlineVoicePresets.first()) }
    var sourceName by remember { mutableStateOf<String?>(null) }
    var sourceBytes by remember { mutableStateOf<ByteArray?>(null) }
    var processedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Choose a WAV recording to begin. Processing stays on this device.") }

    val openAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Could not open the selected audio.")
                }
                require(bytes.size <= 80 * 1024 * 1024) { "Please choose a WAV file smaller than 80 MB." }
                sourceBytes = bytes
                sourceName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: uri.lastPathSegment ?: "Selected audio"
                processedBytes = null
                status = "Audio loaded. Select a voice style and tap Process offline."
            } catch (failure: Exception) {
                sourceBytes = null
                status = failure.message ?: "Could not read this audio file."
            } finally { busy = false }
        }
    }
    val saveAudio = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        val data = processedBytes
        if (uri != null && data != null) scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "w")?.use { it.write(data) }
                        ?: error("Could not save the processed file.")
                }
                status = "Saved successfully. Your original recording was not changed."
            } catch (failure: Exception) {
                status = failure.message ?: "Save failed."
            } finally { busy = false }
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
                Text("YOUR AUDIO", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text(sourceName ?: "No audio selected", color = VipText, fontSize = 13.sp)
                Button(onClick = { openAudio.launch(arrayOf("audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave", "application/octet-stream")) }, enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Text("  Choose WAV audio")
                }
                Text("Input: uncompressed PCM 16-bit WAV (mono or stereo).", color = VipMuted, fontSize = 10.sp)
            }
        }
        Text("CHOOSE YOUR VOICE STYLE", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 10.dp, bottom = 7.dp))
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
                    Button(
                        onClick = {
                            val bytes = sourceBytes ?: return@Button
                            busy = true
                            processedBytes = null
                            status = "Applying ${selected.name} locally…"
                            scope.launch {
                                try {
                                    processedBytes = withContext(Dispatchers.Default) { OfflineVoiceProcessor.processWav(bytes, selected) }
                                    status = "Done. Save the result as a new WAV file."
                                } catch (failure: Exception) {
                                    status = failure.message ?: "This WAV file could not be processed."
                                } finally { busy = false }
                            }
                        },
                        enabled = sourceBytes != null && !busy,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)
                    ) { Text("Process offline") }
                    Button(
                        onClick = { saveAudio.launch("OPlayer-${selected.name.replace(" ", "-")}.wav") },
                        enabled = processedBytes != null && !busy,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = VipCyan, contentColor = VipBlack)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Text(" Save")
                    }
                }
            }
        }
        Text("Offline DSP effects only, not AI voice cloning or text-to-speech. Pitch and speed change together; original audio stays untouched.", color = VipMuted, fontSize = 9.sp, modifier = Modifier.padding(bottom = 8.dp))
    }
}
