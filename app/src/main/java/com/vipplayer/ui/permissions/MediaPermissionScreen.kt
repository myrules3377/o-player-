package com.vipplayer.ui.permissions

import android.Manifest
import android.content.Context
import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vipplayer.ui.components.GlassCard
import com.vipplayer.ui.components.VipGoldButton
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipText

@Composable
fun MediaPermissionScreen(
    onContinue: () -> Unit,
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    var mediaGranted by remember { mutableStateOf(hasMediaPermission(context)) }
    var notificationsGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    var permissionError by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mediaGranted = runCatching { hasMediaPermission(context) }.getOrDefault(false)
                notificationsGranted = runCatching { hasNotificationPermission(context) }.getOrDefault(false)
                if (mediaGranted) permissionError = null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VipBlack)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = VipGold,
                    modifier = Modifier.height(58.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Your media stays on your phone",
                    color = VipText,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Video and audio access lets O Player list media stored on this device. The app does not need internet to scan or play local files.",
                    color = VipMuted,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (mediaGranted) "Media access: granted" else "Media access: not granted",
                    color = if (mediaGranted) VipGold else VipMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        VipGoldButton(
            text = if (mediaGranted) "Media access granted" else "Allow video & audio access",
            enabled = !mediaGranted
        ) {
            permissionError = null
            runCatching {
                val activity = context.findActivity()
                    ?: error("Unable to find the host Activity for media permission request.")
                // Keep requestCode within FragmentActivity's supported lower 16 bits.
                ActivityCompat.requestPermissions(activity, requiredMediaPermissions(), 1202)
            }.onFailure { error ->
                    permissionError = "Could not open the Android permission dialog: " + (error.message ?: "Please try again.")
                }
        }

        Spacer(Modifier.height(16.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = VipGold,
                    modifier = Modifier.height(34.dp)
                )
                Spacer(Modifier.height(8.dp))
                permissionError?.let { message ->
                    Text(text = message, color = VipGold, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    text = "Playback notifications",
                    color = VipText,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Optional: allow notifications for playback controls when music plays in the background.",
                    color = VipMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            runCatching {
                                val activity = context.findActivity()
                                    ?: error("Unable to find the host Activity for notification permission request.")
                                ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1203)
                            }.onFailure { permissionError = "Could not open notification permission: " + (it.message ?: "Please try again.") }
                        } else {
                            notificationsGranted = true
                        }
                    },
                    enabled = !notificationsGranted
                ) {
                    Text(
                        text = if (notificationsGranted) "Notifications allowed / not required" else "Allow notifications (optional)",
                        color = VipGold
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        VipGoldButton(text = "Continue") {
            onContinue()
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onSkip) {
            Text("Skip for now", color = VipMuted)
        }
    }
}

private fun requiredMediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun hasMediaPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 33) {
        val audioGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_MEDIA_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val videoGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_MEDIA_VIDEO
        ) == PackageManager.PERMISSION_GRANTED
        val selectedVisualGranted = Build.VERSION.SDK_INT >= 34 &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        return audioGranted && (videoGranted || selectedVisualGranted)
    }
    return ContextCompat.checkSelfPermission(
        context, Manifest.permission.READ_EXTERNAL_STORAGE
    ) == PackageManager.PERMISSION_GRANTED
}

private fun hasNotificationPermission(context: Context): Boolean {
    return Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
