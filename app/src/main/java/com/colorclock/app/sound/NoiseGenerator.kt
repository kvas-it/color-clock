package com.colorclock.app.sound

import com.colorclock.app.data.SoundMix
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

const val SAMPLE_RATE = 44100

// Loud enough for a phone speaker without maxing out the device volume
private const val OUTPUT_GAIN = 2f

/**
 * Synthesizes an endless mix of white noise, brown noise and ocean waves.
 *
 * The scale factors bring all three to a similar loudness.
 */
class NoiseGenerator(private val random: Random = Random.Default) {

    private val waves = OceanWaves(random)
    private val toneControl = ToneControl()
    private val whiteDrift = VolumeDrift(random)
    private val brownDrift = VolumeDrift(random)
    private val wavesDrift = VolumeDrift(random)
    private var brown = 0f

    fun fill(buffer: FloatArray, mix: SoundMix) {
        val volume = perceptualGain(mix.volume)
        val whiteGain = perceptualGain(mix.white) * volume
        val brownGain = perceptualGain(mix.brown) * volume
        val wavesGain = perceptualGain(mix.waves) * volume

        toneControl.setTone(mix.tone)

        for (i in buffer.indices) {
            val sample = nextWhite() * 0.26f * whiteGain * whiteDrift.next() +
                nextBrown() * 2.6f * brownGain * brownDrift.next() +
                waves.next() * 1.1f * wavesGain * wavesDrift.next()
            // tanh rounds off rare peaks above 1 instead of clipping them
            buffer[i] = tanh(OUTPUT_GAIN * toneControl.apply(sample))
        }
    }

    private fun nextWhite() = random.nextFloat() * 2f - 1f

    // Integrated white noise, leaky so that it doesn't drift away from zero
    private fun nextBrown(): Float {
        brown = (brown + 0.02f * nextWhite()) / 1.02f
        return brown
    }
}

/**
 * Slowly wanders between random volume levels, so that a steady noise sounds
 * less monotonous. Each channel has its own, so the balance shifts too.
 */
private class VolumeDrift(private val random: Random) {

    private var position = 0
    private var length = 0
    private var start = 0f
    private var end = randomLevel()

    fun next(): Float {
        if (position >= length) {
            position = 0
            length = random.secondsInSamples(5f, 15f)
            start = end
            end = randomLevel()
        }
        val progress = position.toFloat() / length
        position++
        val eased = progress * progress * (3f - 2f * progress)
        return start + (end - start) * eased
    }

    // Up to about 4 dB quieter: noticeable, but not distracting
    private fun randomLevel() = random.between(0.65f, 1f)
}

/**
 * Low-pass filtered noise that swells and recedes. Both the volume and the
 * filter follow the swell: waves get brighter as they break. Each wave has a
 * random length, height and shape, so the rhythm doesn't feel mechanical.
 */
private class OceanWaves(private val random: Random) {

    private var position = 0
    private var length = 1
    private var height = 0f
    private var peak = 0.35f
    private var filteredOnce = 0f
    private var filtered = 0f

    fun next(): Float {
        if (position >= length) startNewWave()
        val swell = height * swellShape(position.toFloat() / length)
        position++

        val white = random.nextFloat() * 2f - 1f
        val smoothing = 0.05f + 0.2f * swell * swell
        // Filter twice: a single pass leaves enough highs to sound hissy
        filteredOnce += smoothing * (white - filteredOnce)
        filtered += smoothing * (filteredOnce - filtered)
        return filtered * (0.2f + 0.8f * swell)
    }

    private fun startNewWave() {
        position = 0
        length = random.secondsInSamples(6f, 16f)
        height = random.between(0.45f, 1f)
        peak = random.between(0.25f, 0.45f)
    }

    // Goes 0 -> 1 -> 0, rising faster than it recedes
    private fun swellShape(progress: Float): Float {
        val angle = if (progress < peak) {
            progress / peak
        } else {
            (1f - progress) / (1f - peak)
        }
        val s = sin(angle * PI.toFloat() / 2f)
        return s * s
    }
}

/**
 * Splits the sound at about 1 kHz and turns down one of the halves: highs for
 * a darker tone, lows for a brighter one. Never boosts, to avoid clipping.
 */
private class ToneControl {

    private val smoothing = 1f - exp(-2f * PI.toFloat() * 1000f / SAMPLE_RATE)
    private val maxCutDb = 18f
    private var lowGain = 1f
    private var highGain = 1f
    private var low = 0f

    fun setTone(tone: Float) {
        val tilt = 2f * tone - 1f // -1 is darkest, 1 brightest
        highGain = decibelsToGain(maxCutDb * minOf(tilt, 0f))
        lowGain = decibelsToGain(-maxCutDb * maxOf(tilt, 0f))
    }

    fun apply(sample: Float): Float {
        low += smoothing * (sample - low)
        return low * lowGain + (sample - low) * highGain
    }

    private fun decibelsToGain(db: Float) = 10f.pow(db / 20f)
}

private fun Random.between(min: Float, max: Float) =
    min + (max - min) * nextFloat()

private fun Random.secondsInSamples(min: Float, max: Float) =
    (SAMPLE_RATE * between(min, max)).toInt()

// Hearing is roughly logarithmic: squaring makes sliders and fades feel even
internal fun perceptualGain(level: Float) = level * level
