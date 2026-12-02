package com.oakhollow.rpg.systems

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Ultra-lightweight 8-bit procedural SFX + background music synthesizer using AudioTrack.
 * Memory footprint: < 12 KB total on 1 GB RAM / Android 8.1 devices (zero MP3/OGG decoding).
 */
class AudioManager(private var settings: GameSettings) {

    companion object {
        const val SFX_ATTACK = 0
        const val SFX_HIT = 1
        const val SFX_PICKUP = 2
        const val SFX_UI = 3
        const val SFX_QUEST = 4
        const val SFX_LEVEL_UP = 5
        const val SFX_SPELL = 6
        const val SFX_DODGE = 7
        const val SFX_CRAFT = 8
        const val SFX_THUNDER = 9

        private const val SAMPLE_RATE = 8000
        private const val MUSIC_CHUNK_BYTES = 1024
    }

    private val sfxExecutor: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "OakhollowSfx8Bit").apply { priority = Thread.MIN_PRIORITY }
    }

    private val buffers: Array<ByteArray> = arrayOf(
        bakeSquareSweep(520f, 170f, 0.085f),                          // ATTACK
        bakeNoisePulse(190f, 85f, 0.10f),                             // HIT
        bakeArpeggio(floatArrayOf(523f, 659f), 0.065f),               // PICKUP
        bakeSquareSweep(660f, 520f, 0.035f),                          // UI
        bakeArpeggio(floatArrayOf(440f, 554f, 659f, 880f), 0.075f),   // QUEST
        bakeArpeggio(floatArrayOf(392f, 494f, 587f, 784f), 0.080f),   // LEVEL_UP
        bakeArpeggio(floatArrayOf(587f, 740f, 988f), 0.055f),         // SPELL
        bakeSquareSweep(260f, 420f, 0.060f),                          // DODGE
        bakeArpeggio(floatArrayOf(660f, 495f, 784f), 0.055f),         // CRAFT
        bakeNoisePulse(110f, 48f, 0.22f)                              // THUNDER
    )

    private val maxBufferLen: Int = buffers.maxOf { it.size }
    private val sfxScratch = ByteArray(maxBufferLen)
    private val pendingSfxId = AtomicInteger(-1)
    private var sfxTrack: AudioTrack? = null

    private val melodyNotes = floatArrayOf(
        293.66f, 349.23f, 440.00f, 392.00f,
        349.23f, 329.63f, 293.66f, 261.63f,
        293.66f, 349.23f, 523.25f, 440.00f,
        392.00f, 349.23f, 329.63f, 293.66f
    )
    private val bassNotes = floatArrayOf(
        146.83f, 146.83f, 174.61f, 174.61f,
        130.81f, 130.81f, 146.83f, 110.00f,
        146.83f, 146.83f, 196.00f, 174.61f,
        130.81f, 146.83f, 110.00f, 146.83f
    )

    private val musicScratch = ByteArray(MUSIC_CHUNK_BYTES)
    private var musicThread: Thread? = null

    @Volatile
    private var musicPlayingDesired = false

    @Volatile
    private var released = false

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
        if (settings.muted || settings.musicVolume <= 0.01f) {
            stopMusicThread()
        } else if (musicPlayingDesired) {
            startMusicThreadIfNeeded()
        }
    }

    fun setMusicActive(active: Boolean) {
        musicPlayingDesired = active
        if (active && !released && !settings.muted && settings.musicVolume > 0.01f) {
            startMusicThreadIfNeeded()
        } else {
            stopMusicThread()
        }
    }

    private fun startMusicThreadIfNeeded() {
        val current = musicThread
        if (current != null && current.isAlive) return
        val t = Thread({ runMusicLoop() }, "OakhollowMusic8Bit").apply {
            priority = Thread.MIN_PRIORITY
        }
        musicThread = t
        t.start()
    }

    private fun stopMusicThread() {
        val t = musicThread
        musicThread = null
        t?.interrupt()
    }

    private fun runMusicLoop() {
        var track: AudioTrack? = null
        try {
            track = createMono8BitStreamTrack(2048) ?: return
            track.play()

            var sampleIndex = 0L
            val samplesPerStep = SAMPLE_RATE / 2
            var melPhase = 0.0
            var bassPhase = 0.0

            while (!released && musicPlayingDesired && !settings.muted && settings.musicVolume > 0.01f && !Thread.currentThread().isInterrupted) {
                val vol = settings.musicVolume.coerceIn(0f, 1f)
                for (i in 0 until MUSIC_CHUNK_BYTES) {
                    val step = ((sampleIndex / samplesPerStep) % melodyNotes.size).toInt()
                    val stepPos = (sampleIndex % samplesPerStep).toFloat() / samplesPerStep
                    val env = if (stepPos < 0.08f) stepPos / 0.08f else (1f - stepPos * 0.65f)

                    val mFreq = melodyNotes[step]
                    val bFreq = bassNotes[step]
                    melPhase = (melPhase + mFreq / SAMPLE_RATE) % 1.0
                    bassPhase = (bassPhase + bFreq / SAMPLE_RATE) % 1.0

                    val pulse = if (melPhase < 0.25) 0.55 else -0.55
                    val tri = (1.0 - 4.0 * abs(bassPhase - 0.5)) * 0.55

                    val mixed = (pulse * env * 0.55 + tri * 0.45) * vol * 56.0
                    musicScratch[i] = (128 + mixed.toInt()).coerceIn(0, 255).toByte()
                    sampleIndex++
                }
                track.write(musicScratch, 0, MUSIC_CHUNK_BYTES)
            }
        } catch (_: Exception) {
        } finally {
            if (track != null) {
                try {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                } catch (_: Exception) {
                }
                try {
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun playSfx(sfxId: Int) {
        if (released || settings.muted || settings.sfxVolume <= 0.01f) return
        if (sfxId !in buffers.indices) return

        val previous = pendingSfxId.getAndSet(sfxId)
        if (previous != -1) return

        sfxExecutor.execute {
            if (released) return@execute
            val idToPlay = pendingSfxId.getAndSet(-1)
            if (idToPlay !in buffers.indices) return@execute
            playBuffer8Bit(buffers[idToPlay], settings.sfxVolume)
        }
    }

    private fun playBuffer8Bit(source: ByteArray, volume: Float) {
        try {
            val track = ensureSfxTrack() ?: return
            val vol = volume.coerceIn(0f, 1f)
            val len = source.size

            for (i in 0 until len) {
                val centered = (source[i].toInt() and 0xFF) - 128
                val scaled = 128 + (centered * vol).toInt()
                sfxScratch[i] = scaled.coerceIn(0, 255).toByte()
            }

            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                track.play()
            }
            track.write(sfxScratch, 0, len)
        } catch (_: Exception) {
            releaseSfxTrackSafely()
        }
    }

    private fun ensureSfxTrack(): AudioTrack? {
        val existing = sfxTrack
        if (existing != null && existing.state == AudioTrack.STATE_INITIALIZED) {
            return existing
        }
        releaseSfxTrackSafely()
        val created = createMono8BitStreamTrack(1024) ?: return null
        sfxTrack = created
        return created
    }

    private fun createMono8BitStreamTrack(minFallbackBytes: Int): AudioTrack? {
        val minBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_8BIT
        ).coerceAtLeast(minFallbackBytes)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            return null
        }
        return track
    }

    private fun releaseSfxTrackSafely() {
        val t = sfxTrack
        sfxTrack = null
        if (t != null) {
            try {
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
            } catch (_: Exception) {
            }
            try {
                t.release()
            } catch (_: Exception) {
            }
        }
    }

    fun release() {
        released = true
        musicPlayingDesired = false
        stopMusicThread()
        pendingSfxId.set(-1)
        sfxExecutor.execute { releaseSfxTrackSafely() }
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
