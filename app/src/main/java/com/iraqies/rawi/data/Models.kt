package com.iraqies.rawi.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** Lifecycle of the French -> Arabic translation attached to a transcription. */
enum class TranslationState { NONE, IN_PROGRESS, DONE, FAILED }

@Entity(tableName = "transcriptions")
data class TranscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val sourceUri: String? = null,
    val sourceName: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0,
    val sourceLanguage: String = "fr",
    val targetLanguage: String = "ar",
    val fullText: String = "",
    val translatedText: String = "",
    val translationState: String = TranslationState.NONE.name,
)

@Entity(
    tableName = "segments",
    foreignKeys = [
        ForeignKey(
            entity = TranscriptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transcriptionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("transcriptionId")],
)
data class SegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transcriptionId: Long,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val translation: String? = null,
)

data class TranscriptionWithSegments(
    @Embedded val transcription: TranscriptionEntity,
    @Relation(parentColumn = "id", entityColumn = "transcriptionId")
    val segments: List<SegmentEntity>,
)
