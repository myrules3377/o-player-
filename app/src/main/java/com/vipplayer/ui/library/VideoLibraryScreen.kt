package com.vipplayer.ui.library

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.content.Context
import android.content.ContextWrapper
import android.app.Activity
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material3.FilterChip
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.components.VipGoldButton
import com.vipplayer.ui.language.appText
import com.vipplayer.ui.language.translateAppText
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private data class VideoEntry(
    val id: Long,
    val name: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAdded: Long,
    val folderName: String,
    val folderId: String
) {
    val contentUri get() = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
}

private data class FolderEntry(val id: String, val name: String, val videos: List<VideoEntry>)

private enum class VideoFilter { ALL, RECENT, LONG }
private enum class VideoSort { NEWEST, NAME, SIZE }

@Composable
fun VideoLibraryScreen(showFoldersFirst: Boolean = false, initialSearchQuery: String = "", languageCode: String = "en", onVideoSelected: (List<Pair<String, String>>, Int) -> Unit = { _, _ -> }) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var videos by remember { mutableStateOf<List<VideoEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshVersion by remember { mutableIntStateOf(0) }
    var hasPermission by remember { mutableStateOf(hasVideoPermission(context)) }
    var filter by remember { mutableStateOf(VideoFilter.ALL) }
    var searchQuery by remember(initialSearchQuery) { mutableStateOf(initialSearchQuery) }
    var sort by remember { mutableStateOf(VideoSort.NEWEST) }
    var selectedFolder by remember { mutableStateOf<FolderEntry?>(null) }
    var showFolders by remember { mutableStateOf(showFoldersFirst) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var actionVideo by remember { mutableStateOf<VideoEntry?>(null) }
    var infoVideo by remember { mutableStateOf<VideoEntry?>(null) }
    var renameVideo by remember { mutableStateOf<VideoEntry?>(null) }
    var deleteVideo by remember { mutableStateOf<VideoEntry?>(null) }
    var pendingDeleteVideo by remember { mutableStateOf<VideoEntry?>(null) }
    var pendingRenameVideo by remember { mutableStateOf<VideoEntry?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var actionMessage by remember { mutableStateOf("") }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val target = pendingDeleteVideo
        if (result.resultCode == Activity.RESULT_OK && target != null) {
            videos = runCatching { loadVideos(context) }.getOrDefault(videos.filterNot { it.id == target.id })
            actionMessage = translateAppText("Video deleted successfully.", languageCode)
        } else if (result.resultCode != Activity.RESULT_OK) {
            actionMessage = translateAppText("Deletion cancelled. Your video was not changed.", languageCode)
        }
        deleteVideo = null
        pendingDeleteVideo = null
    }
    val renameLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val target = pendingRenameVideo
        if (result.resultCode == Activity.RESULT_OK && target != null) {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, renameValue.trim()) }
            val changed = runCatching { context.contentResolver.update(target.contentUri, values, null, null) }.getOrDefault(0)
            videos = runCatching { loadVideos(context) }.getOrDefault(videos)
            actionMessage = if (changed > 0) translateAppText("Video renamed successfully.", languageCode) else translateAppText("Rename could not be completed.", languageCode)
        } else if (result.resultCode != Activity.RESULT_OK) {
            actionMessage = translateAppText("Rename cancelled. Your video was not changed.", languageCode)
        }
        renameVideo = null
        pendingRenameVideo = null
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = runCatching { hasVideoPermission(context) }.getOrDefault(false)
                if (hasPermission) permissionMessage = null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasPermission, refreshVersion) {
        if (hasPermission) {
            loading = true
            val scan = runCatching { withContext(Dispatchers.IO) { loadVideos(context) } }
            videos = scan.getOrDefault(emptyList())
            loadError = scan.exceptionOrNull()?.let { "Could not scan videos: ${it.javaClass.simpleName}" }
            loading = false
        } else {
            loading = false
        }
    }

    val folders = remember(videos) {
        videos.groupBy { it.folderId }.map { entry ->
            FolderEntry(entry.key, entry.value.firstOrNull()?.folderName ?: "Unknown folder", entry.value)
        }.sortedBy { it.name.lowercase() }
    }
    val source = selectedFolder?.videos ?: videos
    val filtered = source.filter { video ->
        (searchQuery.isBlank() || video.name.contains(searchQuery.trim(), ignoreCase = true)) && when (filter) {
            VideoFilter.ALL -> true
            VideoFilter.RECENT -> video.dateAdded >= System.currentTimeMillis() / 1000L - 30L * 24L * 60L * 60L
            VideoFilter.LONG -> video.durationMs >= 10L * 60L * 1000L
        }
    }.let { list ->
        when (sort) {
            VideoSort.NEWEST -> list.sortedByDescending { it.dateAdded }
            VideoSort.NAME -> list.sortedBy { it.name.lowercase() }
            VideoSort.SIZE -> list.sortedByDescending { it.sizeBytes }
        }
    }

    if (actionVideo != null) {
        val target = actionVideo!!
        AlertDialog(
            onDismissRequest = { actionVideo = null },
            title = { Text(appText("Video actions"), color = VipText, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(target.name, color = VipMuted, fontSize = 12.sp)
                    TextButton(onClick = { actionVideo = null; val queue = filtered.map { it.contentUri.toString() to it.name }; onVideoSelected(queue, filtered.indexOfFirst { it.id == target.id }.coerceAtLeast(0)) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null); Text(appText("Play"))
                    }
                    TextButton(onClick = { actionVideo = null; renameValue = target.name; renameVideo = target }) {
                        Icon(Icons.Default.Edit, contentDescription = null); Text(appText("Rename"))
                    }
                    TextButton(onClick = { actionVideo = null; infoVideo = target }) {
                        Icon(Icons.Default.Info, contentDescription = null); Text(appText("Video information"))
                    }
                    TextButton(onClick = {
                        actionVideo = null
                        runCatching {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = context.contentResolver.getType(target.contentUri) ?: "video/*"
                                putExtra(Intent.EXTRA_STREAM, target.contentUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, translateAppText("Share video", languageCode)))
                        }.onFailure { actionMessage = translateAppText("Unable to share this video.", languageCode) }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = null); Text(appText("Share"))
                    }
                    TextButton(onClick = { actionVideo = null; deleteVideo = target }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF6B6B))
                        Text(appText("Delete"), color = Color(0xFFFF6B6B))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { actionVideo = null }) { Text(appText("Close")) } },
            containerColor = VipSurfaceRaised
        )
    }

    if (renameVideo != null) {
        val target = renameVideo!!
        AlertDialog(
            onDismissRequest = { renameVideo = null },
            title = { Text(appText("Rename video"), color = VipText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = renameValue, onValueChange = { renameValue = it }, singleLine = true, label = { Text(appText("New filename")) })
                    Text(appText("Keep the file extension to preserve the video format."), color = VipMuted, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val newName = renameValue.trim()
                    if (newName.isNotBlank() && newName != target.name) {
                        val extension = target.name.substringAfterLast('.', "")
                        val finalName = if (extension.isNotBlank() && !newName.contains('.')) "$newName.$extension" else newName
                        renameValue = finalName
                        if (Build.VERSION.SDK_INT >= 30) {
                            runCatching {
                                pendingRenameVideo = target
                                val request = MediaStore.createWriteRequest(context.contentResolver, listOf(target.contentUri))
                                renameLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                            }.onFailure { actionMessage = translateAppText("Rename permission could not be requested.", languageCode) }
                        } else {
                            val changed = runCatching {
                                context.contentResolver.update(target.contentUri, ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, finalName) }, null, null)
                            }.getOrDefault(0)
                            videos = runCatching { loadVideos(context) }.getOrDefault(videos)
                            actionMessage = if (changed > 0) translateAppText("Video renamed successfully.", languageCode) else translateAppText("Rename could not be completed.", languageCode)
                        }
                    }
                    renameVideo = null
                }, enabled = renameValue.trim().isNotBlank()) { Text(appText("Save")) }
            },
            dismissButton = { TextButton(onClick = { renameVideo = null }) { Text(appText("Cancel")) } },
            containerColor = VipSurfaceRaised
        )
    }

    if (infoVideo != null) {
        val target = infoVideo!!
        AlertDialog(
            onDismissRequest = { infoVideo = null },
            title = { Text(appText("Video information"), color = VipText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(appText("Name") + ": " + target.name, color = VipText, fontSize = 12.sp)
                    Text(appText("Folder") + ": " + target.folderName, color = VipMuted, fontSize = 12.sp)
                    Text(appText("Duration") + ": " + formatDuration(target.durationMs), color = VipMuted, fontSize = 12.sp)
                    Text(appText("Size") + ": " + formatBytes(target.sizeBytes), color = VipMuted, fontSize = 12.sp)
                    Text(appText("Type") + ": " + (context.contentResolver.getType(target.contentUri) ?: "video/*"), color = VipMuted, fontSize = 12.sp)
                    Text(appText("Added") + ": " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(target.dateAdded * 1000L)), color = VipMuted, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { infoVideo = null }) { Text(appText("Close")) } },
            containerColor = VipSurfaceRaised
        )
    }

    if (deleteVideo != null) {
        val target = deleteVideo!!
        AlertDialog(
            onDismissRequest = { deleteVideo = null },
            title = { Text(appText("Delete this video?"), color = VipText) },
            text = { Text(appText("Android will ask for your approval before deleting this file.") + "\n" + target.name, color = VipMuted) },
            confirmButton = {
                TextButton(onClick = {
                    deleteVideo = null
                    if (Build.VERSION.SDK_INT >= 30) {
                        runCatching {
                            pendingDeleteVideo = target
                            val request = MediaStore.createDeleteRequest(context.contentResolver, listOf(target.contentUri))
                            deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                        }.onFailure { actionMessage = translateAppText("Android could not start the delete approval.", languageCode) }
                    } else {
                        val deleted = runCatching { context.contentResolver.delete(target.contentUri, null, null) }.getOrDefault(0)
                        videos = runCatching { loadVideos(context) }.getOrDefault(videos)
                        actionMessage = if (deleted > 0) translateAppText("Video deleted successfully.", languageCode) else translateAppText("Android did not allow this video to be deleted.", languageCode)
                    }
                }) { Text(appText("Delete"), color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { deleteVideo = null }) { Text(appText("Cancel")) } },
            containerColor = VipSurfaceRaised
        )
    }

    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text(appText("Filter and sort videos"), color = VipText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(appText("FILTER"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    listOf(
                        VideoFilter.ALL to "All videos",
                        VideoFilter.RECENT to "Recent (last 30 days)",
                        VideoFilter.LONG to "10 minutes or longer"
                    ).forEach { (option, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { filter = option },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = filter == option, onClick = { filter = option })
                            Text(label, color = VipText, fontSize = 13.sp)
                        }
                    }
                    Text(appText("SORT BY"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    listOf(
                        VideoSort.NEWEST to "Newest first",
                        VideoSort.NAME to "Name (A–Z)",
                        VideoSort.SIZE to "Largest first"
                    ).forEach { (option, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { sort = option },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = sort == option, onClick = { sort = option })
                            Text(label, color = VipText, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFilterDialog = false }) { Text(appText("Apply"), color = VipGold) }
            },
            containerColor = VipSurfaceRaised,
            titleContentColor = VipText,
            textContentColor = VipText
        )
    }

    if (actionMessage.isNotBlank()) { LaunchedEffect(actionMessage) { kotlinx.coroutines.delay(2600); actionMessage = "" } }

    Column(Modifier.fillMaxSize().background(VipBlack)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (actionMessage.isNotBlank()) Text(actionMessage, color = VipCyan, fontSize = 11.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (showFolders) "FOLDER LIBRARY" else "VIDEO LIBRARY", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text(if (selectedFolder != null) selectedFolder!!.name else if (showFolders) "Browse by folder" else "Your videos, organized.", color = VipText, style = MaterialTheme.typography.headlineSmall)
                }
                Text(if (hasPermission) videos.size.toString() + " VIDEOS" else "ACCESS NEEDED", color = VipCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = { if (hasPermission && !loading) refreshVersion++ },
                    enabled = hasPermission && !loading
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = appText("Refresh video library"),
                        tint = if (loading) VipMuted else VipGold
                    )
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(appText("Search videos by filename"), color = VipMuted, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VipCyan) }
            )
            if (selectedFolder != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { selectedFolder = null }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = null, tint = VipCyan, modifier = Modifier.size(18.dp))
                    Text(appText("  All folders"), color = VipCyan, fontSize = 12.sp)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !showFolders, onClick = { showFolders = false }, label = { Text(appText("Videos")) })
                    FilterChip(selected = showFolders, onClick = { showFolders = true }, label = { Text(appText("Folders")) })
                }
            }
            if (!showFolders || selectedFolder != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(appText("Showing: ") + when (filter) {
                            VideoFilter.ALL -> "All videos"
                            VideoFilter.RECENT -> "Recent"
                            VideoFilter.LONG -> "10+ minutes"
                        } + " • " + when (sort) {
                            VideoSort.NEWEST -> "Newest"
                            VideoSort.NAME -> "Name"
                            VideoSort.SIZE -> "Largest"
                        },
                        color = VipMuted,
                        fontSize = 10.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    androidx.compose.material3.OutlinedButton(onClick = { showFilterDialog = true }) {
                        Icon(Icons.Default.Sort, contentDescription = null, tint = VipCyan, modifier = Modifier.size(16.dp))
                        Text(appText(" Filter & sort"), color = VipText, fontSize = 12.sp)
                    }
                }
            }
        }

        when {
            loading -> LibraryMessage("Scanning videos on this device…", "Your files stay on your device.")
            !hasPermission -> {
                Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = VipGold, modifier = Modifier.size(42.dp))
                        Text(appText("Allow access to your videos"), color = VipText, fontWeight = FontWeight.Bold)
                        Text(appText("Android will show its permission dialog. Your videos stay on this device."), color = VipMuted, fontSize = 12.sp)
                        permissionMessage?.let { Text(it, color = VipGold, fontSize = 12.sp) }
                        VipGoldButton(text = "Allow video access") {
                            runCatching {
                                val activity = context.findActivity()
                                    ?: error("Unable to find the host Activity for media permission request.")
                                val permissions = when {
                                    Build.VERSION.SDK_INT >= 34 -> arrayOf(
                                        Manifest.permission.READ_MEDIA_VIDEO,
                                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                                    )
                                    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
                                    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                                }
                                // FragmentActivity reserves the upper 16 bits for fragment routing.
                                // A small app-owned request code avoids ActivityResultRegistry's high request codes.
                                ActivityCompat.requestPermissions(activity, permissions, 1201)
                            }.onFailure { error ->
                                permissionMessage = "Android permission request failed: " +
                                    (error.message ?: error.javaClass.simpleName)
                            }
                        }
                    }
                }
            }
            loadError != null -> LibraryMessage("Couldn't load videos", loadError ?: "Try again.")
            showFolders && selectedFolder == null -> {
                if (folders.isEmpty()) LibraryMessage("No video folders found", "Folders appear here when videos are available on your device.")
                else LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        FolderCard(folder) { selectedFolder = folder; showFolders = false }
                    }
                }
            }
            filtered.isEmpty() -> LibraryMessage("No matching videos", "Try another filter or add videos to your device.")
            else -> LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(filtered, key = { it.id }) { video ->
                    VideoCard(
                        video = video,
                        onClick = {
                            val queue = filtered.map { it.contentUri.toString() to it.name }
                            val index = filtered.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
                            onVideoSelected(queue, index)
                        },
                        onLongClick = { actionVideo = video }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderCard(folder: FolderEntry, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(VipGold.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = VipGold, modifier = Modifier.size(25.dp))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(folder.name, color = VipText, fontWeight = FontWeight.SemiBold)
                Text(folder.videos.size.toString() + " videos • " + formatBytes(folder.videos.sumOf { it.sizeBytes }), color = VipMuted, fontSize = 11.sp)
            }
            Text(appText("OPEN"), color = VipCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun VideoCard(video: VideoEntry, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(VipSurfaceRaised.copy(alpha = 0.72f))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(15.dp)).background(VipCyan.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = VipCyan, modifier = Modifier.size(27.dp))
        }
        Column(Modifier.weight(1f).padding(start = 13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(video.name, color = VipText, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(video.folderName + " • " + formatDuration(video.durationMs), color = VipMuted, fontSize = 11.sp, maxLines = 1)
            Text(formatBytes(video.sizeBytes), color = VipGold, fontSize = 10.sp)
        }
    }
}

@Composable
private fun LibraryMessage(title: String, subtitle: String) {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = VipGold, modifier = Modifier.size(42.dp))
            Text(title, color = VipText, fontWeight = FontWeight.Bold)
            Text(subtitle, color = VipMuted, fontSize = 12.sp)
        }
    }
}

private fun hasVideoPermission(context: Context): Boolean {
    val videoPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
    val hasFullVideoAccess = ContextCompat.checkSelfPermission(context, videoPermission) == PackageManager.PERMISSION_GRANTED
    val hasSelectedVideoAccess = Build.VERSION.SDK_INT >= 34 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
    return hasFullVideoAccess || hasSelectedVideoAccess
}

private fun loadVideos(context: Context): List<VideoEntry> {
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.DATE_ADDED,
        MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
        MediaStore.Video.Media.BUCKET_ID
    )
    val result = mutableListOf<VideoEntry>()
    context.contentResolver.query(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        projection,
        MediaStore.MediaColumns.MIME_TYPE + " LIKE ?",
        arrayOf("video/%"),
        MediaStore.Video.Media.DATE_ADDED + " DESC"
    )?.use { cursor ->
        val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val durationIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
        val dateIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
        val folderIndex = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        val folderIdIndex = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
        while (cursor.moveToNext()) {
            result += VideoEntry(
                id = cursor.getLong(idIndex),
                name = cursor.getString(nameIndex) ?: "Untitled video",
                durationMs = cursor.getLong(durationIndex),
                sizeBytes = cursor.getLong(sizeIndex),
                dateAdded = cursor.getLong(dateIndex),
                folderName = if (folderIndex >= 0 && !cursor.isNull(folderIndex)) cursor.getString(folderIndex) else "Videos",
                folderId = if (folderIdIndex >= 0 && !cursor.isNull(folderIdIndex)) cursor.getString(folderIdIndex) else "all-videos"
            )
        }
    }
    return result
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(durationMs)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) String.format("%d:%02d:%02d", hours, minutes, seconds)
    else String.format("%d:%02d", minutes, seconds)
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return String.format("%.1f %s", value, units[unit])
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
