package com.iraqies.rawi.audio

data class Segment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

/**
 * Vosk finalizes on every short pause, which produces many tiny utterances.
 * This merges them into readable paragraphs and splits again on long pauses,
 * long durations or when a paragraph gets too big.
 */
class SegmentMerger(
    private val maxGapMs: Long = 2_500,
    private val maxDurationMs: Long = 45_000,
    private val maxChars: Int = 420,
) {
    private val current = mutableListOf<Utterance>()

    /** Adds an utterance, returning the segment that was completed before it (if any). */
    fun add(utterance: Utterance): Segment? {
        if (current.isNotEmpty()) {
            val gap = utterance.startMs - current.last().endMs
            val duration = utterance.endMs - current.first().startMs
            val chars = current.sumOf { it.text.length }
            if (gap > maxGapMs || duration > maxDurationMs || chars > maxChars) {
                val completed = build()
                current += utterance
                return completed
            }
        }
        current += utterance
        return null
    }

    fun flush(): Segment? = build()

    private fun build(): Segment? {
        if (current.isEmpty()) return null
        val segment = Segment(
            startMs = current.first().startMs,
            endMs = current.last().endMs,
            text = current.joinToString(" ") { it.text }.trim(),
        )
        current.clear()
        return segment
    }
}
