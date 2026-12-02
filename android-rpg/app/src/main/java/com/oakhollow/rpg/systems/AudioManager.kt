package com.oakhollow.rpg.systems

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.sin

/**
 * Ultra-lightweight 8-bit procedural sound effect synthesizer using AudioTrack.
 *
 * Memory optimizations for 1 GB RAM / Android 8.1 (API 27) devices:
 * - Uses unsigned 8-bit PCM (ENCODING_PCM_8BIT) at 8,000 Hz mono (~0.3-2.4 KB per SFX, < 8 KB total).
 * - Reuses a single persistent MODE_STREAM AudioTrack and a single pre-allocated scratch ByteArray
 *   on one worker thread so rapid combat/UI triggers cause zero heap churn or native track leaks.
 */
class AudioManager(private var settings: GameSettings) {

    companion object {
        const val SFX_ATTACK = 0
        const val SFX_HIT = 1
        const val SFX_PICKUP = 2
        const val SFX_UI = 3
        const val SFX_QUEST = 4
        const val SFX_LEVEL_UP = 5

        private const val SAMPLE_RATE = 8000
    }

    private val sfxExecutor: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "OakhollowAudio8Bit").apply { priority = Thread.MIN_PRIORITY }
    }

    // All 6 procedural 8-bit SFX buffers together occupy under 8 KB in RAM.
    private val buffers: Array<ByteArray> = arrayOf(
        bakeSquareSweep(520f, 170f, 0.085f),                  // SFX_ATTACK
        bakeNoisePulse(190f, 85f, 0.10f),                     // SFX_HIT
        bakeArpeggio(floatArrayOf(523f, 659f), 0.065f),       // SFX_PICKUP
        bakeSquareSweep(660f, 520f, 0.035f),                  // SFX_UI
        bakeArpeggio(floatArrayOf(440f, 554f, 659f, 880f), 0.075f), // SFX_QUEST
        bakeArpeggio(floatArrayOf(392f, 494f, 587f, 784f), 0.080f)  // SFX_LEVEL_UP
    )

    // Pre-allocated scratch buffer sized to largest SFX so playSfx allocates 0 bytes.
    private val maxBufferLen: Int = buffers.maxOf { it.size }
    private val scratchBuffer = ByteArray(maxBufferLen)

    // Coalesces rapid triggers to avoid audio queue lag on low-end CPUs.
    private val pendingSfxId = AtomicInteger(-1)
    private var sharedTrack: AudioTrack? = null

    @Volatile
    private var released = false

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
    }

    fun playSfx(sfxId: Int) {
        if (released || settings.muted || settings.sfxVolume <= 0.01f) return
        if (sfxId !in buffers.indices) return

        val previous = pendingSfxId.getAndSet(sfxId)
        if (previous != -1) return // Worker is already scheduled to play latest queued SFX

        sfxExecutor.execute {
            if (released) return@execute
            val idToPlay = pendingSfxId.getAndSet(-1)
            if (idToPlay !in buffers.indices) return@execute
            playBuffer8Bit(buffers[idToPlay], settings.sfxVolume)
        }
    }

    private fun playBuffer8Bit(source: ByteArray, volume: Float) {
        try {
            val track = ensureTrack() ?: return
            val vol = volume.coerceIn(0f, 1f)
            val len = source.size

            // Scale unsigned 8-bit PCM around 128 center into pre-allocated scratchBuffer.
            for (i in 0 until len) {
                val centered = (source[i].toInt() and 0xFF) - 128
                val scaled = 128 + (centered * vol).toInt()
                scratchBuffer[i] = scaled.coerceIn(0, 255).toByte()
            }

            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                track.play()
            }
            track.write(scratchBuffer, 0, len)
        } catch (_: Exception) {
            releaseTrackSafely()
        }
    }

    private fun ensureTrack(): AudioTrack? {
        val existing = sharedTrack
        if (existing != null && existing.state == AudioTrack.STATE_INITIALIZED) {
            return existing
        }
        releaseTrackSafely()

        val minBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_8BIT
        ).coerceAtLeast(1024)

        val created = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_8BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        if (created.state != AudioTrack.STATE_INITIALIZED) {
            created.release()
            return null
        }
        sharedTrack = created
        return created
    }

    private fun releaseTrackSafely() {
        val t = sharedTrack
        sharedTrack = null
        if (t != null) {
            try {
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    t.stop()
                }
            } catch (_: Exception) {
                // Ignore stop errors during teardown
            }
            try {
                t.release()
            } catch (_: Exception) {
                // Ignore release errors
            }
        }
    }

    fun release() {
        released = true
        pendingSfxId.set(-1)
        sfxExecutor.execute { releaseTrackSafely() }
        sfxExecutor.shutdown()
    }

    private fun bakeSquareSweep(startHz: Float, endHz: Float, durationSec: Float): ByteArray {
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val out = ByteArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startHz + (endHz - startHz) * t
            val env = 1f - t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val wave = if (sin(phase) >= 0.0) 1.0 else -1.0
            val sample = (128.0 + wave * env * 96.0).toInt().coerceIn(0, 255)
            out[i] = sample.toByte()
        }
        return out
    }

    private fun bakeNoisePulse(startHz: Float, endHz: Float, durationSec: Float): ByteArray {
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val out = ByteArray(count)
        var phase = 0.0
        var lfsr = 0x5A3D
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startHz + (endHz - startHz) * t
            val env = 1f - t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            // Lightweight deterministic LFSR bit-noise mixed with low square punch
            val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3)) and 1
            lfsr = (lfsr shr 1) or (bit shl 14)
            val noise = if (bit == 1) 0.5 else -0.5
            val punch = if (sin(phase) >= 0.0) 0.5 else -0.5
            val sample = (128.0 + (noise + punch) * env * 102.0).toInt().coerceIn(0, 255)
            out[i] = sample.toByte()
        }
        return out
    }

    private fun bakeArpeggio(notesHz: FloatArray, noteSec: Float): ByteArray {
        val perNote = (SAMPLE_RATE * noteSec).toInt().coerceAtLeast(1)
        val out = ByteArray(perNote * notesHz.size)
        for (n in notesHz.indices) {
            var phase = 0.0
            val freq = notesHz[n]
            for (i in 0 until perNote) {
                val env = 1f - (i.toFloat() / perNote)
                phase += 2.0 * PI * freq / SAMPLE_RATE
                val wave = if (sin(phase) >= 0.0) 0.85 else -0.85
                val sample = (128.0 + wave * env * 96.0).toInt().coerceIn(0, 255)
                out[n * perNote + i] = sample.toByte()
            }
        }
        return out
    }
}
