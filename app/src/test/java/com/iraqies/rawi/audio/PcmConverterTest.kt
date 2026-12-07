package com.iraqies.rawi.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PcmConverterTest {

    private fun buffer(shorts: ShortArray): ByteBuffer {
        val byteBuffer = ByteBuffer.allocate(shorts.size * 2).order(ByteOrder.nativeOrder())
        shorts.forEach { byteBuffer.putShort(it) }
        byteBuffer.flip()
        return byteBuffer
    }

    @Test
    fun `identity at 16k mono`() {
        val converter = PcmConverter(sampleRate = 16_000, channels = 1, isFloat = false)
        val input = shortArrayOf(0, 1000, -1000, 2000)
        val output = converter.convert(buffer(input))
        // The last sample is held back until the next chunk arrives (streaming).
        assertTrue(output.contentEquals(shortArrayOf(0, 1000, -1000)))
    }

    @Test
    fun `downsamples 32k to 16k`() {
        val converter = PcmConverter(sampleRate = 32_000, channels = 1, isFloat = false)
        val input = ShortArray(320) { (it * 10).toShort() }
        val output = converter.convert(buffer(input))
        assertTrue("expected about half the samples, got ${output.size}", output.size in 157..161)
    }

    @Test
    fun `stereo is averaged to mono`() {
        val converter = PcmConverter(sampleRate = 16_000, channels = 2, isFloat = false)
        val interleaved = shortArrayOf(100, 300, -100, 100, 0, 0)
        val output = converter.convert(buffer(interleaved))
        assertEquals(2, output.size)
        assertEquals(200, output[0].toInt())
        assertEquals(0, output[1].toInt())
    }

    @Test
    fun `upsamples 8k to 16k`() {
        val converter = PcmConverter(sampleRate = 8_000, channels = 1, isFloat = false)
        val input = ShortArray(160) { 100 }
        val output = converter.convert(buffer(input))
        assertTrue("expected roughly double the samples, got ${output.size}", output.size in 316..320)
    }
}
