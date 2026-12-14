package com.vipplayer.ui.gallery

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.ImageView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class GalleryPhoto(val uri: Uri, val name: String)
private fun photoPermission() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
fun GalleryScreen() {
    val context = LocalContext.current
    var photos by remember { mutableStateOf<List<GalleryPhoto>>(emptyList()) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, photoPermission()) == PackageManager.PERMISSION_GRANTED) }
    var loading by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(granted) {
        if (!granted) { photos = emptyList(); return@LaunchedEffect }
        loading = true
        photos = withContext(Dispatchers.IO) {
            val found = mutableListOf<GalleryPhoto>()
            runCatching {
                val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME)
                context.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        found += GalleryPhoto(Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString()), cursor.getString(nameCol) ?: "Image")
                    }
                }
            }
            found
        }
        loading = false
    }
    Column(Modifier.fillMaxSize().background(VipBlack).padding(horizontal = 14.dp)) {
        Text("PICTURES / GALLERY", color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 12.dp))
        Text("${photos.size} photos stored on this device", color = VipMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
        when {
            !granted -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Allow photo access to view your local gallery.", color = VipText)
                        Button(onClick = { permission.launch(photoPermission()) }) { Text("Allow photos") }
                    }
                }
            }
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Scanning pictures…", color = VipCyan) }
            photos.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No pictures found.", color = VipMuted) }
            else -> LazyVerticalGrid(columns = GridCells.Adaptive(108.dp), contentPadding = PaddingValues(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(photos, key = { it.uri.toString() }) { photo ->
                    AndroidView(
                        factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                        update = { view ->
                            view.setImageURI(photo.uri)
                            view.contentDescription = photo.name
                            view.setOnClickListener {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(photo.uri, "image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(124.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF0D0D12))
                    )
                }
            }
        }
    }
}
