package com.vipplayer.ui.tools

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.vipplayer.ui.theme.*
import com.vipplayer.vip.VipPassState
import com.vipplayer.vip.Phase11Access
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@Composable
fun Phase11PartTwoScreen(vipPassState: VipPassState, onOpenVipPass: () -> Unit, onBack: () -> Unit) {
    if (!Phase11Access.isUnlocked(5, vipPassState)) {
        Column(Modifier.fillMaxSize().background(VipBlack).padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("PART 2 LOCKED", color = VipGold, style = MaterialTheme.typography.headlineSmall)
            Text("Tier 1 VIP Pass is required to use tools 5–6.", color = VipMuted)
            Button(onClick = onOpenVipPass) { Text("Unlock VIP Pass") }
            TextButton(onClick = onBack) { Text("Back") }
        }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val video = remember { ExoPlayer.Builder(context).build() }
    val videoB = remember { ExoPlayer.Builder(context).build() }
    val audio = remember { ExoPlayer.Builder(context).build() }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var audioUri by remember { mutableStateOf<Uri?>(null) }
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var lyrics by remember { mutableStateOf("") }
    var offset by remember { mutableFloatStateOf(0f) }
    var boost by remember { mutableStateOf(false) }
    var enhancer by remember { mutableStateOf<LoudnessEnhancer?>(null) }
    var voiceEqualizer by remember { mutableStateOf<Equalizer?>(null) }
    var pin by remember { mutableStateOf("") }
    var calcExpression by remember { mutableStateOf("") }
    var calculatorMode by remember { mutableStateOf(false) }
    var pinStatus by remember { mutableStateOf("Calculator ready.") }
    var unlocked by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf(Phase11VaultCrypto.listItems(context)) }
    var status by remember { mutableStateOf("Choose a tool.") }
    var busy by remember { mutableStateOf(false) }
    var dualSyncEnabled by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<File?>(null) }
    var pendingDubFile by remember { mutableStateOf<File?>(null) }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { videoUri = uri; video.setMediaItem(MediaItem.fromUri(uri)); video.prepare(); status = "Video loaded." }
    }
    val pickVideoB = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { videoB.setMediaItem(MediaItem.fromUri(uri)); videoB.prepare(); status = "Second video loaded." }
    }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { audioUri = uri; audio.setMediaItem(MediaItem.fromUri(uri)); audio.prepare(); status = "External audio loaded." }
    }
    val pickVault = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) { runCatching { Phase11VaultCrypto.encryptSelectedMedia(context, uri, uri.lastPathSegment ?: "private_media") } }
            result.fold({ items = Phase11VaultCrypto.listItems(context); status = "Encrypted media saved in vault." }, { status = "Vault error: " + (it.message ?: "unknown") })
            busy = false
        }
    }
    val saveDub = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { destination ->
        val source = pendingDubFile
        if (destination != null && source != null) {
            scope.launch {
                busy = true
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(destination, "w")?.use { output ->
                            source.inputStream().use { input -> input.copyTo(output) }
                        } ?: error("Could not open the selected save location.")
                    }
                }
                source.delete()
                pendingDubFile = null
                busy = false
                status = if (result.isSuccess) "Dubbed MP4 saved." else "Save failed: " + (result.exceptionOrNull()?.message ?: "unknown error")
            }
        } else {
            source?.delete()
            pendingDubFile = null
        }
    }
    LaunchedEffect(dualSyncEnabled) {
        while (dualSyncEnabled) {
            if (video.isPlaying && videoB.isPlaying) {
                val driftMs = video.currentPosition - videoB.currentPosition
                if (kotlin.math.abs(driftMs) > 180L) videoB.seekTo(video.currentPosition)
            }
            delay(500L)
        }
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { enhancer?.release() }; runCatching { voiceEqualizer?.release() }; video.volume = 1f; video.release(); videoB.release(); audio.release(); preview?.delete(); pendingDubFile?.delete() }
    }

    LazyColumn(Modifier.fillMaxSize().background(VipBlack), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("PHASE 11 • PART 2", color = VipGold, style = MaterialTheme.typography.labelLarge)
            Text("Tools 5–9", color = VipText, style = MaterialTheme.typography.headlineSmall)
            Button(onClick = onBack) { Text("Back to Phase 11") }
            OutlinedButton(onClick = onOpenVipPass) { Text("VIP Pass") }
        }
        item {
            Phase11ToolCard("05 • Calculator Disguise + Secure Vault", "Calculator-style PIN gate with AES-GCM encrypted local storage.") {
                if (!unlocked) {
                    Text("CALCULATOR", color = VipMuted, style = MaterialTheme.typography.labelSmall)
                    Text(if (calculatorMode) calcExpression + pin else pin.ifEmpty { "0" }, color = VipText, style = MaterialTheme.typography.headlineMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(listOf("7", "8", "9", "÷"), listOf("4", "5", "6", "×"), listOf("1", "2", "3", "−"), listOf("C", "0", "⌫", "=")).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                row.forEach { key ->
                                    OutlinedButton(onClick = {
                                        when (key) {
                                            "C" -> { pin = ""; calcExpression = ""; calculatorMode = false }
                                            "⌫" -> pin = pin.dropLast(1)
                                            "=" -> {
                                                if (calculatorMode) {
                                                    val expression = calcExpression + pin
                                                    val match = Regex("^(-?\\d+)([+−×÷])(-?\\d+)$").matchEntire(expression)
                                                    val a = match?.groupValues?.get(1)?.toLongOrNull()
                                                    val b = match?.groupValues?.get(3)?.toLongOrNull()
                                                    pin = if (a == null || b == null) "0" else when (match.groupValues[2]) {
                                                        "+" -> (a + b).toString()
                                                        "−" -> (a - b).toString()
                                                        "×" -> (a * b).toString()
                                                        "÷" -> if (b == 0L) "0" else (a.toDouble() / b).toString()
                                                        else -> "0"
                                                    }
                                                    calcExpression = ""; calculatorMode = false
                                                } else if (pin.length in 4..8) {
                                                    val result = verifyOrCreatePin(context, pin)
                                                    unlocked = result.first
                                                    pinStatus = if (result.first) "Ready" else "Try again"
                                                    pin = ""
                                                    if (unlocked) items = Phase11VaultCrypto.listItems(context)
                                                } else pinStatus = "Ready"
                                            }
                                            "+", "−", "×", "÷" -> if (pin.isNotEmpty() && !calculatorMode) { calcExpression = pin + key; pin = ""; calculatorMode = true }
                                            else -> if (key.all(Char::isDigit) && pin.length < 8) pin += key
                                        }
                                    }, modifier = Modifier.weight(1f)) { Text(key) }
                                }
                            }
                        }
                    }
                } else {
                    Text("Calculator unlocked • Vault secured with Android Keystore AES-GCM", color = VipCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !busy, onClick = { pickVault.launch(arrayOf("*/*")) }) { Text("Import private media") }
                        OutlinedButton(onClick = { unlocked = false }) { Text("Lock") }
                    }
                    if (items.isEmpty()) Text("No private files yet.", color = VipMuted)
                    items.forEach { entry ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.originalName, color = VipText)
                                Text("Encrypted • " + entry.encryptedBytes + " bytes", color = VipMuted)
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    val f = withContext(Dispatchers.IO) { runCatching { Phase11VaultCrypto.decryptToCache(context, entry.file) } }
                                    f.fold({ preview?.delete(); preview = it; video.setMediaItem(MediaItem.fromUri(Uri.fromFile(it))); video.prepare(); video.play(); status = "Temporary decrypted playback started." }, { status = "Decrypt failed: " + (it.message ?: "error") })
                                }
                            }) { Text("Play") }
                            TextButton(onClick = { runCatching { Phase11VaultCrypto.deleteItem(context, entry) }; items = Phase11VaultCrypto.listItems(context) }) { Text("Delete") }
                        }
                    }
                }
            }
        }
        item {
            Phase11ToolCard("06 • Shareable Lyrics Card PNG", "Generate a 1080×1350 PNG, save it to Pictures/OPlayer and share it.") {
                OutlinedTextField(title, { title = it }, label = { Text("Song title") }, singleLine = true)
                OutlinedTextField(artist, { artist = it }, label = { Text("Artist") }, singleLine = true)
                OutlinedTextField(lyrics, { lyrics = it.take(1200) }, label = { Text("Lyrics / text") }, minLines = 3)
                Button(enabled = title.isNotBlank() && lyrics.isNotBlank() && !busy, onClick = {
                    scope.launch {
                        busy = true
                        val result = withContext(Dispatchers.IO) { runCatching { Phase11MediaOperations.createLyricsCard(context, title, artist, lyrics) } }
                        result.fold({ file ->
                            val uri = copyPngToGallery(context, file); file.delete()
                            if (uri != null) {
                                val send = Intent(Intent.ACTION_SEND).apply { type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                                context.startActivity(Intent.createChooser(send, "Share lyrics card")); status = "PNG saved and share menu opened."
                            } else status = "Gallery save failed."
                        }, { status = "PNG error: " + (it.message ?: "unknown") })
                        busy = false
                    }
                }) { Text(if (busy) "Creating…" else "Create & Share PNG") }
            }
        }
        if (Phase11Access.isUnlocked(7, vipPassState)) {
        item {
            Phase11ToolCard("07 • External Audio Dubbing + Sync", "Play selected video and a separate audio file together with an adjustable audio start offset.") {
                Button(onClick = { pickVideo.launch(arrayOf("video/*")) }) { Text("Select video") }
                Button(onClick = { pickAudio.launch(arrayOf("audio/*")) }) { Text("Select external audio") }
                AndroidView(factory = { PlayerView(it).apply { player = video; useController = true } }, modifier = Modifier.fillMaxWidth().height(190.dp), update = { it.player = video })
                Text("Audio offset: " + offset.toInt() + " ms", color = VipText)
                Slider(value = offset, onValueChange = { offset = it }, valueRange = -5000f..5000f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = videoUri != null && audioUri != null, onClick = {
                        video.pause(); audio.pause(); video.seekTo(0); audio.seekTo(0)
                        video.volume = 0f
                        if (offset >= 0f) {
                            video.play()
                            scope.launch { delay(offset.toLong()); audio.play() }
                        } else {
                            audio.play()
                            scope.launch { delay((-offset).toLong()); video.play() }
                        }
                        status = "Dubbed preview started with the selected audio offset; original video audio is muted."
                    }) { Text("Play dubbed preview") }
                    OutlinedButton(onClick = { video.pause(); audio.pause(); video.volume = 1f }) { Text("Pause") }
                }
                Button(enabled = videoUri != null && audioUri != null && !busy, onClick = {
                    val sourceVideo = videoUri ?: return@Button
                    val sourceAudio = audioUri ?: return@Button
                    scope.launch {
                        busy = true
                        status = "Rendering replacement-audio MP4…"
                        val result = withContext(Dispatchers.IO) {
                            runCatching { Phase11MediaOperations.dubMp4(context, sourceVideo, sourceAudio, offset.toLong()) }
                        }
                        result.fold(
                            onSuccess = { file ->
                                pendingDubFile = file
                                status = "Dubbed MP4 rendered. Choose where to save it."
                                saveDub.launch("OPlayer_Dubbed.mp4")
                            },
                            onFailure = { status = "Dubbing export failed: " + (it.message ?: "unsupported media") }
                        )
                        busy = false
                    }
                }) { Text(if (busy) "Exporting…" else "Export dubbed MP4") }
                Text("Preview is for timing. Export remuxes the selected video with the replacement audio track; the source files stay unchanged.", color = VipMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        } else {
            item {
                Phase11ToolCard("07 • Locked", "This feature requires VIP Tier 2.") {
                    Text("Unlock Tier 2 to use this tool.", color = VipMuted)
                    Button(onClick = onOpenVipPass) { Text("Unlock VIP Pass") }
                }
            }
        }
        if (Phase11Access.isUnlocked(8, vipPassState)) {
        item {
            Phase11ToolCard("08 • Clear Dialogue Booster", "Android Equalizer emphasizes speech-presence frequencies and LoudnessEnhancer adds a modest level boost.") {
                Button(onClick = { pickVideo.launch(arrayOf("video/*")) }) { Text("Load video first") }
                AndroidView(factory = { PlayerView(it).apply { player = video; useController = true } }, modifier = Modifier.fillMaxWidth().height(190.dp), update = { it.player = video })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (boost) "Enhancer active" else "Enhancer off", color = VipText)
                    Switch(boost, { enabled ->
                        runCatching { enhancer?.release() }; enhancer = null
                        runCatching { voiceEqualizer?.release() }; voiceEqualizer = null
                        if (enabled && video.audioSessionId > 0) {
                            enhancer = runCatching { LoudnessEnhancer(video.audioSessionId).apply { setTargetGain(500); this.enabled = true } }.getOrNull()
                            voiceEqualizer = runCatching {
                                Equalizer(0, video.audioSessionId).apply {
                                    if (hasControl()) {
                                        for (band in 0 until numberOfBands.toInt()) {
                                            val frequency = getCenterFreq(band.toShort())
                                            if (frequency in 1_000_000..4_000_000) {
                                                val range = bandLevelRange
                                                setBandLevel(band.toShort(), minOf(range[1].toInt(), 300).toShort())
                                            }
                                        }
                                        this.enabled = true
                                    }
                                }
                            }.getOrNull()
                            boost = enhancer != null || voiceEqualizer != null
                            status = if (boost) "Speech-presence EQ and playback level boost enabled." else "Audio effects unavailable on this device."
                        } else { boost = false; if (enabled) status = "Load a video before enabling the booster." }
                    })
                }
                Text("Enhancement is device-dependent and does not isolate speech from music.", color = VipMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        } else {
            item {
                Phase11ToolCard("08 • Locked", "This feature requires VIP Tier 2.") {
                    Text("Unlock Tier 2 to use this tool.", color = VipMuted)
                    Button(onClick = onOpenVipPass) { Text("Unlock VIP Pass") }
                }
            }
        }
        if (Phase11Access.isUnlocked(9, vipPassState)) {
        item {
            Phase11ToolCard("09 • Dual Video Split-Screen Player", "Load two videos and control both players together for side-by-side comparison.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pickVideo.launch(arrayOf("video/*")) }) { Text("Load A") }
                    Button(onClick = { pickVideoB.launch(arrayOf("video/*")) }) { Text("Load B") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AndroidView(factory = { PlayerView(it).apply { player = video; useController = true } }, modifier = Modifier.weight(1f).height(160.dp), update = { it.player = video })
                    AndroidView(factory = { PlayerView(it).apply { player = videoB; useController = true } }, modifier = Modifier.weight(1f).height(160.dp), update = { it.player = videoB })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = videoUri != null && videoB.mediaItemCount > 0, onClick = { videoB.seekTo(video.currentPosition); video.play(); videoB.play(); dualSyncEnabled = true; status = "Both players started with drift correction." }) { Text("Play both") }
                    OutlinedButton(onClick = { dualSyncEnabled = false; video.pause(); videoB.pause() }) { Text("Pause both") }
                    OutlinedButton(onClick = { dualSyncEnabled = false; video.pause(); videoB.pause(); video.seekTo(0); videoB.seekTo(0) }) { Text("Reset") }
                }
            }
        }
        } else {
            item {
                Phase11ToolCard("09 • Locked", "This feature requires VIP Tier 2.") {
                    Text("Unlock Tier 2 to use this tool.", color = VipMuted)
                    Button(onClick = onOpenVipPass) { Text("Unlock VIP Pass") }
                }
            }
        }
        item { Text(status, color = VipCyan) }
    }
}

@Composable
private fun Phase11ToolCard(title: String, description: String, body: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VipSurface), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = VipGold, style = MaterialTheme.typography.titleMedium)
            Text(description, color = VipMuted, style = MaterialTheme.typography.bodySmall)
            body()
        }
    }
}

private fun verifyOrCreatePin(context: Context, pin: String): Pair<Boolean, String> {
    val prefs = context.getSharedPreferences("p11_pin", Context.MODE_PRIVATE)
    val storedSalt = prefs.getString("salt", null)
    val salt = if (storedSalt == null) ByteArray(16).also { SecureRandom().nextBytes(it) } else
        ByteArray(storedSalt.length / 2) { index -> storedSalt.substring(index * 2, index * 2 + 2).toInt(16).toByte() }
    val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
    val derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    spec.clearPassword()
    val actual = derived.joinToString("") { "%02x".format(it) }
    if (storedSalt == null) {
        val encodedSalt = salt.joinToString("") { "%02x".format(it) }
        val saved = prefs.edit().putString("salt", encodedSalt).putString("hash", actual).commit()
        return saved to if (saved) "Ready" else "Could not save"
    }
    val expected = prefs.getString("hash", "").orEmpty()
    val valid = MessageDigest.isEqual(expected.toByteArray(), actual.toByteArray())
    return valid to if (valid) "Ready" else "Try again"
}

private fun copyPngToGallery(context: Context, file: File): Uri? = runCatching {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "OPlayer_Lyrics_" + System.currentTimeMillis() + ".png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/OPlayer")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    try {
        context.contentResolver.openOutputStream(uri, "w")?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: error("Gallery stream unavailable")
        uri
    } catch (t: Throwable) { context.contentResolver.delete(uri, null, null); throw t }
}.getOrNull()
