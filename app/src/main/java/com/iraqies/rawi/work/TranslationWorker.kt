package com.iraqies.rawi.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.iraqies.rawi.RawiApplication
import com.iraqies.rawi.data.TranslationState
import kotlinx.coroutines.CancellationException

/**
 * Translates the segments of an existing transcription in the background and
 * writes each translated line back to the database as it completes, so the
 * detail screen fills in live.
 */
class TranslationWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1L)
        if (id < 0) return Result.failure()
        val container = (applicationContext as RawiApplication).container
        val dao = container.database.transcriptionDao()

        val record = dao.getWithSegments(id) ?: return Result.failure()
        val transcription = record.transcription
        if (transcription.translationState == TranslationState.DONE.name) return Result.success()

        dao.setTranslationState(id, TranslationState.IN_PROGRESS.name)
        return try {
            val translated = container.translator.translateAll(
                texts = record.segments.map { it.text },
                source = transcription.sourceLanguage,
                target = transcription.targetLanguage,
            )
            translated.forEachIndexed { index, text ->
                if (text != null) dao.setSegmentTranslation(record.segments[index].id, text)
            }
            val updated = dao.getWithSegments(id)
            val joined = updated?.segments?.mapNotNull { it.translation }?.joinToString("\n\n").orEmpty()
            val state = if (translated.all { it != null }) TranslationState.DONE else TranslationState.FAILED
            dao.setTranslatedText(id, joined)
            dao.setTranslationState(id, state.name)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            dao.setTranslationState(id, TranslationState.FAILED.name)
            Result.failure()
        }
    }

    companion object {
        const val TAG = "translation"
        private const val KEY_ID = "transcription_id"

        fun enqueue(context: Context, transcriptionId: Long) {
            val request = OneTimeWorkRequestBuilder<TranslationWorker>()
                .setInputData(workDataOf(KEY_ID to transcriptionId))
                .addTag(TAG)
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
