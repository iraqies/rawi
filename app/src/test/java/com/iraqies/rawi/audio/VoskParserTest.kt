package com.iraqies.rawi.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoskParserTest {

    @Test
    fun `parses words and timestamps`() {
        val json = """
            {"result":[
              {"conf":0.97,"end":2.34,"start":2.01,"word":"bonjour"},
              {"conf":0.9,"end":3.0,"start":2.5,"word":"monde"}
            ],"text":"bonjour monde"}
        """.trimIndent()
        val utterance = VoskParser.parseResult(json)!!
        assertEquals("bonjour monde", utterance.text)
        assertEquals(2_010L, utterance.startMs)
        assertEquals(3_000L, utterance.endMs)
        assertEquals(2, utterance.words.size)
        assertEquals("bonjour", utterance.words.first().word)
    }

    @Test
    fun `empty text returns null`() {
        assertNull(VoskParser.parseResult("""{"text":""}"""))
    }

    @Test
    fun `parses partial results`() {
        assertEquals("bonj", VoskParser.parsePartial("""{"partial":"bonj"}"""))
    }

    @Test
    fun `malformed json returns null`() {
        assertNull(VoskParser.parseResult("not json"))
        assertEquals("", VoskParser.parsePartial("not json"))
    }
}
