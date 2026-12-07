package com.iraqies.rawi.data

import com.iraqies.rawi.audio.Segment
import kotlinx.coroutines.flow.Flow

class TranscriptionRepository(private val dao: TranscriptionDao) {

    fun observeRecent(limit: Int): Flow<List<TranscriptionEntity>> = dao.observeRecent(limit)

    fun observeAll(): Flow<List<TranscriptionEntity>> = dao.observeAll()

    fun search(query: String): Flow<List<TranscriptionEntity>> = dao.search(query)

    fun observe(id: Long): Flow<TranscriptionWithSegments?> = dao.observeWithSegments(id)

    suspend fun getFull(id: Long): TranscriptionWithSegments? = dao.getWithSegments(id)

    suspend fun saveTranscription(
        title: String,
        sourceUri: String?,
        sourceName: String?,
        durationMs: Long,
        targetLanguage: String,
        sourceLanguage: String = "fr",
        segments: List<Segment>,
        translations: List<String?> = emptyList(),
        translationState: TranslationState = TranslationState.NONE,
    ): Long {
        val cleanTitle = title.trim().ifBlank { "Untitled transcription" }
        val id = dao.insertTranscription(
            TranscriptionEntity(
                title = cleanTitle,
                sourceUri = sourceUri,
                sourceName = sourceName,
                durationMs = durationMs,
                sourceLanguage = sourceLanguage,
                targetLanguage = targetLanguage,
                fullText = segments.joinToString("\n\n") { it.text },
                translatedText = translations.filterNotNull().joinToString("\n\n"),
                translationState = translationState.name,
            )
        )
        dao.insertSegments(
            segments.mapIndexed { index, segment ->
                SegmentEntity(
                    transcriptionId = id,
                    startMs = segment.startMs,
                    endMs = segment.endMs,
                    text = segment.text,
                    translation = translations.getOrNull(index),
                )
            }
        )
        return id
    }

    suspend fun delete(id: Long) = dao.deleteTranscription(id)

    suspend fun restore(transcription: TranscriptionEntity, segments: List<SegmentEntity>) {
        dao.restoreTranscription(transcription)
        dao.restoreSegments(segments)
    }
}
