package com.vipplayer.ui.gallery

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class GalleryPhoto(val uri: Uri, val name: String)
private fun photoPermission() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen() {
    val context = LocalContext.current
    var photos by remember { mutableStateOf<List<GalleryPhoto>>(emptyList()) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, photoPermission()) == PackageManager.PERMISSION_GRANTED) }
    var loading by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<GalleryPhoto?>(null) }
    var menuPhoto by remember { mutableStateOf<GalleryPhoto?>(null) }
    var viewerMenuExpanded by remember { mutableStateOf(false) }
    var renamePhoto by remember { mutableStateOf<GalleryPhoto?>(null) }
    var renameText by remember { mutableStateOf("") }
    var pendingRenameUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRenameName by remember { mutableStateOf<String?>(null) }
    var editorPhoto by remember { mutableStateOf<GalleryPhoto?>(null) }
    var editorBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var editorOriginal by remember { mutableStateOf<Bitmap?>(null) }
    var rotation by remember { mutableIntStateOf(0) }
    var flip by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("Original") }
    var brightness by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it || (Build.VERSION.SDK_INT >= 34 && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED) }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result -> if (result.resultCode == android.app.Activity.RESULT_OK) { status = "Photo deleted."; selected = null; menuPhoto = null; refreshKey++ } }
    val writeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val uri = pendingRenameUri
        val name = pendingRenameName
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null && name != null) {
            runCatching { val values = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, name) }; check(context.contentResolver.update(uri, values, null, null) > 0) }
                .onSuccess { status = "Photo renamed."; refreshKey++ }
                .onFailure { status = "Rename failed: ${it.message}" }
        } else status = "Rename permission was cancelled."
        pendingRenameUri = null; pendingRenameName = null
    }
    LaunchedEffect(granted, refreshKey) {
        if (!granted) { photos = emptyList(); return@LaunchedEffect }
        loading = true
        photos = withContext(Dispatchers.IO) {
            val found = mutableListOf<GalleryPhoto>()
            runCatching { val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME); context.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")?.use { cursor -> val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID); val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME); while (cursor.moveToNext()) { val id = cursor.getLong(idCol); found += GalleryPhoto(Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString()), cursor.getString(nameCol) ?: "Image") } } }
            found
        }
        loading = false
    }
    fun openEditor(photo: GalleryPhoto) {
        editorPhoto = photo; rotation = 0; flip = false; filter = "Original"; brightness = 0f
        editorBitmap = null; editorOriginal = null
    }
    Column(Modifier.fillMaxSize().background(VipBlack).padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (editorPhoto != null) "IMAGE EDITOR" else if (selected != null) "PHOTO VIEWER" else "PICTURES / GALLERY", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            if (selected != null) {
                Box {
                    IconButton(onClick = { viewerMenuExpanded = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Photo options", tint = VipGold) }
                    DropdownMenu(expanded = viewerMenuExpanded, onDismissRequest = { viewerMenuExpanded = false }) {
                        val photo = selected!!
                        DropdownMenuItem(text = { Text("Edit") }, onClick = { openEditor(photo); viewerMenuExpanded = false })
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { renamePhoto = photo; renameText = photo.name.substringBeforeLast('.'); viewerMenuExpanded = false })
                        DropdownMenuItem(text = { Text("Share") }, onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, photo.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }; viewerMenuExpanded = false })
                        DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, onClick = { viewerMenuExpanded = false; runCatching { if (Build.VERSION.SDK_INT >= 30) { val request = MediaStore.createDeleteRequest(context.contentResolver, listOf(photo.uri)); deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build()) } else { context.contentResolver.delete(photo.uri, null, null); selected = null; status = "Photo deleted."; refreshKey++ } }.onFailure { status = "Delete permission required: ${it.message}" } })
                    }
                }
            }
            if (selected != null || editorPhoto != null) TextButton(onClick = { selected = null; editorPhoto = null; editorBitmap = null }) { Text("Back", color = VipCyan) }
        }
        if (status.isNotBlank()) Text(status, color = VipCyan, fontSize = 11.sp, modifier = Modifier.padding(vertical = 4.dp))
        when {
            !granted -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { GlassCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("Allow photo access to view your local gallery.", color = VipText); Button(onClick = { permission.launch(photoPermission()) }) { Text("Allow photos") } } } }
            editorPhoto != null -> {
                val photo = editorPhoto!!
                LaunchedEffect(photo.uri) { val bmp = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(photo.uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull() }; editorOriginal = bmp; editorBitmap = bmp }
                val bitmap = editorBitmap
                if (bitmap == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("Loading image…", color = VipMuted) } else {
                    Image(bitmap.asImageBitmap(), contentDescription = photo.name, modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(16.dp)))
                    Text(photo.name, color = VipMuted, fontSize = 11.sp, maxLines = 1)
                    Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Rotate ↶", "Rotate ↷", "Flip", "Grayscale", "Sepia", "Bright +", "Bright -", "Reset").forEach { tool -> OutlinedButton(onClick = {
                            when (tool) {
                                "Rotate ↶" -> rotation -= 90
                                "Rotate ↷" -> rotation += 90
                                "Flip" -> flip = !flip
                                "Grayscale" -> filter = "Grayscale"
                                "Sepia" -> filter = "Sepia"
                                "Bright +" -> brightness = (brightness + .12f).coerceAtMost(.6f)
                                "Bright -" -> brightness = (brightness - .12f).coerceAtLeast(-.6f)
                                else -> { rotation = 0; flip = false; filter = "Original"; brightness = 0f }
                            }
                            val source = editorOriginal ?: return@OutlinedButton
                            val matrix = Matrix().apply { postScale(if (flip) -1f else 1f, 1f); postRotate(rotation.toFloat(), source.width / 2f, source.height / 2f) }
                            var result = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
                            val cm = ColorMatrix(); if (filter == "Grayscale") cm.setSaturation(0f) else if (filter == "Sepia") cm.set(floatArrayOf(.393f,.769f,.189f,0f,0f,.349f,.686f,.168f,0f,0f,.272f,.534f,.131f,0f,0f,0f,0f,0f,1f,0f))
                            if (brightness != 0f) { val b = brightness * 255f; val adjust = ColorMatrix(floatArrayOf(1f,0f,0f,0f,b,0f,1f,0f,0f,b,0f,0f,1f,0f,b,0f,0f,0f,1f,0f)); cm.postConcat(adjust) }
                            val output = Bitmap.createBitmap(result.width, result.height, Bitmap.Config.ARGB_8888); android.graphics.Canvas(output).drawBitmap(result, 0f, 0f, android.graphics.Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }); if (result !== source) result.recycle(); editorBitmap = output
                        }) { Text(tool, fontSize = 10.sp) } }
                    }
                    Button(onClick = { val edited = editorBitmap ?: return@Button; runCatching { val values = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, "OPlayer_Edit_${System.currentTimeMillis()}.jpg"); put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg"); if (Build.VERSION.SDK_INT >= 29) { put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/O Player"); put(MediaStore.Images.Media.IS_PENDING, 1) } }; val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("Could not create image"); context.contentResolver.openOutputStream(uri)?.use { check(edited.compress(Bitmap.CompressFormat.JPEG, 94, it)) } ?: error("Could not save image"); if (Build.VERSION.SDK_INT >= 29) context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null); status = "Edited copy saved to Pictures/O Player." }.onFailure { status = "Save failed: ${it.message}" } }, modifier = Modifier.fillMaxWidth()) { Text("Save edited copy") }
                }
            }
            selected != null -> {
                val photo = selected!!
                var preview by remember(photo.uri) { mutableStateOf<Bitmap?>(null) }
                var scale by remember(photo.uri) { mutableFloatStateOf(1f) }
                var offsetX by remember(photo.uri) { mutableFloatStateOf(0f) }
                var offsetY by remember(photo.uri) { mutableFloatStateOf(0f) }
                val photoIndex = photos.indexOfFirst { it.uri == photo.uri }
                val zoomState = rememberTransformableState { zoomChange, panChange, _ ->
                    val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                    scale = nextScale
                    if (nextScale > 1f) { offsetX += panChange.x; offsetY += panChange.y }
                    else { offsetX = 0f; offsetY = 0f }
                }
                LaunchedEffect(photo.uri) {
                    scale = 1f; offsetX = 0f; offsetY = 0f
                    preview = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(photo.uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull() }
                }
                preview?.let { bitmap ->
                    Image(bitmap.asImageBitmap(), contentDescription = photo.name,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offsetX; translationY = offsetY }
                            .transformable(zoomState)
                            .pointerInput(photo.uri, scale) { detectTapGestures(onDoubleTap = {
                                if (scale > 1.05f) { scale = 1f; offsetX = 0f; offsetY = 0f } else scale = 2.5f
                            }) }
                            .pointerInput(photo.uri, photos, scale) {
                                if (scale <= 1.02f) {
                                    var drag = 0f
                                    detectHorizontalDragGestures(onDragEnd = {
                                        if (drag < -72f && photoIndex < photos.lastIndex) selected = photos[photoIndex + 1]
                                        else if (drag > 72f && photoIndex > 0) selected = photos[photoIndex - 1]
                                        drag = 0f
                                    }, onHorizontalDrag = { _, amount -> drag += amount })
                                }
                            }
                    )
                } ?: Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("Loading photo…", color = VipMuted) }
                Text("${(photoIndex + 1).coerceAtLeast(0)} / ${photos.size}  •  Pinch or double-tap to zoom • Swipe to change", color = VipMuted, fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { if (photoIndex > 0) selected = photos[photoIndex - 1] }, enabled = photoIndex > 0, modifier = Modifier.weight(1f)) { Text("Previous") }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = { if (photoIndex < photos.lastIndex) selected = photos[photoIndex + 1] }, enabled = photoIndex in 0 until photos.lastIndex, modifier = Modifier.weight(1f)) { Text("Next") }
                }
            }
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Scanning pictures…", color = VipCyan) }
            photos.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No pictures found.", color = VipMuted) }
            else -> {
                Text("${photos.size} photos • long-press for options", color = VipMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                LazyVerticalGrid(columns = GridCells.Adaptive(150.dp), contentPadding = PaddingValues(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items(photos, key = { it.uri.toString() }) { photo ->
                        Box {
                                            androidx.compose.ui.viewinterop.AndroidView(factory = { android.widget.ImageView(it).apply { scaleType = android.widget.ImageView.ScaleType.CENTER_CROP } }, update = { view -> view.setImageURI(photo.uri); view.contentDescription = photo.name }, modifier = Modifier.fillMaxWidth().height(156.dp).clip(RoundedCornerShape(14.dp)).background(VipSurface).combinedClickable(onClick = { selected = photo }, onLongClick = { menuPhoto = photo }))
                            DropdownMenu(expanded = menuPhoto?.uri == photo.uri, onDismissRequest = { menuPhoto = null }) {
                                DropdownMenuItem(text = { Text("Open") }, onClick = { selected = photo; menuPhoto = null })
                                DropdownMenuItem(text = { Text("Edit") }, onClick = { openEditor(photo); menuPhoto = null })
                                DropdownMenuItem(text = { Text("Rename") }, onClick = { renamePhoto = photo; renameText = photo.name.substringBeforeLast('.'); menuPhoto = null })
                                DropdownMenuItem(text = { Text("Share") }, onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, photo.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }; menuPhoto = null })
                                DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, onClick = { menuPhoto = null; runCatching { if (Build.VERSION.SDK_INT >= 30) { val request = MediaStore.createDeleteRequest(context.contentResolver, listOf(photo.uri)); deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build()) } else { context.contentResolver.delete(photo.uri, null, null); status = "Photo deleted."; refreshKey++ } }.onFailure { status = "Delete permission required: ${it.message}" } })
                            }
                        }
                    }
                }
            }
        }
    }
    if (renamePhoto != null) AlertDialog(onDismissRequest = { renamePhoto = null }, title = { Text("Rename photo") }, text = { OutlinedTextField(renameText, { renameText = it }, singleLine = true, label = { Text("File name") }) }, confirmButton = { TextButton(onClick = { val photo = renamePhoto!!; val ext = photo.name.substringAfterLast('.', "jpg"); val newName = renameText.trim().take(150) + "." + ext; if (Build.VERSION.SDK_INT >= 30) { pendingRenameUri = photo.uri; pendingRenameName = newName; runCatching { val request = MediaStore.createWriteRequest(context.contentResolver, listOf(photo.uri)); writeLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build()) }.onFailure { status = "Rename request failed: ${it.message}" } } else { runCatching { val values = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, newName) }; check(context.contentResolver.update(photo.uri, values, null, null) > 0) }.onSuccess { status = "Photo renamed."; refreshKey++ }.onFailure { status = "Rename failed: ${it.message}" } }; renamePhoto = null }) { Text("Save") } }, dismissButton = { TextButton(onClick = { renamePhoto = null }) { Text("Cancel") } })
}