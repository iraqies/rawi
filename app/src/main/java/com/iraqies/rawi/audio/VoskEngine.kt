package com.iraqies.rawi.audio

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.vosk.Model
import org.vosk.Recognizer

/** Owns the single Vosk [Model] and hands out recognizers for each stream. */
class VoskEngine(private val context: Context) {
    private val mutex = Mutex()
    private var model: Model? = null

    suspend fun model(): Model = mutex.withLock {
        model ?: run {
            check(ModelInstaller.isInstalled(context)) { "The speech model is not installed yet." }
            Model(ModelInstaller.targetDir(context).absolutePath).also { model = it }
        }
    }

    suspend fun newRecognizer(): Recognizer {
        val recognizer = Recognizer(model(), SAMPLE_RATE)
        recognizer.setWords(true)
        return recognizer
    }

    companion object {
        const val SAMPLE_RATE = 16_000f
    }
}
