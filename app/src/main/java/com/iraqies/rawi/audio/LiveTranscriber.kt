package com.iraqies.rawi.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

sealed interface LiveEvent {
    data object Started : LiveEvent
    data class Partial(val text: String) : LiveEvent
    data class Final(val utterance: Utterance) : LiveEvent
    data class Amplitude(val level: Float) : LiveEvent
    data class Failure(val message: String) : LiveEvent
}

/**
 * Captures the microphone and streams it through Vosk. The flow ends after
 * [requestStop] is called, emitting the recognizer's final utterance on the way out.
 */
class LiveTranscriber(private val vosk: VoskEngine) {
    private val stopRequested = AtomicBoolean(false)

    fun requestStop() {
        stopRequested.set(true)
    }

    fun events(): Flow<LiveEvent> = flow {
        val recognizer = vosk.newRecognizer()
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = maxOf(minBuffer, SAMPLE_COUNT * 2 * 4)
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        try {
            check(record.state == AudioRecord.STATE_INITIALIZED) { "The microphone is not available." }
            record.startRecording()
            emit(LiveEvent.Started)

            val buffer = ShortArray(SAMPLE_COUNT)
            while (!stopRequested.get() && currentCoroutineContext().isActive) {
                val read = record.read(buffer, 0, buffer.size)
                if (read <= 0) {
                    if (read == AudioRecord.ERROR_INVALID_OPERATION || read == AudioRecord.ERROR_BAD_VALUE) break
                    continue
                }
                var sum = 0.0
                for (index in 0 until read) {
                    val sample = buffer[index].toDouble()
                    sum += sample * sample
                }
                val rms = (sqrt(sum / read) / 32768.0).toFloat()
                emit(LiveEvent.Amplitude(rms.coerceIn(0f, 1f)))

                if (recognizer.acceptWaveForm(buffer, read)) {
                    VoskParser.parseResult(recognizer.getResult())?.let { emit(LiveEvent.Final(it)) }
                } else {
                    emit(LiveEvent.Partial(VoskParser.parsePartial(recognizer.getPartialResult())))
                }
            }

            VoskParser.parseResult(recognizer.getFinalResult())?.let { emit(LiveEvent.Final(it)) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            emit(LiveEvent.Failure(error.message ?: "Recording failed."))
        } finally {
            try {
                record.stop()
            } catch (_: Exception) {
            }
            record.release()
            recognizer.close()
        }
    }.flowOn(Dispatchers.IO)

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val SAMPLE_COUNT = 3_200
    }
}
