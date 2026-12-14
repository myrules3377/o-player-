@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.vipplayer.ui.tools

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sqrt

private const val OUTPUT_WIDTH = 720
private const val OUTPUT_HEIGHT = 1280

/**
 * Creates an MP4 slideshow from selected images and an optional looping soundtrack.
 * Images are staged in app cache; source media is never modified.
 */
suspend fun renderPhotoSlideshow(
    context: Context,
    photos: List<Uri>,
    soundtrack: Uri?,
    secondsPerPhoto: Long = 3L
): Uri = withContext(Dispatchers.IO) {
    require(photos.isNotEmpty()) { "Select at least one photo." }
    require(photos.size <= 50) { "Select no more than 50 photos." }
    require(secondsPerPhoto in 1L..8L) { "Photo duration must be 1–8 seconds." }
    val items = photos.map { uri ->
        EditedMediaItem.Builder(
            MediaItem.Builder().setUri(uri).setImageDurationMs(secondsPerPhoto * 1_000L).build()
        ).setFrameRate(30).build()
    }
    val videoSequence = EditedMediaItemSequence.withVideoFrom(items)
    val sequences = mutableListOf(videoSequence)
    if (soundtrack != null) {
        val audioItem = EditedMediaItem.Builder(
            MediaItem.Builder().setUri(soundtrack).build()
        ).build()
        sequences += EditedMediaItemSequence.withAudioFrom(listOf(audioItem))
            .buildUpon().setIsLooping(true).build()
    }
    val composition = Composition.Builder(sequences).build()
    val output = File(context.cacheDir, "o_player_slideshow_${System.currentTimeMillis()}.mp4")
    exportComposition(context, composition, output)
    publishVideo(context, output, "OPlayer_Slideshow_${System.currentTimeMillis()}.mp4")
}

/**
 * Converts a video's audio track to an AAC M4A file entirely on-device.
 * Media3 decodes the source track and re-encodes it as AAC; the source video is never modified.
 */
suspend fun extractAudioFromVideo(context: Context, source: Uri): Uri = withContext(Dispatchers.IO) {
    val probe = android.media.MediaExtractor()
    try {
        probe.setDataSource(context, source, null)
        val hasAudio = (0 until probe.trackCount).any { index ->
            probe.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        }
        require(hasAudio) { "The selected video does not contain an audio track." }
    } finally {
        probe.release()
    }

    val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(source)).build()
    val audioSequence = EditedMediaItemSequence.withAudioFrom(listOf(audioItem))
    val composition = Composition.Builder(audioSequence).build()
    val output = File(context.cacheDir, "o_player_audio_${System.currentTimeMillis()}.m4a")
    exportComposition(context, composition, output)
    publishAudio(context, output, "OPlayer_Audio_${System.currentTimeMillis()}.m4a")
}

private fun publishAudio(context: Context, source: File, name: String): Uri {
    val values = ContentValues().apply {
        put(MediaStore.Audio.Media.DISPLAY_NAME, name)
        put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/O Player")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
    }
    val destination = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Could not create the audio export in Music/O Player.")
    try {
        context.contentResolver.openOutputStream(destination)?.use { output ->
            source.inputStream().use { input -> input.copyTo(output) }
        } ?: error("Audio export stream is unavailable.")
        if (Build.VERSION.SDK_INT >= 29) {
            context.contentResolver.update(
                destination,
                ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) },
                null,
                null
            )
        }
        return destination
    } catch (error: Throwable) {
        context.contentResolver.delete(destination, null, null)
        throw error
    } finally {
        source.delete()
    }
}

/**
 * Makes a short silent boomerang by sampling frames, then rendering the frames forward and backward.
 * The bounded 6-second / 10-fps input limit protects low-memory devices.
 */
suspend fun renderBoomerang(context: Context, source: Uri): Uri = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    val staging = File(context.cacheDir, "o_player_boomerang_${System.currentTimeMillis()}").apply { mkdirs() }
    try {
        retriever.setDataSource(context, source)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            ?: error("Video duration is unavailable.")
        require(durationMs >= 500L) { "Video is too short." }
        val clipMs = durationMs.coerceAtMost(6_000L)
        val frameStepMs = 100L
        val forward = mutableListOf<File>()
        var time = 0L
        while (time < clipMs) {
            val bitmap = retriever.getFrameAtTime(time * 1_000L, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: error("Could not decode frame at ${time} ms.")
            val frameFile = File(staging, "frame_${forward.size}.jpg")
            frameFile.outputStream().use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)) { "Frame encoding failed." }
            }
            bitmap.recycle()
            forward += frameFile
            time += frameStepMs
        }
        require(forward.size >= 5) { "Not enough frames for a smooth loop." }
        val ordered = forward + forward.dropLast(1).drop(1).asReversed()
        val imageItems = ordered.map { frame ->
            EditedMediaItem.Builder(
                MediaItem.Builder().setUri(Uri.fromFile(frame)).setImageDurationMs(frameStepMs).build()
            ).setFrameRate(10).build()
        }
        val composition = Composition.Builder(EditedMediaItemSequence.withVideoFrom(imageItems)).build()
        val output = File(context.cacheDir, "o_player_boomerang_${System.currentTimeMillis()}.mp4")
        exportComposition(context, composition, output)
        publishVideo(context, output, "OPlayer_Boomerang_${System.currentTimeMillis()}.mp4")
    } finally {
        retriever.release()
        staging.deleteRecursively()
    }
}

/**
 * Decodes actual PCM audio and generates a time-synchronised spectrum animation.
 * Audio is retained as the MP4 soundtrack; generated frames are bounded to 30 seconds.
 */
suspend fun renderMusicSpectrum(context: Context, audio: Uri): Uri = withContext(Dispatchers.IO) {
    val durationMs = readDurationMs(context, audio)
    require(durationMs in 1_000L..30_000L) { "Choose an audio file between 1 and 30 seconds." }
    val spectrum = decodeSpectrum(context, audio, durationMs)
    require(spectrum.isNotEmpty()) { "Audio decoder returned no PCM samples." }
    val staging = File(context.cacheDir, "o_player_spectrum_${System.currentTimeMillis()}").apply { mkdirs() }
    try {
        val frameDurationMs = 100L
        val frameCount = (durationMs / frameDurationMs).toInt().coerceIn(1, 300)
        val frameFiles = (0 until frameCount).map { index ->
            val bins = spectrum[(index * spectrum.size / frameCount).coerceIn(0, spectrum.lastIndex)]
            val bitmap = drawSpectrumFrame(bins, index * frameDurationMs, durationMs)
            val file = File(staging, "spectrum_${index}.jpg")
            file.outputStream().use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)) { "Spectrum frame encoding failed." }
            }
            bitmap.recycle()
            file
        }
        val imageItems = frameFiles.map { frame ->
            EditedMediaItem.Builder(
                MediaItem.Builder().setUri(Uri.fromFile(frame)).setImageDurationMs(frameDurationMs).build()
            ).setFrameRate(10).build()
        }
        val videoSequence = EditedMediaItemSequence.withVideoFrom(imageItems)
        val audioItem = EditedMediaItem.Builder(
            MediaItem.Builder().setUri(audio).build()
        ).build()
        val audioSequence = EditedMediaItemSequence.withAudioFrom(listOf(audioItem))
        val composition = Composition.Builder(videoSequence, audioSequence).build()
        val output = File(context.cacheDir, "o_player_spectrum_${System.currentTimeMillis()}.mp4")
        exportComposition(context, composition, output)
        publishVideo(context, output, "OPlayer_Music_Spectrum_${System.currentTimeMillis()}.mp4")
    } finally {
        staging.deleteRecursively()
    }
}

private suspend fun exportComposition(context: Context, composition: Composition, output: File) {
    output.parentFile?.mkdirs()
    withContext(Dispatchers.Main) {
      suspendCancellableCoroutine<Unit> { continuation ->
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (continuation.isActive) continuation.resume(Unit)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: androidx.media3.transformer.ExportException
                ) {
                    if (continuation.isActive) continuation.resumeWithException(exportException)
                }
            })
            .build()
        continuation.invokeOnCancellation { runCatching { transformer.cancel() } }
        try {
            transformer.start(composition, output.absolutePath)
        } catch (error: Throwable) {
            if (continuation.isActive) continuation.resumeWithException(error)
        }
      }
    }
    check(output.exists() && output.length() > 1_024L) { "MP4 export produced no usable output." }
}

private fun publishVideo(context: Context, source: File, name: String): Uri {
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, name)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/O Player")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
    }
    val destination = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Could not create Gallery output.")
    try {
        context.contentResolver.openOutputStream(destination)?.use { output ->
            source.inputStream().use { input -> input.copyTo(output) }
        } ?: error("Gallery output stream is unavailable.")
        if (Build.VERSION.SDK_INT >= 29) {
            context.contentResolver.update(
                destination,
                ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) },
                null,
                null
            )
        }
        return destination
    } catch (error: Throwable) {
        context.contentResolver.delete(destination, null, null)
        throw error
    } finally {
        source.delete()
    }
}

private fun readDurationMs(context: Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            ?: error("Audio duration is unavailable.")
    } finally {
        retriever.release()
    }
}

/** Returns up to 300 FFT magnitude frames, each containing 24 frequency bands. */
private fun decodeSpectrum(context: Context, uri: Uri, maxDurationMs: Long): List<FloatArray> {
    val extractor = MediaExtractor()
    var decoder: MediaCodec? = null
    val frames = mutableListOf<FloatArray>()
    val window = ShortArray(512)
    var windowCount = 0
    var decodedSamples = 0L
    var inputEnded = false
    var outputEnded = false
    try {
        extractor.setDataSource(context, uri, null)
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: error("No audio track found.")
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: error("Audio format is unknown.")
        decoder = MediaCodec.createDecoderByType(mime)
        decoder.configure(format, null, null, 0)
        decoder.start()
        val info = MediaCodec.BufferInfo()
        val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).toLong()
        val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
        val maxSamples = maxDurationMs * sampleRate / 1_000L
        while (!outputEnded && decodedSamples < maxSamples) {
            if (!inputEnded) {
                val inputIndex = decoder.dequeueInputBuffer(10_000)
                if (inputIndex >= 0) {
                    val input = decoder.getInputBuffer(inputIndex) ?: error("Audio decoder input unavailable.")
                    input.clear()
                    val size = extractor.readSampleData(input, 0)
                    if (size < 0 || extractor.sampleTime < 0L || extractor.sampleTime >= maxDurationMs * 1_000L) {
                        decoder.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputEnded = true
                    } else {
                        decoder.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, extractor.sampleFlags)
                        extractor.advance()
                    }
                }
            }
            when (val outputIndex = decoder.dequeueOutputBuffer(info, 10_000)) {
                MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                else -> if (outputIndex >= 0) {
                    val output = decoder.getOutputBuffer(outputIndex)
                    if (output != null && info.size > 0) {
                        output.position(info.offset)
                        output.limit(info.offset + info.size)
                        output.order(ByteOrder.LITTLE_ENDIAN)
                        while (output.remaining() >= 2 * channelCount) {
                            var mixed = 0
                            repeat(channelCount) { mixed += output.short.toInt() }
                            window[windowCount++] = (mixed / channelCount).toShort()
                            decodedSamples++
                            if (windowCount == window.size) {
                                frames += calculateSpectrum(window)
                                windowCount = 0
                            }
                        }
                    }
                    outputEnded = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    decoder.releaseOutputBuffer(outputIndex, false)
                }
            }
        }
        if (windowCount > 0) frames += calculateSpectrum(window.copyOf(windowCount).copyOf(512))
    } finally {
        runCatching { decoder?.stop() }
        runCatching { decoder?.release() }
        extractor.release()
    }
    return frames
}

private fun calculateSpectrum(samples: ShortArray): FloatArray {
    val bands = 24
    val result = FloatArray(bands)
    val n = samples.size
    for (band in 0 until bands) {
        val frequency = band + 1
        var real = 0.0
        var imaginary = 0.0
        for (i in samples.indices) {
            val hann = 0.5 - 0.5 * cos(2.0 * PI * i / (n - 1).coerceAtLeast(1))
            val value = samples[i].toDouble() / 32768.0 * hann
            val angle = 2.0 * PI * frequency * i / n
            real += value * cos(angle)
            imaginary -= value * kotlin.math.sin(angle)
        }
        result[band] = (sqrt(real * real + imaginary * imaginary) / n * 10.0).toFloat().coerceIn(0f, 1f)
    }
    return result
}

private fun drawSpectrumFrame(bands: FloatArray, timeMs: Long, durationMs: Long): Bitmap {
    val bitmap = Bitmap.createBitmap(OUTPUT_WIDTH, OUTPUT_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.rgb(8, 12, 24))
    val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(16, 35, 58) }
    canvas.drawCircle(OUTPUT_WIDTH / 2f, OUTPUT_HEIGHT / 2f, 420f, glow)
    val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 44f
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
    }
    canvas.drawText("O PLAYER", 52f, 110f, title)
    val subtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.LTGRAY
        textSize = 23f
    }
    canvas.drawText("MUSIC SPECTRUM", 54f, 151f, subtitle)
    val centerY = OUTPUT_HEIGHT * .54f
    val barWidth = 18f
    val gap = 9f
    val total = bands.size * (barWidth + gap) - gap
    val startX = (OUTPUT_WIDTH - total) / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    bands.forEachIndexed { index, value ->
        val height = 34f + value * 470f
        paint.color = if (index % 3 == 0) android.graphics.Color.rgb(255, 194, 72)
        else android.graphics.Color.rgb(42, 211, 235)
        val left = startX + index * (barWidth + gap)
        canvas.drawRoundRect(RectF(left, centerY - height / 2f, left + barWidth, centerY + height / 2f), 9f, 9f, paint)
    }
    val progress = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(42, 211, 235) }
    canvas.drawRoundRect(
        RectF(52f, OUTPUT_HEIGHT - 105f, 52f + (OUTPUT_WIDTH - 104f) * (timeMs.toFloat() / durationMs.coerceAtLeast(1L)), OUTPUT_HEIGHT - 96f),
        5f, 5f, progress
    )
    return bitmap
}
