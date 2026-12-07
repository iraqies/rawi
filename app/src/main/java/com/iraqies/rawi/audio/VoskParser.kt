package com.iraqies.rawi.audio

import org.json.JSONObject
import kotlin.math.roundToLong

data class Word(
    val word: String,
    val startMs: Long,
    val endMs: Long,
    val confidence: Double,
)

data class Utterance(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val words: List<Word> = emptyList(),
)

/** Parses the JSON that Vosk emits for partial and final recognition results. */
object VoskParser {

    fun parseResult(json: String): Utterance? = try {
        val obj = JSONObject(json)
        val text = obj.optString("text").trim()
        if (text.isEmpty()) {
            null
        } else {
            val array = obj.optJSONArray("result")
            val words = if (array == null) {
                emptyList()
            } else {
                (0 until array.length()).map { index ->
                    val word = array.getJSONObject(index)
                    Word(
                        word = word.optString("word"),
                        startMs = (word.optDouble("start", 0.0) * 1000).roundToLong(),
                        endMs = (word.optDouble("end", 0.0) * 1000).roundToLong(),
                        confidence = word.optDouble("conf", 0.0),
                    )
                }
            }
            Utterance(
                text = text,
                startMs = words.firstOrNull()?.startMs ?: 0L,
                endMs = words.lastOrNull()?.endMs ?: 0L,
                words = words,
            )
        }
    } catch (_: Exception) {
        null
    }

    fun parsePartial(json: String): String = try {
        JSONObject(json).optString("partial")
    } catch (_: Exception) {
        ""
    }
}
