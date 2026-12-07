package com.iraqies.rawi.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.iraqies.rawi.data.TranscriptionWithSegments
import java.io.File

fun buildExportText(record: TranscriptionWithSegments, includeTranslation: Boolean): String {
    val transcription = record.transcription
    return buildString {
        appendLine(transcription.title)
        appendLine("${formatDate(transcription.createdAt)} · ${formatDuration(transcription.durationMs)}")
        appendLine("${languageLabel(transcription.sourceLanguage)} → ${languageLabel(transcription.targetLanguage)}")
        appendLine()
        record.segments.forEach { segment ->
            appendLine("[${formatTimestamp(segment.startMs)}] ${segment.text}")
            if (includeTranslation) {
                segment.translation?.takeIf { it.isNotBlank() }?.let { appendLine("    $it") }
            }
            appendLine()
        }
    }
}

fun shareTranscription(context: Context, record: TranscriptionWithSegments, includeTranslation: Boolean) {
    val text = buildExportText(record, includeTranslation)
    val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val safeName = record.transcription.title
        .replace(Regex("[^A-Za-z0-9-_ ]"), "_")
        .trim()
        .ifBlank { "transcription" }
    val file = File(exportsDir, "$safeName.txt").apply { writeText(text) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, record.transcription.title)
        putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share transcription"))
}
