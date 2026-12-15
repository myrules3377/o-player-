package com.vipplayer.ui.voice

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class OfflineVoicePreset(
    val id: Int,
    val name: String,
    val style: String,
    val pitch: Float,
    val speed: Float,
    val tone: Float
)

val offlineVoicePresets = listOf(
    OfflineVoicePreset(1, "Tiny Spark", "Bright & playful", 1.18f, 1.04f, 1.15f),
    OfflineVoicePreset(2, "Soft Angel", "Soft & airy", 1.12f, 0.98f, 0.82f),
    OfflineVoicePreset(3, "Little Robot", "Digital character", 1.08f, 1.00f, 1.55f),
    OfflineVoicePreset(4, "Chipmunk Pop", "High & lively", 1.32f, 1.12f, 1.20f),
    OfflineVoicePreset(5, "Story Kid", "Youthful style", 1.14f, 1.02f, 0.95f),
    OfflineVoicePreset(6, "Deep Hero", "Deep & bold", 0.78f, 0.96f, 1.05f),
    OfflineVoicePreset(7, "Giant", "Very deep", 0.70f, 0.90f, 1.18f),
    OfflineVoicePreset(8, "Warm Narrator", "Warm & steady", 0.94f, 0.98f, 0.90f),
    OfflineVoicePreset(9, "Cinematic", "Low cinematic", 0.86f, 0.92f, 1.12f),
    OfflineVoicePreset(10, "Villain", "Dark character", 0.82f, 0.94f, 1.35f),
    OfflineVoicePreset(11, "Cartoon Bounce", "Bouncy cartoon", 1.24f, 1.10f, 1.28f),
    OfflineVoicePreset(12, "Funny Duck", "Nasal comic", 1.20f, 1.02f, 1.48f),
    OfflineVoicePreset(13, "Alien", "Otherworldly", 1.06f, 0.96f, 1.72f),
    OfflineVoicePreset(14, "Space Radio", "Radio effect", 0.98f, 1.00f, 1.85f),
    OfflineVoicePreset(15, "Dream Echo", "Dreamy & slow", 0.96f, 0.88f, 0.78f),
    OfflineVoicePreset(16, "Calm Sage", "Calm & gentle", 0.92f, 0.92f, 0.84f),
    OfflineVoicePreset(17, "Sports Hype", "Fast & energetic", 1.06f, 1.12f, 1.08f),
    OfflineVoicePreset(18, "Monster Lite", "Rough character", 0.76f, 0.90f, 1.65f),
    OfflineVoicePreset(19, "Synth Wave", "Electronic", 1.02f, 1.00f, 1.95f),
    OfflineVoicePreset(20, "Mystic", "Airy fantasy", 1.10f, 0.94f, 0.72f),
    OfflineVoicePreset(21, "Nova Boy", "Clear youthful character", 1.16f, 1.02f, 1.08f),
    OfflineVoicePreset(22, "Velvet Hero", "Warm confident narration", 0.88f, 0.98f, 0.96f),
    OfflineVoicePreset(23, "Turbo Toon", "Energetic playful character", 1.28f, 1.08f, 1.22f)
)

/**
 * Offline PCM-WAV processor. Supports uncompressed PCM 16-bit WAV files.
 * Pitch and speed are changed together by resampling; tone adds a subtle
 * saturating colour. This is DSP, not neural voice cloning or speech synthesis.
 */
object OfflineVoiceProcessor {
    fun processWav(input: ByteArray, preset: OfflineVoicePreset): ByteArray {
        require(input.size >= 44) { "Audio file is too small to be a WAV file." }
        val buffer = ByteBuffer.wrap(input).order(ByteOrder.LITTLE_ENDIAN)
        require(String(input, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(input, 8, 4, Charsets.US_ASCII) == "WAVE") { "Choose a WAV audio file." }

        var offset = 12
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var audioFormat = 0
        var dataOffset = -1
        var dataLength = 0
        while (offset + 8 <= input.size) {
            val chunkId = String(input, offset, 4, Charsets.US_ASCII)
            val chunkSize = buffer.getInt(offset + 4).toLong() and 0xffffffffL
            val start = offset + 8
            if (chunkSize > Int.MAX_VALUE || start.toLong() + chunkSize > input.size) break
            when (chunkId) {
                "fmt " -> if (chunkSize >= 16) {
                    audioFormat = buffer.getShort(start).toInt() and 0xffff
                    channels = buffer.getShort(start + 2).toInt() and 0xffff
                    sampleRate = buffer.getInt(start + 4)
                    bitsPerSample = buffer.getShort(start + 14).toInt() and 0xffff
                }
                "data" -> { dataOffset = start; dataLength = chunkSize.toInt(); break }
            }
            offset = start + chunkSize.toInt() + (chunkSize.toInt() and 1)
        }
        require(audioFormat == 1 && bitsPerSample == 16 && channels in 1..2 && sampleRate > 0) {
            "Only PCM 16-bit mono or stereo WAV is supported in this offline version."
        }
        require(dataOffset >= 0 && dataLength >= channels * 2) { "WAV audio data was not found." }

        val frames = dataLength / (channels * 2)
        val step = (preset.pitch * preset.speed).coerceIn(0.65f, 1.45f)
        val outputFrames = max(1, (frames / step).toInt())
        require(outputFrames.toLong() * channels * 2L < Int.MAX_VALUE - 44) { "Audio is too long to process in one pass." }
        val pcm = ByteArray(outputFrames * channels * 2)
        val out = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (frame in 0 until outputFrames) {
            val sourcePosition = frame * step
            val leftIndex = min(frames - 1, sourcePosition.toInt())
            val rightIndex = min(frames - 1, leftIndex + 1)
            val fraction = sourcePosition - leftIndex
            for (channel in 0 until channels) {
                val a = buffer.getShort(dataOffset + (leftIndex * channels + channel) * 2).toFloat()
                val b = buffer.getShort(dataOffset + (rightIndex * channels + channel) * 2).toFloat()
                var sample = a + (b - a) * fraction
                val drive = 1f + (preset.tone.coerceIn(0.7f, 2f) - 1f) * 0.7f
                sample = (sample * drive).coerceIn(-32768f, 32767f)
                out.putShort(sample.toInt().toShort())
            }
        }

        val output = ByteArrayOutputStream(44 + pcm.size)
        fun writeAscii(value: String) = output.write(value.toByteArray(Charsets.US_ASCII))
        fun writeInt(value: Int) {
            output.write(value and 255); output.write((value ushr 8) and 255)
            output.write((value ushr 16) and 255); output.write((value ushr 24) and 255)
        }
        fun writeShort(value: Int) { output.write(value and 255); output.write((value ushr 8) and 255) }
        writeAscii("RIFF"); writeInt(36 + pcm.size); writeAscii("WAVE")
        writeAscii("fmt "); writeInt(16); writeShort(1); writeShort(channels)
        writeInt(sampleRate); writeInt(sampleRate * channels * 2); writeShort(channels * 2); writeShort(16)
        writeAscii("data"); writeInt(pcm.size); output.write(pcm)
        return output.toByteArray()
    }
}
