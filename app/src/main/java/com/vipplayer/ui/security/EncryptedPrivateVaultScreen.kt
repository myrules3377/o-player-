package com.vipplayer.ui.security

import com.vipplayer.ui.language.appText
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.vipplayer.ui.theme.VipBlack
import com.vipplayer.ui.theme.VipBorder
import com.vipplayer.ui.theme.VipCyan
import com.vipplayer.ui.theme.VipGold
import com.vipplayer.ui.theme.VipMuted
import com.vipplayer.ui.theme.VipSurface
import com.vipplayer.ui.theme.VipSurfaceRaised
import com.vipplayer.ui.theme.VipText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

private const val VAULT_FOLDER = "private_vault"
private const val VAULT_KEY_ALIAS = "oplayer_private_vault_aes"

@Composable
fun EncryptedPrivateVaultScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()
    val directory = remember { File(context.filesDir, VAULT_FOLDER).apply { mkdirs() } }
    val entries = remember { mutableStateListOf<File>() }
    var unlocked by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Vault locked. Verify your identity to open it.") }

    fun refresh() {
        entries.clear()
        entries.addAll(directory.listFiles()?.filter { it.isFile && it.extension == "vault" }?.sortedBy { it.name }.orEmpty())
    }

    fun authenticate() {
        if (activity == null) {
            message = "Biometric authentication is unavailable."
            return
        }
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlocked = true
                    refresh()
                    message = "Vault unlocked for this app session."
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    message = "Authentication cancelled or unavailable."
                }
            })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock O Player Vault")
            .setSubtitle("Use fingerprint or your device screen lock")
            .setAllowedAuthenticators(
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ).build()
        prompt.authenticate(info)
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && unlocked) {
            busy = true
            message = "Encrypting selected file…"
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val destination = File(directory, UUID.randomUUID().toString() + ".vault")
                        encryptSelectedFile(context, uri, destination)
                        destination
                    }
                }
                busy = false
                if (result.isSuccess) {
                    refresh()
                    message = "Media encrypted and stored privately on this device."
                } else {
                    message = "Import failed: " + (result.exceptionOrNull()?.message ?: "unknown error")
                }
            }
        }
    }

    LaunchedEffect(unlocked) { if (unlocked) refresh() }

    Column(Modifier.fillMaxSize().background(VipBlack).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(appText("PRIVATE VAULT"), color = VipGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Text(appText("Encrypted storage on this device"), color = VipText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(message, color = VipMuted, fontSize = 12.sp)
        if (!unlocked) {
            Surface(Modifier.fillMaxWidth(), color = VipSurfaceRaised, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, VipBorder)) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = VipGold)
                    Text(appText("Protected by device authentication"), color = VipText, fontWeight = FontWeight.SemiBold)
                    Button(onClick = { authenticate() }, colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)) {
                        Text(appText("Unlock Vault"))
                    }
                }
            }
        } else {
            Button(onClick = { importPicker.launch(arrayOf("video/*", "image/*", "audio/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = VipBlack)) {
                Icon(Icons.Default.Folder, contentDescription = null)
                Text(appText("  Import & encrypt media"))
            }
            Text(entries.size.toString() + " encrypted item(s)", color = VipCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.name }) { file ->
                    Surface(color = VipSurface, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, VipBorder)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = VipCyan)
                            Text(appText("Encrypted private item"), color = VipText, modifier = Modifier.weight(1f).padding(start = 10.dp))
                            IconButton(onClick = { file.delete(); refresh() }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete encrypted item", tint = VipMuted)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = VipSurfaceRaised, contentColor = VipText)) {
            Text(appText("Back"))
        }
    }
}

private fun encryptSelectedFile(context: Context, uri: Uri, destination: File) {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, getVaultKey())
    try {
        val input = requireNotNull(context.contentResolver.openInputStream(uri)) { "Cannot read selected file." }
        input.use { source ->
            destination.outputStream().use { output ->
                output.write(cipher.iv)
                CipherOutputStream(output, cipher).use { encrypted ->
                    source.copyTo(encrypted, 64 * 1024)
                }
            }
        }
    } catch (error: Exception) {
        destination.delete()
        throw error
    }
}

private fun getVaultKey(): SecretKey {
    val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (keyStore.getKey(VAULT_KEY_ALIAS, null) as? SecretKey)?.let { return it }
    val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
    generator.init(
        android.security.keystore.KeyGenParameterSpec.Builder(
            VAULT_KEY_ALIAS,
            android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
    )
    return generator.generateKey()
}
