package com.iraqies.rawi.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Streams decoded PCM (any sample rate, channel count, 16-bit or float) into
 * mono 16 kHz 16-bit PCM, which is what the speech recognizer expects.
 *
 * A simple linear-interpolation resampler with phase carried across chunks so
 * there are no clicks at buffer boundaries.
 */
class PcmConverter(
    private val sampleRate: Int,
    private val channels: Int,
    private val isFloat: Boolean,
    private val targetRate: Int = 16_000,
) {
    private val ratio = sampleRate.toDouble() / targetRate
    private var nextPos = 0.0 // global source-sample position of the next output sample
    private var base = 0L     // global index of the first sample of the next chunk
    private var prevSample = 0f

    fun convert(buffer: ByteBuffer): ShortArray {
        buffer.order(ByteOrder.nativeOrder())
        val bytesPerSample = if (isFloat) 4 else 2
        val frames = buffer.remaining() / (bytesPerSample * channels)
        if (frames <= 0) return ShortArray(0)

        // Down-mix all channels to mono.
        val mono = FloatArray(frames)
        if (isFloat) {
            val floats = buffer.asFloatBuffer()
            for (frame in 0 until frames) {
                var sum = 0f
                for (channel in 0 until channels) sum += floats.get(frame * channels + channel)
                mono[frame] = sum / channels
            }
        } else {
            val shorts = buffer.asShortBuffer()
            for (frame in 0 until frames) {
                var sum = 0
                for (channel in 0 until channels) sum += shorts.get(frame * channels + channel).toInt()
                mono[frame] = sum.toFloat() / channels
            }
        }

        // Resample.
        val out = ShortArray((frames / ratio).toInt() + 2)
        var written = 0
        while (true) {
            val index = nextPos.toLong()
            val fraction = (nextPos - index).toFloat()
            if (index + 1 >= base + frames) break
            val s0 = sampleAt((index - base).toInt(), mono)
            val s1 = sampleAt((index + 1 - base).toInt(), mono)
            val value = s0 + (s1 - s0) * fraction
            out[written++] = value.roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            nextPos += ratio
        }

        prevSample = mono[frames - 1]
        base += frames
        return out.copyOf(written)
    }

    private fun sampleAt(index: Int, chunk: FloatArray): Float = when {
        index < 0 -> prevSample
        index >= chunk.size -> chunk[chunk.size - 1]
        else -> chunk[index]
    }
}
