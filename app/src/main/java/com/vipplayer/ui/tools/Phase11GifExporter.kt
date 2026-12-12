package com.vipplayer.ui.tools

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/** Dependency-free GIF89a exporter. Samples at 5 fps and reduces frames to 480px width. */
object Phase11GifExporter {
    fun export(context: Context, source: Uri, startMs: Long, endMs: Long): File {
        require(startMs >= 0 && endMs > startMs && endMs - startMs <= 30_000) { "GIF range must be 1–30 seconds." }
        val retriever = MediaMetadataRetriever()
        val output = File.createTempFile("oplayer_status_", ".gif", context.cacheDir)
        try {
            retriever.setDataSource(context, source)
            val width = 480
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 854
            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 480
            val height = (width.toFloat() * rawHeight / rawWidth).toInt().coerceIn(1, 854)
            FileOutputStream(output).buffered().use { stream ->
                stream.write("GIF89a".toByteArray(Charsets.US_ASCII))
                le16(stream, width); le16(stream, height)
                stream.write(0xF7); stream.write(0); stream.write(0)
                for (i in 0..255) {
                    stream.write(((i shr 5) and 7) * 255 / 7)
                    stream.write(((i shr 2) and 7) * 255 / 7)
                    stream.write((i and 3) * 255 / 3)
                }
                stream.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B, 0x4E, 0x45, 0x54, 0x53, 0x43, 0x41, 0x50, 0x45, 0x32, 0x2E, 0x30, 0x03, 0x01, 0x00, 0x00, 0x00))
                var frameCount = 0
                var time = startMs
                while (time < endMs) {
                    val bitmap = retriever.getFrameAtTime(time * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: error("Unable to decode a video frame.")
                    val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
                    if (scaled !== bitmap) bitmap.recycle()
                    val pixels = IntArray(width * height)
                    scaled.getPixels(pixels, 0, width, 0, 0, width, height)
                    scaled.recycle()
                    val indexed = ByteArray(pixels.size)
                    for (i in pixels.indices) {
                        val color = pixels[i]
                        indexed[i] = (((((color shr 16) and 255) shr 5) shl 5) or ((((color shr 8) and 255) shr 5) shl 2) or ((color and 255) shr 6)).toByte()
                    }
                    stream.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x00, 0x04, 0x00, 0x00, 0x00))
                    stream.write(0x2C); le16(stream, 0); le16(stream, 0); le16(stream, width); le16(stream, height); stream.write(0)
                    stream.write(8)
                    writeSubBlocks(stream, lzw(indexed))
                    frameCount++
                    time += 200
                }
                require(frameCount > 0) { "No GIF frames were generated." }
                stream.write(0x3B)
            }
            return output
        } catch (t: Throwable) {
            output.delete()
            throw t
        } finally {
            retriever.release()
        }
    }

    private fun le16(out: java.io.OutputStream, value: Int) {
        out.write(value and 255); out.write((value shr 8) and 255)
    }

    private fun writeSubBlocks(out: java.io.OutputStream, bytes: ByteArray) {
        var offset = 0
        while (offset < bytes.size) {
            val size = minOf(255, bytes.size - offset)
            out.write(size); out.write(bytes, offset, size); offset += size
        }
        out.write(0)
    }

    private fun lzw(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        var bitBuffer = 0
        var bitCount = 0
        var codeSize = 9
        var nextCode = 258
        val clear = 256
        val end = 257
        fun emit(code: Int) {
            bitBuffer = bitBuffer or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                out.write(bitBuffer and 255)
                bitBuffer = bitBuffer ushr 8
                bitCount -= 8
            }
        }
        val dictionary = HashMap<Int, Int>(4096)
        emit(clear)
        if (input.isEmpty()) {
            emit(end)
        } else {
            var prefix = input[0].toInt() and 255
            for (i in 1 until input.size) {
                val next = input[i].toInt() and 255
                val key = (prefix shl 8) or next
                val found = dictionary[key]
                if (found != null) prefix = found
                else {
                    emit(prefix)
                    if (nextCode < 4096) {
                        dictionary[key] = nextCode++
                        if (nextCode == (1 shl codeSize) && codeSize < 12) codeSize++
                    } else {
                        emit(clear); dictionary.clear(); codeSize = 9; nextCode = 258
                    }
                    prefix = next
                }
            }
            emit(prefix); emit(end)
        }
        if (bitCount > 0) out.write(bitBuffer and 255)
        return out.toByteArray()
    }
}
