package com.iraqies.rawi.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SegmentMergerTest {

    private fun utterance(start: Long, end: Long, text: String) = Utterance(text = text, startMs = start, endMs = end)

    @Test
    fun `merges close utterances into one segment`() {
        val merger = SegmentMerger()
        assertNull(merger.add(utterance(0, 1_000, "bonjour")))
        assertNull(merger.add(utterance(1_200, 2_000, "tout le monde")))
        val merged = merger.flush()
        assertEquals("bonjour tout le monde", merged?.text)
        assertEquals(0L, merged?.startMs)
        assertEquals(2_000L, merged?.endMs)
    }

    @Test
    fun `splits on a long gap`() {
        val merger = SegmentMerger(maxGapMs = 2_500)
        assertNull(merger.add(utterance(0, 1_000, "première partie")))
        val completed = merger.add(utterance(6_000, 7_000, "deuxième partie"))
        assertEquals("première partie", completed?.text)
        assertEquals("deuxième partie", merger.flush()?.text)
    }

    @Test
    fun `splits when the segment gets too long`() {
        val merger = SegmentMerger(maxDurationMs = 10_000)
        assertNull(merger.add(utterance(0, 9_000, "a")))
        val completed = merger.add(utterance(9_100, 12_000, "b"))
        assertEquals("a", completed?.text)
    }

    @Test
    fun `splits when the segment has too many characters`() {
        val merger = SegmentMerger(maxChars = 10)
        assertNull(merger.add(utterance(0, 500, "123456789012")))
        val completed = merger.add(utterance(600, 900, "789012"))
        assertEquals("123456789012", completed?.text)
    }

    @Test
    fun `flush on empty merger returns null`() {
        assertNull(SegmentMerger().flush())
    }
}
