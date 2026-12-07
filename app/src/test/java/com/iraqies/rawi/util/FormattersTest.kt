package com.iraqies.rawi.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun `duration under an hour`() {
        assertEquals("2:05", formatDuration(125_000))
    }

    @Test
    fun `duration over an hour`() {
        assertEquals("1:02:05", formatDuration(3_725_000))
    }

    @Test
    fun `timestamp pads minutes`() {
        assertEquals("01:05", formatTimestamp(65_000))
    }

    @Test
    fun `language labels`() {
        assertEquals("Français", languageLabel("fr"))
        assertEquals("العربية", languageLabel("ar"))
        assertEquals("FR", languageCodeLabel("fr"))
    }
}
