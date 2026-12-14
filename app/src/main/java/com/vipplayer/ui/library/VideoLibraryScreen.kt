package com.vipplayer.ui.library

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.ContextWrapper
import android.app.Activity
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material3.FilterChip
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
fun VideoLibraryScreen(showFoldersFirst: Boolean = false, initialSearchQuery: String = "", onVideoSelected: (List<Pair<String, String>>, Int) -> Unit = { _, _ -> }) {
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

    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text("Filter and sort videos", color = VipText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("FILTER", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                    Text("SORT BY", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                TextButton(onClick = { showFilterDialog = false }) { Text("Apply", color = VipGold) }
            },
            containerColor = VipSurfaceRaised,
            titleContentColor = VipText,
            textContentColor = VipText
        )
    }

    Column(Modifier.fillMaxSize().background(VipBlack)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh video library", tint = if (loading) VipMuted else VipGold)
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search videos by filename", color = VipMuted, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VipCyan) }
            )
            if (selectedFolder != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { selectedFolder = null }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = null, tint = VipCyan, modifier = Modifier.size(18.dp))
                    Text("  All folders", color = VipCyan, fontSize = 12.sp)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !showFolders, onClick = { showFolders = false }, label = { Text("Videos") })
                    FilterChip(selected = showFolders, onClick = { showFolders = true }, label = { Text("Folders") })
                }
            }
            if (!showFolders || selectedFolder != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Showing: " + when (filter) {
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
                        Text(" Filter & sort", color = VipText, fontSize = 12.sp)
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
                        Text("Allow access to your videos", color = VipText, fontWeight = FontWeight.Bold)
                        Text("Android will show its permission dialog. Your videos stay on this device.", color = VipMuted, fontSize = 12.sp)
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
                    VideoCard(video) {
                        val queue = filtered.map { it.contentUri.toString() to it.name }
                        val index = filtered.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
                        onVideoSelected(queue, index)
                    }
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
            Text("OPEN", color = VipCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun VideoCard(video: VideoEntry, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(VipSurfaceRaised.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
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
        null,
        null,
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
