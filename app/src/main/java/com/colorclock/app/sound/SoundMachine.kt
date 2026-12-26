package com.colorclock.app.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import com.colorclock.app.data.SoundMix
import kotlin.concurrent.thread

private const val TAG = "SoundMachine"
private const val BLOCK_SIZE = 2048
private const val RETRY_DELAY_MS = 1000L

/** Plays the noise mix on a background thread, fading in and out. */
class SoundMachine {

    @Volatile
    var mix = SoundMix()

    private val lock = Any()

    // Guarded by lock
    private var isRunning = false
    private var targetLevel = 0f
    private var fadeStep = 0f

    fun play(fadeSeconds: Float) = fadeTo(1f, fadeSeconds)

    fun stop(fadeSeconds: Float) = fadeTo(0f, fadeSeconds)

    private fun fadeTo(level: Float, fadeSeconds: Float) {
        synchronized(lock) {
            targetLevel = level
            fadeStep = 1f / (fadeSeconds * SAMPLE_RATE)
            if (level > 0f && !isRunning) {
                isRunning = true
                thread(name = TAG) { playUntilFadedOut() }
            }
        }
    }

    private fun playUntilFadedOut() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val generator = NoiseGenerator()
        val buffer = FloatArray(BLOCK_SIZE)
        var level = 0f
        var track: AudioTrack? = null

        while (true) {
            val target: Float
            val step: Float
            synchronized(lock) {
                target = targetLevel
                step = fadeStep
                if (target == 0f && level == 0f) isRunning = false
            }
            if (target == 0f && level == 0f) break

            generator.fill(buffer, mix)
            for (i in buffer.indices) {
                level = if (level < target) {
                    minOf(level + step, target)
                } else {
                    maxOf(level - step, target)
                }
                buffer[i] *= perceptualGain(level)
            }

            // The track can die when audio output changes (e.g. a Bluetooth
            // speaker disconnects). Reopen it, so noise lasts all night.
            try {
                val openTrack = track ?: createTrack().also {
                    track = it
                    it.play()
                }
                val written = openTrack.write(
                    buffer, 0, buffer.size, AudioTrack.WRITE_BLOCKING,
                )
                check(written >= 0) { "AudioTrack write error $written" }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Audio output failed, reopening", e)
                track?.release()
                track = null
                Thread.sleep(RETRY_DELAY_MS)
            }
        }
        track?.release()
    }
}

private fun createTrack(): AudioTrack {
    val minBufferBytes = AudioTrack.getMinBufferSize(
        SAMPLE_RATE,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_FLOAT,
    )
    // About 0.2 s: enough to avoid dropouts, sliders still feel responsive
    val bufferBytes = maxOf(minBufferBytes, 4 * BLOCK_SIZE * Float.SIZE_BYTES)

    return AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .build()
        )
        .setBufferSizeInBytes(bufferBytes)
        .build()
}
