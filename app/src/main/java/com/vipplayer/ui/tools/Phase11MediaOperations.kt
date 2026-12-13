package com.vipplayer.ui.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.math.max

/**
 * Phase 11 local media operations.
 *
 * All source media is selected by the user through the Storage Access Framework.
 * Operations run against app-cache files; callers own and must delete returned files.
 */
object Phase11MediaOperations {

    data class ClipResult(val file: File, val durationUs: Long, val copiedTracks: Int)

    /**
     * Creates a fast, no-reencode MP4 clip by copying supported audio/video samples.
     * The requested range is clamped to the source timeline. Some unusual codecs or
     * containers may not be accepted by Android's MP4 muxer; callers must surface errors.
     */
    fun cutMp4(context: Context, source: Uri, startMs: Long, endMs: Long): ClipResult {
        require(startMs >= 0L && endMs > startMs) { "Choose a valid clip range." }
        val extractor = MediaExtractor()
        val output = File.createTempFile("oplayer_phase11_clip_", ".mp4", context.cacheDir)
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(context, source, null)
            val startUs = startMs * 1_000L
            val endUs = endMs * 1_000L
            val trackMap = mutableMapOf<Int, Int>()
            muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            for (track in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(track)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    val outputTrack = runCatching { muxer.addTrack(format) }.getOrNull()
                    if (outputTrack != null) {
                        trackMap[track] = outputTrack
                        extractor.selectTrack(track)
                    }
                }
            }
            require(trackMap.isNotEmpty()) { "No supported audio or video tracks were found." }
            muxer.start()
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val buffer = ByteBuffer.allocate(16 * 1024 * 1024)
            val info = android.media.MediaCodec.BufferInfo()
            var firstPts = -1L
            var lastPts = 0L
            while (true) {
                val inputTrack = extractor.sampleTrackIndex
                if (inputTrack < 0) break
                val pts = extractor.sampleTime
                if (pts < 0L || pts > endUs) break
                val outputTrack = trackMap[inputTrack]
                if (outputTrack != null) {
                    buffer.clear()
                    val size = extractor.readSampleData(buffer, 0)
                    if (size > 0) {
                        if (firstPts < 0L) firstPts = pts
                        info.set(0, size, (pts - firstPts).coerceAtLeast(0L), extractor.sampleFlags)
                        muxer.writeSampleData(outputTrack, buffer, info)
                        lastPts = pts
                    }
                }
                if (!extractor.advance()) break
            }
            muxer.stop()
            muxer.release()
            muxer = null
            require(output.length() > 0L && lastPts >= firstPts) { "The selected range contains no exportable samples." }
            return ClipResult(output, lastPts - firstPts, trackMap.size)
        } catch (failure: Throwable) {
            output.delete()
            throw failure
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            extractor.release()
        }
    }

    /**
     * Remuxes the selected video's video track with a separately selected audio track.
     * The original video audio is intentionally omitted. A positive offset delays the
     * replacement audio; a negative offset trims its beginning. No source file is changed.
     */
    fun dubMp4(context: Context, videoSource: Uri, audioSource: Uri, audioOffsetMs: Long): File {
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        val output = File.createTempFile("oplayer_phase11_dub_", ".mp4", context.cacheDir)
        var muxer: MediaMuxer? = null
        var started = false
        var completed = false
        try {
            videoExtractor.setDataSource(context, videoSource, null)
            audioExtractor.setDataSource(context, audioSource, null)
            val videoTrack = (0 until videoExtractor.trackCount).firstOrNull {
                videoExtractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: error("The selected video has no video track.")
            val audioTrack = (0 until audioExtractor.trackCount).firstOrNull {
                audioExtractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("The selected audio file has no audio track.")
            val videoFormat = videoExtractor.getTrackFormat(videoTrack)
            val audioFormat = audioExtractor.getTrackFormat(audioTrack)
            val durationUs = runCatching { videoFormat.getLong(MediaFormat.KEY_DURATION) }
                .getOrDefault(Long.MAX_VALUE)
            videoExtractor.selectTrack(videoTrack)
            audioExtractor.selectTrack(audioTrack)
            muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outputVideoTrack = muxer.addTrack(videoFormat)
            val outputAudioTrack = muxer.addTrack(audioFormat)
            muxer.start()
            started = true
            val offsetUs = audioOffsetMs.coerceIn(-30_000L, 30_000L) * 1_000L
            val videoBuffer = ByteBuffer.allocate(16 * 1024 * 1024)
            val audioBuffer = ByteBuffer.allocate(16 * 1024 * 1024)
            val videoInfo = android.media.MediaCodec.BufferInfo()
            val audioInfo = android.media.MediaCodec.BufferInfo()
            var wroteVideo = false
            var wroteAudio = false
            while (true) {
                val videoPts = videoExtractor.sampleTime
                val rawAudioPts = audioExtractor.sampleTime
                val adjustedAudioPts = if (rawAudioPts >= 0L) rawAudioPts + offsetUs else -1L
                val useVideo = videoPts >= 0L && videoPts <= durationUs &&
                    (adjustedAudioPts < 0L || adjustedAudioPts > durationUs || videoPts <= adjustedAudioPts)
                if (useVideo) {
                    videoBuffer.clear()
                    val size = videoExtractor.readSampleData(videoBuffer, 0)
                    if (size < 0) break
                    videoInfo.set(0, size, videoPts, videoExtractor.sampleFlags)
                    muxer.writeSampleData(outputVideoTrack, videoBuffer, videoInfo)
                    wroteVideo = true
                    if (!videoExtractor.advance()) {
                        // Continue draining valid replacement-audio samples after video ends.
                        while (audioExtractor.sampleTime >= 0L) {
                            val pts = audioExtractor.sampleTime + offsetUs
                            if (pts > durationUs) break
                            if (pts >= 0L) {
                                audioBuffer.clear()
                                val audioSize = audioExtractor.readSampleData(audioBuffer, 0)
                                if (audioSize < 0) break
                                audioInfo.set(0, audioSize, pts, audioExtractor.sampleFlags)
                                muxer.writeSampleData(outputAudioTrack, audioBuffer, audioInfo)
                                wroteAudio = true
                            }
                            if (!audioExtractor.advance()) break
                        }
                        break
                    }
                } else if (rawAudioPts >= 0L && adjustedAudioPts <= durationUs) {
                    audioBuffer.clear()
                    val size = audioExtractor.readSampleData(audioBuffer, 0)
                    if (size < 0) break
                    if (adjustedAudioPts >= 0L) {
                        audioInfo.set(0, size, adjustedAudioPts, audioExtractor.sampleFlags)
                        muxer.writeSampleData(outputAudioTrack, audioBuffer, audioInfo)
                        wroteAudio = true
                    }
                    if (!audioExtractor.advance()) {
                        // Remaining video samples still need to be copied.
                        while (videoExtractor.sampleTime >= 0L && videoExtractor.sampleTime <= durationUs) {
                            videoBuffer.clear()
                            val videoSize = videoExtractor.readSampleData(videoBuffer, 0)
                            if (videoSize < 0) break
                            videoInfo.set(0, videoSize, videoExtractor.sampleTime, videoExtractor.sampleFlags)
                            muxer.writeSampleData(outputVideoTrack, videoBuffer, videoInfo)
                            wroteVideo = true
                            if (!videoExtractor.advance()) break
                        }
                        break
                    }
                } else {
                    break
                }
            }
            check(wroteVideo) { "No video samples could be copied." }
            check(wroteAudio) { "No replacement audio samples overlap the selected video timeline." }
            muxer.stop()
            started = false
            muxer.release()
            muxer = null
            check(output.exists() && output.length() > 0L) { "The dubbed MP4 output is empty." }
            completed = true
            return output
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
            if (!completed) output.delete()
        }
    }

    /** Creates a shareable lyric poster PNG. The returned file is caller-owned. */
    fun createLyricsCard(context: Context, title: String, artist: String, lyrics: String): File {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(10, 13, 20))
        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(28, 190, 215)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(72f, 100f, 1008f, 112f), 6f, 6f, accent)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(245, 195, 75)
            textSize = 54f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.LTGRAY
            textSize = 30f
        }
        val lyricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 38f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        canvas.drawText(title.take(34), 78f, 205f, titlePaint)
        canvas.drawText(artist.take(48), 80f, 260f, artistPaint)
        val maxWidth = 900f
        var y = 390f
        lyrics.lines().take(16).forEach { line ->
            val words = line.split(Regex("\\s+"))
            var current = ""
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (lyricPaint.measureText(candidate) > maxWidth && current.isNotEmpty()) {
                    canvas.drawText(current, 80f, y, lyricPaint)
                    y += 62f
                    current = word
                } else current = candidate
            }
            if (current.isNotBlank() && y < 1120f) {
                canvas.drawText(current.take(48), 80f, y, lyricPaint)
                y += 62f
            }
        }
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(100, 115, 130)
            textSize = 22f
        }
        canvas.drawText("MADE WITH O PLAYER", 80f, 1260f, footer)
        val file = File.createTempFile("oplayer_lyrics_card_", ".png", context.cacheDir)
        try {
            FileOutputStream(file).use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "PNG encoding failed." }
            }
        } catch (failure: Throwable) {
            file.delete()
            throw failure
        } finally {
            bitmap.recycle()
        }
        return file
    }
}
