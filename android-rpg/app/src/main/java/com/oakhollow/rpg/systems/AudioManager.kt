package com.oakhollow.rpg.systems

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Zero-asset procedural offline audio synthesizer.
 * Pre-generates tiny 11,025 Hz mono PCM sound buffers (~4-8 KB each) in RAM,
 * keeping APK size tiny and eliminating disk I/O stalls on 1 GB RAM devices.
 */
class AudioManager(private var settings: GameSettings) {

    companion object {
        const val SFX_ATTACK = 0
        const val SFX_HIT = 1
        const val SFX_PICKUP = 2
        const val SFX_UI = 3
        const val SFX_QUEST = 4
        const val SFX_LEVEL_UP = 5
        private const val SAMPLE_RATE = 11025
    }

    private val sfxExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val buffers: Array<ShortArray> = arrayOf(
        bakeSweep(480f, 180f, 0.09f),     // Attack whoosh
        bakeSweep(210f, 95f, 0.11f),      // Hit thud
        bakeArpeggio(floatArrayOf(523f, 659f), 0.07f), // Item pickup
        bakeSweep(620f, 540f, 0.04f),     // UI click
        bakeArpeggio(floatArrayOf(440f, 554f, 659f, 880f), 0.09f), // Quest complete
        bakeArpeggio(floatArrayOf(392f, 494f, 587f, 784f), 0.10f)  // Level up
    )

    @Volatile
    private var released = false

    fun updateSettings(newSettings: GameSettings) {
        settings = newSettings
    }

    fun playSfx(sfxId: Int) {
        if (released || settings.muted || settings.sfxVolume <= 0.01f) return
        if (sfxId !in buffers.indices) return
        val pcm = buffers[sfxId]
        val vol = settings.sfxVolume

        sfxExecutor.execute {
            if (released) return@execute
            try {
                val byteSize = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.setVolume(vol)
                track.play()
                val durationMs = (pcm.size * 1000L) / SAMPLE_RATE + 25L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Ignore audio hardware hiccups on low-end devices
            }
        }
    }

    fun release() {
        released = true
        sfxExecutor.shutdownNow()
    }

    private fun bakeSweep(startHz: Float, endHz: Float, durationSec: Float): ShortArray {
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startHz + (endHz - startHz) * t
            val env = 1f - t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            out[i] = (sin(phase) * env * 12000.0).toInt().toShort()
        }
        return out
    }

    private fun bakeArpeggio(notesHz: FloatArray, noteSec: Float): ShortArray {
        val perNote = (SAMPLE_RATE * noteSec).toInt().coerceAtLeast(1)
        val out = ShortArray(perNote * notesHz.size)
        for (n in notesHz.indices) {
            var phase = 0.0
            val freq = notesHz[n]
            for (i in 0 until perNote) {
                val env = 1f - (i.toFloat() / perNote)
                phase += 2.0 * PI * freq / SAMPLE_RATE
                out[n * perNote + i] = (sin(phase) * env * 11000.0).toInt().toShort()
            }
        }
        return out
    }
}
