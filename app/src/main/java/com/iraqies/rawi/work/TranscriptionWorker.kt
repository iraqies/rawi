package com.iraqies.rawi.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.iraqies.rawi.R
import com.iraqies.rawi.RawiApplication
import com.iraqies.rawi.audio.AudioDecoder
import com.iraqies.rawi.audio.ModelInstaller
import com.iraqies.rawi.audio.Segment
import com.iraqies.rawi.audio.SegmentMerger
import com.iraqies.rawi.audio.VoskParser
import com.iraqies.rawi.data.TranslationState
import com.iraqies.rawi.util.MediaUtils
import com.iraqies.rawi.util.languageLabel
import kotlinx.coroutines.CancellationException

/**
 * Decodes the picked media file, transcribes it with Vosk and translates the
 * result, all on-device, reporting progress to WorkManager as it goes.
 */
class TranscriptionWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    private var lastReportedAt = 0L
    private var lastPercent = -1

    override suspend fun doWork(): Result {
        val container = (applicationContext as RawiApplication).container
        val uri = inputData.getString(KEY_URI)?.let(Uri::parse)
            ?: return Result.failure(workDataOf(KEY_ERROR to "No input file was provided."))
        val title = inputData.getString(KEY_TITLE)?.takeIf { it.isNotBlank() } ?: "Untitled transcription"
        val targetLanguage = inputData.getString(KEY_TARGET) ?: "ar"

        setForeground(createForegroundInfo(0, "Preparing the speech model…"))

        return try {
            ModelInstaller.install(applicationContext)

            val durationMs = MediaUtils.durationMs(applicationContext, uri)
            val recognizer = container.vosk.newRecognizer()
            val merger = SegmentMerger()
            val segments = mutableListOf<Segment>()
            var lastPartial = ""

            try {
                AudioDecoder(applicationContext).decode(
                    uri = uri,
                    onProgress = { positionMs ->
                        val fraction = if (durationMs > 0) {
                            (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        report((fraction * 70).toInt(), "Transcribing…", lastPartial)
                    },
                    onPcm = { pcm ->
                        if (recognizer.acceptWaveForm(pcm, pcm.size)) {
                            VoskParser.parseResult(recognizer.getResult())?.let { utterance ->
                                merger.add(utterance)?.let { segments += it }
                            }
                        } else {
                            lastPartial = VoskParser.parsePartial(recognizer.getPartialResult())
                        }
                    },
                )
                VoskParser.parseResult(recognizer.getFinalResult())?.let { utterance ->
                    merger.add(utterance)?.let { segments += it }
                }
                merger.flush()?.let { segments += it }
            } finally {
                recognizer.close()
            }

            if (segments.isEmpty()) {
                return Result.failure(workDataOf(KEY_ERROR to "No speech was recognized in this file."))
            }

            setForeground(createForegroundInfo(72, "Translating to ${languageLabel(targetLanguage)}…"))
            var translations: List<String?> = emptyList()
            var translationState = TranslationState.NONE
            try {
                translations = container.translator.translateAll(
                    texts = segments.map { it.text },
                    source = "fr",
                    target = targetLanguage,
                ) { done ->
                    report(72 + (done * 27 / segments.size), "Translating…", "")
                }
                translationState = if (translations.all { it != null }) TranslationState.DONE else TranslationState.FAILED
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                translationState = TranslationState.FAILED
            }

            val id = container.repository.saveTranscription(
                title = title,
                sourceUri = uri.toString(),
                sourceName = title,
                durationMs = durationMs,
                targetLanguage = targetLanguage,
                segments = segments,
                translations = translations,
                translationState = translationState,
            )
            Result.success(workDataOf(KEY_ID to id))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(workDataOf(KEY_ERROR to (error.message ?: "Transcription failed.")))
        }
    }

    private suspend fun report(percent: Int, stage: String, partial: String) {
        val clamped = percent.coerceIn(0, 100)
        val now = System.currentTimeMillis()
        if (clamped < 100 && now - lastReportedAt < 500 && clamped - lastPercent < 2) return
        lastReportedAt = now
        lastPercent = clamped
        setProgress(
            workDataOf(
                KEY_PROGRESS to clamped,
                KEY_STAGE to stage,
                KEY_PARTIAL to partial.take(140),
            )
        )
    }

    private fun createForegroundInfo(progress: Int, text: String): ForegroundInfo {
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notification = NotificationCompat.Builder(applicationContext, RawiApplication.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_rawi)
            .setContentTitle("Rawi")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.coerceIn(0, 100), false)
            .addAction(0, "Cancel", cancelIntent)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    companion object {
        const val TAG = "transcription"
        const val KEY_URI = "uri"
        const val KEY_TITLE = "title"
        const val KEY_TARGET = "target"
        const val KEY_ID = "transcription_id"
        const val KEY_ERROR = "error"
        const val KEY_PROGRESS = "progress"
        const val KEY_STAGE = "stage"
        const val KEY_PARTIAL = "partial"
        private const val NOTIFICATION_ID = 41
    }
}
