package com.vipplayer.ui.storage

import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.core.content.ContextCompat
import androidx.activity.result.ActivityResultLauncher
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.language.appText
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.max

private data class VolumeInfo(val name: String, val totalBytes: Long, val freeBytes: Long, val mounted: Boolean)

private data class StoredMedia(
    val uri: Uri,
    val name: String,
    val mime: String,
    val size: Long,
    val durationMs: Long,
    val modified: Long
)

@Composable
fun StorageToolsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var media by remember { mutableStateOf<List<StoredMedia>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var scanMessage by remember { mutableStateOf("Scan your on-device audio and video files.") }
    var selectedForDelete by remember { mutableStateOf<StoredMedia?>(null) }
    var deleteMessage by remember { mutableStateOf("") }
    var cacheBytes by remember { mutableStateOf(context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }) }
    var removableVolumes by remember { mutableStateOf<List<VolumeInfo>>(emptyList()) }

    fun refreshScan() {
        scope.launch {
            scanning = true
            scanMessage = "Scanning local media…"
            val scanResult = withContext(Dispatchers.IO) { runCatching { scanStoredMedia(context) } }
            media = scanResult.getOrDefault(emptyList())
            scanMessage = scanResult.fold(
                onSuccess = { "Scan complete • ${it.size} audio/video files" },
                onFailure = { "Media scan unavailable. Check audio/video access and try again." }
            )
            cacheBytes = withContext(Dispatchers.IO) {
                context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            }
            removableVolumes = withContext(Dispatchers.IO) { scanRemovableVolumes(context) }
            scanning = false
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            deleteMessage = "Selected media item deleted."
            refreshScan()
        } else {
            deleteMessage = "Deletion was cancelled. Your file was not changed."
        }
    }

    LaunchedEffect(Unit) { refreshScan() }

    val totalBytes = media.sumOf { it.size }
    val videoItems = media.filter { it.mime.startsWith("video/") }
    val audioItems = media.filter { it.mime.startsWith("audio/") }
    val duplicateGroups = media.filter { it.size > 0L }
        .groupBy { it.size to it.durationMs }
        .values.filter { it.size > 1 }
    val candidates = duplicateGroups.flatten().toSet()
    val deviceStats = remember {
        runCatching {
            val stats = StatFs(Environment.getDataDirectory().path)
            stats.availableBytes to stats.totalBytes
        }.getOrNull()
    }

    Column(Modifier.fillMaxSize().background(VipBlack).padding(horizontal = 18.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(appText("SMART STORAGE"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(appText("Offline utilities"), color = VipText, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text(appText("Private on-device scan • No upload"), color = VipMuted, fontSize = 12.sp)
            }
            IconButton(onClick = { if (!scanning) refreshScan() }, enabled = !scanning) {
                Icon(Icons.Default.Refresh, contentDescription = "Rescan storage", tint = VipCyan)
            }
        }
        Spacer(Modifier.height(14.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryCard("MEDIA SIZE", formatBytes(totalBytes), Modifier.weight(1f), Icons.Default.Storage)
                    SummaryCard("VIDEO / AUDIO", "${videoItems.size} / ${audioItems.size}", Modifier.weight(1f), Icons.Default.CleaningServices)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = VipGold)
                            Text(appText("MEMORY CARD"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                        }
                        if (removableVolumes.isEmpty()) {
                            Text(appText("No removable memory card detected."), color = VipMuted, fontSize = 12.sp)
                        } else {
                            removableVolumes.forEach { volume ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(volume.name, color = VipText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(if (volume.mounted) appText("Mounted") else appText("Not mounted"), color = if (volume.mounted) VipCyan else VipMuted, fontSize = 10.sp)
                                    Text(appText("Total") + ": " + formatBytes(volume.totalBytes), color = VipMuted, fontSize = 11.sp)
                                    Text(appText("Used") + ": " + formatBytes((volume.totalBytes - volume.freeBytes).coerceAtLeast(0L)), color = VipMuted, fontSize = 11.sp)
                                    Text(appText("Free") + ": " + formatBytes(volume.freeBytes), color = VipGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(appText("Card information is read-only. O Player will not format or modify your memory card."), color = VipMuted, fontSize = 10.sp)
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(appText("DEVICE STORAGE"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        if (deviceStats != null) {
                            Text(appText("${formatBytes(deviceStats.first)} available"), color = VipText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text(appText("of ${formatBytes(deviceStats.second)} data-partition capacity"), color = VipMuted, fontSize = 11.sp)
                        } else Text(appText("Storage statistics unavailable on this device."), color = VipMuted, fontSize = 12.sp)
                        Text(appText("Media total is calculated from indexed audio and video files; system storage figures may include other app and system data."), color = VipMuted, fontSize = 10.sp)
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CleaningServices, contentDescription = null, tint = VipCyan)
                            Text(appText("APP CACHE"), color = VipText, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                        }
                        Text(formatBytes(cacheBytes), color = VipGold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(appText("Temporary files created by O Player only. Clearing this cache does not delete your music or videos."), color = VipMuted, fontSize = 11.sp)
                        Button(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    context.cacheDir.listFiles()?.forEach { file ->
                                        runCatching { if (file.isDirectory) file.deleteRecursively() else file.delete() }
                                    }
                                }
                                cacheBytes = 0L
                            }
                        }, enabled = cacheBytes > 0L) { Text(appText("Clear O Player cache")) }
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = VipGold)
                            Column(Modifier.padding(start = 10.dp)) {
                                Text(appText("POSSIBLE DUPLICATES"), color = VipText, fontWeight = FontWeight.Bold)
                                Text(appText("${duplicateGroups.size} matching size + duration groups"), color = VipMuted, fontSize = 12.sp)
                            }
                        }
                        Text(appText("These are candidates only. Matching size and duration do not prove that two files have identical contents."), color = VipMuted, fontSize = 11.sp)
                    }
                }
            }
            item {
                Text(if (scanning) "Scanning…" else scanMessage, color = VipCyan, fontSize = 12.sp)
                if (deleteMessage.isNotBlank()) Text(deleteMessage, color = VipMuted, fontSize = 11.sp)
            }
            items(media.sortedByDescending { it.size }, key = { it.uri.toString() }) { item ->
                MediaStorageRow(item, isCandidate = item in candidates, onDelete = {
                    if (Build.VERSION.SDK_INT >= 30) selectedForDelete = item
                    else deleteMessage = "System-approved media deletion is available here on Android 11 and newer."
                })
            }
        }
    }

    if (selectedForDelete != null) {
        val item = selectedForDelete!!
        AlertDialog(
            onDismissRequest = { selectedForDelete = null },
            title = { Text(appText("Delete this media file?")) },
            text = { Text(appText("Android will ask for your approval before deleting “${item.name}”. This cannot be undone.")) },
            confirmButton = {
                TextButton(onClick = {
                    selectedForDelete = null
                    if (Build.VERSION.SDK_INT >= 30) {
                        runCatching {
                            val request = MediaStore.createDeleteRequest(context.contentResolver, listOf(item.uri))
                            deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                        }.onFailure { deleteMessage = it.message ?: "Could not request deletion." }
                    }
                }) { Text(appText("Continue")) }
            },
            dismissButton = { TextButton(onClick = { selectedForDelete = null }) { Text(appText("Cancel")) } }
        )
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    GlassCard(modifier.height(112.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = VipCyan, modifier = Modifier.size(16.dp))
                Text(label, color = VipMuted, fontSize = 9.sp, letterSpacing = 0.35.sp, maxLines = 2, lineHeight = 11.sp)
            }
            Text(value, color = VipText, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun MediaStorageRow(item: StoredMedia, isCandidate: Boolean, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF14141B))
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, color = VipText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Text(appText("${formatBytes(item.size)} • ${if (item.durationMs > 0) formatDuration(item.durationMs) else ")—"}", color = VipMuted, fontSize = 11.sp)
                if (isCandidate) Text(appText("Possible duplicate"), color = VipGold, fontSize = 10.sp)
            }
            if (Build.VERSION.SDK_INT >= 30) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Request delete", tint = VipMuted)
                }
            }
        }
    }
}

private fun scanRemovableVolumes(context: android.content.Context): List<VolumeInfo> {
    return context.getExternalFilesDirs(null).mapIndexedNotNull { index, directory ->
        directory ?: return@mapIndexedNotNull null
        val removable = index > 0 || runCatching { Environment.isExternalStorageRemovable(directory) }.getOrDefault(false)
        if (!removable) return@mapIndexedNotNull null
        runCatching {
            val stats = StatFs(directory.absolutePath)
            val total = stats.totalBytes
            val free = stats.availableBytes
            val volumeRoot = directory.absolutePath.substringBefore("/Android/")
            VolumeInfo(
                name = if (volumeRoot.isBlank()) "Memory card" else volumeRoot.substringAfterLast('/').let { "SD card • $it" },
                totalBytes = total,
                freeBytes = free,
                mounted = Environment.getExternalStorageState(directory) == Environment.MEDIA_MOUNTED
            )
        }.getOrNull()
    }
}

private fun scanStoredMedia(context: android.content.Context): List<StoredMedia> {
    val collection = MediaStore.Files.getContentUri("external")
    val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.MIME_TYPE,
        MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.DATE_MODIFIED,
        MediaStore.Video.VideoColumns.DURATION,
        MediaStore.Files.FileColumns.MEDIA_TYPE
    )
    val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
    val selectionArgs = arrayOf(
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
        MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO.toString()
    )
    val result = mutableListOf<StoredMedia>()
    context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
        val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
        val durationCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            result += StoredMedia(
                uri = ContentUris.withAppendedId(collection, id),
                name = cursor.getString(nameCol) ?: "Unknown media",
                mime = cursor.getString(mimeCol) ?: "application/octet-stream",
                size = max(0L, cursor.getLong(sizeCol)),
                durationMs = if (durationCol >= 0 && !cursor.isNull(durationCol)) cursor.getLong(durationCol) else 0L,
                modified = cursor.getLong(dateCol)
            )
        }
    }
    return result
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "${bytes} B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = -1
    do { value /= 1024.0; unit++ } while (value >= 1024.0 && unit < units.lastIndex)
    return String.format(Locale.getDefault(), "%.1f %s", value, units[unit])
}

private fun formatDuration(ms: Long): String {
    val seconds = ms / 1000L
    return String.format(Locale.getDefault(), "%d:%02d", seconds / 60L, seconds % 60L)
}
