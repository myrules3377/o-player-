package com.vipplayer.ui.tools

import android.Manifest
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.vipplayer.ui.characters.CharacterPreset
import com.vipplayer.ui.characters.characterPresets
import com.vipplayer.ui.voice.OfflineVoicePreset
import com.vipplayer.ui.voice.OfflineVoiceProcessor
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun CreatorVoiceRecorder() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(characterPresets.first()) }
    var menuOpen by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Choose a character, then record your own voice.") }
    var converted by remember { mutableStateOf<ByteArray?>(null) }
    var recorder by remember { mutableStateOf<AudioRecord?>(null) }
    val stopFlag = remember { AtomicBoolean(false) }
    DisposableEffect(Unit) {
        onDispose {
            stopFlag.set(true)
            recorder?.let { audio -> runCatching { audio.stop() }; runCatching { audio.release() } }
            recorder = null
        }
    }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri -> if (uri != null) { runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(converted ?: error("No converted audio")) } ?: error("Output unavailable") }.onSuccess { status = "Converted voice saved locally." }.onFailure { status = "Save failed: ${it.message}" } } }
    fun beginRecording() {
        if (recording) return
        val rate = 44100
        val minBuffer = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) { status = "This device does not support the requested microphone format."; return }
        val audio = runCatching { AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuffer, 8192)) }.getOrNull()
        if (audio == null || audio.state != AudioRecord.STATE_INITIALIZED) { audio?.release(); status = "Microphone could not be initialized."; return }
        recorder = audio; stopFlag.set(false); converted = null
        runCatching { audio.startRecording() }.onFailure { audio.release(); recorder = null; status = "Recording could not start: ${it.message}"; return }
        recording = true; status = "Recording locally… tap Stop when finished (maximum 60 seconds)."
        scope.launch {
            val pcm = withContext(Dispatchers.IO) {
                val output = ByteArrayOutputStream()
                val chunk = ByteArray(maxOf(minBuffer, 8192))
                var total = 0
                while (!stopFlag.get() && total < rate * 2 * 60) {
                    val count = audio.read(chunk, 0, chunk.size)
                    if (count > 0) { output.write(chunk, 0, count); total += count } else if (count < 0) break
                }
                runCatching { audio.stop() }; audio.release(); output.toByteArray()
            }
            recorder = null; recording = false
            if (pcm.size < rate / 2) { status = "Recording was too short. Try recording for at least one second."; return@launch }
            status = "Converting offline with ${selected.name}…"
            val preset = OfflineVoicePreset(selected.id, selected.name, selected.description, selected.pitch, selected.speed, selected.tone)
            val wav = pcmToWav(pcm, rate)
            val result = withContext(Dispatchers.Default) { runCatching { OfflineVoiceProcessor.processWav(wav, preset) } }
            result.onSuccess { converted = it; status = "Voice converted offline. Save the WAV when ready." }.onFailure { status = "Conversion failed: ${it.message}" }
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) beginRecording() else status = "Microphone permission was not granted." }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("VOICE RECORD & CONVERT", color = MaterialTheme.colorScheme.primary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 12.sp)
            Text("Record your own voice on this device and apply the selected offline character effect. No upload or voice cloning.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box { OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth(), enabled = !recording) { Text("Character: ${selected.name}") }; DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) { characterPresets.forEach { preset -> DropdownMenuItem(text = { Text("${preset.avatar} ${preset.name}") }, onClick = { selected = preset; menuOpen = false }) } } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { if (recording) { stopFlag.set(true) } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) beginRecording() else micPermission.launch(Manifest.permission.RECORD_AUDIO) }, modifier = Modifier.weight(1f)) { Text(if (recording) "Stop & Convert" else "Voice Record and Convert") }
                OutlinedButton(onClick = { converted?.let { saveFile.launch("OPlayer_${selected.name.replace(' ', '_')}.wav") } }, enabled = converted != null && !recording) { Text("Save WAV") }
            }
            Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
    }
}

private fun pcmToWav(pcm: ByteArray, sampleRate: Int): ByteArray {
    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
    header.put("RIFF".toByteArray(Charsets.US_ASCII)); header.putInt(36 + pcm.size); header.put("WAVE".toByteArray(Charsets.US_ASCII))
    header.put("fmt ".toByteArray(Charsets.US_ASCII)); header.putInt(16); header.putShort(1); header.putShort(1)
    header.putInt(sampleRate); header.putInt(sampleRate * 2); header.putShort(2); header.putShort(16)
    header.put("data".toByteArray(Charsets.US_ASCII)); header.putInt(pcm.size)
    return header.array() + pcm
}