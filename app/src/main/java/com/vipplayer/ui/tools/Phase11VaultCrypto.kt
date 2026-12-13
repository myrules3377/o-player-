package com.vipplayer.ui.tools

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/**
 * Local encrypted-media storage for the Phase 11 private vault.
 *
 * Files are encrypted with AES-256-GCM. The key is generated and retained by
 * Android Keystore and is never written into app files or preferences.
 * The app must still protect vault access with a separate user authentication gate.
 */
object Phase11VaultCrypto {
    private const val KEY_ALIAS = "oplayer_phase11_vault_aes"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_LENGTH = 12
    private const val TAG_LENGTH_BITS = 128
    private const val MAGIC = 0x4F505631 // OPV1

    data class VaultItem(
        val file: File,
        val originalName: String,
        val encryptedBytes: Long
    )

    fun encryptSelectedMedia(context: Context, source: Uri, displayName: String): VaultItem {
        val safeName = displayName.substringAfterLast('/').take(120).ifBlank { "private_media" }
        val destination = File.createTempFile("vault_", ".opv", File(context.filesDir, "private_vault").apply { mkdirs() })
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            DataOutputStream(destination.outputStream().buffered()).use { output ->
                output.writeInt(MAGIC)
                output.writeUTF(safeName)
                val iv = cipher.iv
                output.writeInt(iv.size)
                output.write(iv)
                context.contentResolver.openInputStream(source)?.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count > 0) {
                            val encrypted = cipher.update(buffer, 0, count)
                            if (encrypted != null) output.write(encrypted)
                        }
                    }
                    val finalBytes = cipher.doFinal()
                    if (finalBytes.isNotEmpty()) output.write(finalBytes)
                } ?: error("Selected file could not be opened.")
            }
            return VaultItem(destination, safeName, destination.length())
        } catch (failure: Throwable) {
            destination.delete()
            throw failure
        }
    }

    fun decryptToCache(context: Context, encryptedFile: File): File {
        val vaultDirectory = File(context.filesDir, "private_vault").canonicalFile
        val candidate = encryptedFile.canonicalFile
        require(candidate.isFile && candidate.parentFile == vaultDirectory && candidate.extension == "opv") {
            "Invalid vault item."
        }
        val output = File.createTempFile("oplayer_vault_preview_", ".bin", context.cacheDir)
        try {
            DataInputStream(candidate.inputStream().buffered()).use { input ->
                require(input.readInt() == MAGIC) { "Unrecognized vault file." }
                input.readUTF() // original name is shown separately by the vault index
                val ivLength = input.readInt()
                require(ivLength == IV_LENGTH) { "Invalid encryption header." }
                val iv = ByteArray(ivLength)
                input.readFully(iv)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
                output.outputStream().buffered().use { stream ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        val plain = cipher.update(buffer, 0, count)
                        if (plain != null) stream.write(plain)
                    }
                    val finalPlain = cipher.doFinal()
                    if (finalPlain.isNotEmpty()) stream.write(finalPlain)
                }
            }
            return output
        } catch (failure: Throwable) {
            output.delete()
            throw failure
        }
    }

    fun listItems(context: Context): List<VaultItem> {
        val directory = File(context.filesDir, "private_vault")
        return directory.listFiles()
            ?.filter { it.isFile && it.extension == "opv" }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val name = runCatching {
                    DataInputStream(file.inputStream().buffered()).use { input ->
                        require(input.readInt() == MAGIC)
                        input.readUTF()
                    }
                }.getOrDefault("Encrypted media")
                VaultItem(file, name, file.length())
            }.orEmpty()
    }

    fun deleteItem(context: Context, item: VaultItem): Boolean {
        val vaultDirectory = File(context.filesDir, "private_vault").canonicalFile
        val candidate = item.file.canonicalFile
        require(candidate.parentFile == vaultDirectory) { "Invalid vault item." }
        return candidate.delete()
    }

    private fun getOrCreateKey(): java.security.Key {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? java.security.Key)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
