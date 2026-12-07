package com.iraqies.rawi.translate

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * On-device translation with ML Kit. The first French -> Arabic translation
 * downloads the language model (needs network once); afterwards it is offline.
 */
class TranslationManager(context: Context) {
    private val appContext = context.applicationContext
    private var translator: Translator? = null
    private var sourceCode: String? = null
    private var targetCode: String? = null

    /**
     * Translates every text, best effort: an entry is null when that single
     * translation failed. Throws when the model itself cannot be prepared.
     */
    suspend fun translateAll(
        texts: List<String>,
        source: String,
        target: String,
        onProgress: suspend (done: Int) -> Unit = {},
    ): List<String?> = withContext(Dispatchers.IO) {
        if (texts.isEmpty()) return@withContext emptyList()
        val client = client(source, target)
        client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        texts.mapIndexed { index, text ->
            onProgress(index)
            try {
                client.translate(text).await()
            } catch (_: Exception) {
                null
            }
        }.also { onProgress(texts.size) }
    }

    private fun client(source: String, target: String): Translator {
        translator?.let { existing ->
            if (sourceCode == source && targetCode == target) return existing
            existing.close()
        }
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.fromLanguageTag(source) ?: TranslateLanguage.FRENCH)
            .setTargetLanguage(TranslateLanguage.fromLanguageTag(target) ?: TranslateLanguage.ARABIC)
            .build()
        val client = Translation.getClient(options)
        translator = client
        sourceCode = source
        targetCode = target
        return client
    }

    fun close() {
        translator?.close()
        translator = null
        sourceCode = null
        targetCode = null
    }
}
