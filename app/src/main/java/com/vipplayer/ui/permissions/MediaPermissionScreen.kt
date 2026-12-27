package com.vipplayer.ui.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.components.VipGoldButton
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipText

@Composable
fun MediaPermissionScreen(onContinue: () -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var lastResult by remember { mutableStateOf("Choose each permission yourself. Nothing is granted automatically.") }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    val videoPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
    val audioPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val imagePermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

    val requestLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        lastResult = if (allowed) "Permission allowed." else "Permission not allowed. You can still continue."
        refresh++
    }

    fun request(permission: String) {
        if (granted(permission)) {
            lastResult = "This permission is already allowed."
        } else {
            requestLauncher.launch(permission)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VipBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Text("MY VPO PERMISSIONS", color = VipGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("You stay in control", color = VipText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Allow only the access you want. Android will show its own permission dialog for each request. My VPO cannot grant permissions by itself.",
            color = VipMuted, fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))

        PermissionRow("Videos", "Read videos stored on this device", granted(videoPermission), refresh) { request(videoPermission) }
        Spacer(Modifier.height(10.dp))
        PermissionRow("Music & audio", "Find and play local audio", granted(audioPermission), refresh) { request(audioPermission) }
        Spacer(Modifier.height(10.dp))
        PermissionRow("Pictures", "Show pictures in your gallery", granted(imagePermission), refresh) { request(imagePermission) }

        if (Build.VERSION.SDK_INT >= 33) {
            Spacer(Modifier.height(10.dp))
            PermissionRow(
                "Playback notifications",
                "Optional: show media playback controls in notifications",
                granted(Manifest.permission.POST_NOTIFICATIONS),
                refresh
            ) { request(Manifest.permission.POST_NOTIFICATIONS) }
        }

        Spacer(Modifier.height(14.dp))
        Text(lastResult, color = VipMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        VipGoldButton(text = "Continue") { onContinue() }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onSkip) { Text("Skip for now", color = VipMuted) }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    isGranted: Boolean,
    refreshKey: Int,
    onRequest: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Text(title, color = VipText, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(description, color = VipMuted, fontSize = 12.sp)
            Spacer(Modifier.height(7.dp))
            VipGoldButton(
                text = if (isGranted) "Allowed" else "Allow",
                enabled = !isGranted,
                onClick = onRequest
            )
        }
    }
}
