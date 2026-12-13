package com.vipplayer.ui.tools

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Rational
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.vipplayer.ui.theme.*
import com.vipplayer.vip.VipPassState
import com.vipplayer.vip.Phase11Access
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class PartOneEntry(val uri: Uri, val name: String, val mime: String)

@Composable
fun Phase11PartOneScreen(
    vipPassState: VipPassState,
    onOpenVipPass: () -> Unit,
    onBack: () -> Unit
) {
    if (!Phase11Access.isUnlocked(1, vipPassState)) {
        Column(Modifier.fillMaxSize().background(VipBlack).padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("PART 1 LOCKED", color = VipGold, style = MaterialTheme.typography.headlineSmall)
            Text("Tier 1 VIP Pass is required to use tools 1–4.", color = VipMuted)
            Button(onClick = onOpenVipPass) { Text("Unlock VIP Pass") }
            TextButton(onClick = onBack) { Text("Back") }
        }
        return
    }
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val exoPlayer = remember { ExoPlayer.Builder(context).build() }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var sourceMime by remember { mutableStateOf("") }
    var folderEntries by remember { mutableStateOf<List<PartOneEntry>>(emptyList()) }
    var status by remember { mutableStateOf("Select a video or folder to begin.") }
    var spatialEnabled by remember { mutableStateOf(false) }
    var virtualizer by remember { mutableStateOf<Virtualizer?>(null) }
    var startText by remember { mutableStateOf("0") }
    var endText by remember { mutableStateOf("30") }
    var pendingClip by remember { mutableStateOf<File?>(null) }
    var pendingGif by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf(false) }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            sourceUri = uri
            sourceMime = "video/*"
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            status = "Media loaded and playback started."
        }
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch {
                busy = true
                folderEntries = withContext(Dispatchers.IO) { listFolderMedia(context, uri) }
                busy = false
                status = "Found " + folderEntries.size + " media files in the selected folder."
            }
        }
    }
    val saveClip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { destination ->
        val file = pendingClip
        if (destination != null && file != null) {
            scope.launch {
                busy = true
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val output = context.contentResolver.openOutputStream(destination, "w") ?: error("Cannot open destination.")
                        output.use { out -> file.inputStream().use { input -> input.copyTo(out) } }
                    }
                }
                file.delete()
                pendingClip = null
                busy = false
                status = if (result.isSuccess) "MP4 clip saved successfully." else "Save failed: " + (result.exceptionOrNull()?.message ?: "unknown error")
            }
        } else {
            file?.delete()
            pendingClip = null
        }
    }

    val saveGif = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/gif")) { destination ->
        val file = pendingGif
        if (destination != null && file != null) {
            scope.launch {
                busy = true
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val output = context.contentResolver.openOutputStream(destination, "w") ?: error("Cannot open destination.")
                        output.use { out -> file.inputStream().use { input -> input.copyTo(out) } }
                    }
                }
                file.delete(); pendingGif = null; busy = false
                status = if (result.isSuccess) "Animated GIF saved successfully." else "GIF save failed: " + (result.exceptionOrNull()?.message ?: "unknown error")
            }
        } else { file?.delete(); pendingGif = null }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            runCatching { virtualizer?.release() }
            exoPlayer.release()
        }
    }
    LaunchedEffect(exoPlayer.audioSessionId, spatialEnabled) {
        runCatching { virtualizer?.release() }
        virtualizer = null
        if (spatialEnabled && exoPlayer.audioSessionId > 0) {
            virtualizer = runCatching {
                Virtualizer(0, exoPlayer.audioSessionId).apply {
                    if (hasControl()) {
                        if (strengthSupported) setStrength(600)
                        enabled = true
                    }
                }
            }.getOrNull()
            if (virtualizer == null) {
                spatialEnabled = false
                status = "This device does not support the stereo virtualizer effect."
            } else {
                status = "Stereo spatial-width effect enabled (not true multi-speaker surround)."
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(VipBlack),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("PHASE 11 • PART 1", color = VipGold, style = MaterialTheme.typography.labelLarge)
            Text("Tools 1–4", color = VipText, style = MaterialTheme.typography.headlineSmall)
            Text("Four features in this first delivery.", color = VipMuted)
            Button(onClick = onBack) { Text("Back to Phase 11") }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VipSurface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("01  Floating Popup Video", color = VipGold, style = MaterialTheme.typography.titleMedium)
                    Text("Choose and play a video, then move playback into Android Picture-in-Picture.", color = VipMuted)
                    Button(onClick = { pickVideo.launch(arrayOf("video/*")) }) { Text("Choose video") }
                    if (sourceUri != null) {
                        AndroidView(
                            modifier = Modifier.fillMaxWidth().height(205.dp),
                            factory = { PlayerView(it).apply { player = exoPlayer; useController = true } },
                            update = { it.player = exoPlayer }
                        )
                        Button(onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                runCatching {
                                    activity.enterPictureInPictureMode(
                                        PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                                    )
                                }.onFailure { status = "PiP could not start: " + (it.message ?: "unsupported") }
                            } else status = "Picture-in-Picture requires Android 8.0 or newer."
                        }) { Text("Open floating window") }
                    }
                    Text("Android controls the PiP window's movement and size.", color = VipMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VipSurface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("02  8D Audio", color = VipGold, style = MaterialTheme.typography.titleMedium)
                    Text("Uses the device's supported stereo virtualizer on the active O Player audio session.", color = VipMuted)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (spatialEnabled) "Effect active" else "Effect off", color = VipText)
                        Switch(checked = spatialEnabled, onCheckedChange = {
                            if (it && exoPlayer.audioSessionId <= 0) status = "Load media first, then enable the effect."
                            else spatialEnabled = it
                        })
                    }
                    Text("Effect availability and sound vary by device and headphones.", color = VipMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VipSurface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("03  Status & Saved Media", color = VipGold, style = MaterialTheme.typography.titleMedium)
                    Text("Browse a folder you explicitly select. No unrestricted folder access is requested.", color = VipMuted)
                    Button(onClick = { pickFolder.launch(null) }) { Text("Choose saved-media folder") }
                    if (folderEntries.isEmpty()) Text("No media listed yet.", color = VipMuted)
                }
            }
        }
        items(folderEntries.size) { index ->
            val entry = folderEntries[index]
            Card(
                modifier = Modifier.fillMaxWidth().clickable {
                    sourceUri = entry.uri
                    sourceMime = entry.mime
                    exoPlayer.setMediaItem(MediaItem.fromUri(entry.uri))
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                    status = "Playing: " + entry.name
                },
                colors = CardDefaults.cardColors(containerColor = VipSurfaceRaised)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(entry.name, color = VipText)
                    Text(entry.mime + " • Tap to play", color = VipMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VipSurface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("04  30-second Status Cutter", color = VipGold, style = MaterialTheme.typography.titleMedium)
                    Text("Export a selected 1–30 second section as MP4 or animated GIF (5 fps, 480px wide).", color = VipMuted)
                    Button(onClick = { pickVideo.launch(arrayOf("video/*")) }) { Text("Select source video") }
                    OutlinedTextField(value = startText, onValueChange = { startText = it.filter(Char::isDigit).take(6) }, label = { Text("Start (seconds)") }, singleLine = true)
                    OutlinedTextField(value = endText, onValueChange = { endText = it.filter(Char::isDigit).take(6) }, label = { Text("End (seconds)") }, singleLine = true)
                    Button(enabled = sourceUri != null && sourceMime.startsWith("video/") && !busy, onClick = {
                        val uri = sourceUri ?: return@Button
                        val start = startText.toLongOrNull() ?: 0L
                        val end = endText.toLongOrNull() ?: 0L
                        if (end <= start || end - start > 30L) {
                            status = "Select a valid clip range of 1–30 seconds."
                        } else {
                            scope.launch {
                                busy = true
                                val result = withContext(Dispatchers.IO) {
                                    runCatching { Phase11MediaOperations.cutMp4(context, uri, start * 1000L, end * 1000L).file }
                                }
                                busy = false
                                result.fold(
                                    onSuccess = { file -> pendingClip = file; saveClip.launch("OPlayer_Status_Clip.mp4") },
                                    onFailure = { status = "Clip export failed: " + (it.message ?: "unsupported media") }
                                )
                            }
                        }
                    }) { Text(if (busy) "Working…" else "Export MP4 clip") }
                    Button(enabled = sourceUri != null && sourceMime.startsWith("video/") && !busy, onClick = {
                        val uri = sourceUri ?: return@Button
                        val start = startText.toLongOrNull() ?: 0L
                        val end = endText.toLongOrNull() ?: 0L
                        if (end <= start || end - start > 30L) status = "Select a valid 1–30 second range."
                        else scope.launch {
                            busy = true
                            val result = withContext(Dispatchers.IO) {
                                runCatching { Phase11GifExporter.export(context, uri, start * 1000L, end * 1000L) }
                            }
                            busy = false
                            result.fold(
                                onSuccess = { file -> pendingGif = file; saveGif.launch("OPlayer_Status.gif") },
                                onFailure = { status = "GIF export failed: " + (it.message ?: "unsupported video") }
                            )
                        }
                    }) { Text(if (busy) "Creating GIF…" else "Export animated GIF") }
                }
            }
        }
        item {
            Text(status, color = VipCyan, style = MaterialTheme.typography.bodyMedium)
            if (vipPassState.expiresAtMillis <= System.currentTimeMillis() || vipPassState.tier < 1) {
                Button(onClick = onOpenVipPass) { Text("Unlock VIP Pass") }
            }
        }
    }
}

private fun listFolderMedia(context: Context, treeUri: Uri): List<PartOneEntry> {
    val id = DocumentsContract.getTreeDocumentId(treeUri)
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, id)
    val projection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE
    )
    val result = mutableListOf<PartOneEntry>()
    context.contentResolver.query(children, projection, null, null, null)?.use { cursor ->
        val idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        while (cursor.moveToNext()) {
            val documentId = cursor.getString(idIndex)
            val name = cursor.getString(nameIndex).orEmpty()
            val mime = cursor.getString(mimeIndex).orEmpty()
            if (mime.startsWith("video/") || mime.startsWith("audio/") || mime.startsWith("image/")) {
                result += PartOneEntry(DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId), name, mime)
            }
        }
    }
    return result.sortedBy { it.name.lowercase(Locale.ROOT) }
}
