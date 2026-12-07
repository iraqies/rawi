package com.iraqies.rawi.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TranscriptionDao {

    @Insert
    suspend fun insertTranscription(transcription: TranscriptionEntity): Long

    @Insert
    suspend fun insertSegments(segments: List<SegmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreTranscription(transcription: TranscriptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreSegments(segments: List<SegmentEntity>)

    @Update
    suspend fun updateTranscription(transcription: TranscriptionEntity)

    @Query("SELECT * FROM transcriptions ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TranscriptionEntity>>

    @Query("SELECT * FROM transcriptions ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TranscriptionEntity>>

    @Query(
        "SELECT * FROM transcriptions WHERE title LIKE '%' || :query || '%' " +
            "OR fullText LIKE '%' || :query || '%' OR translatedText LIKE '%' || :query || '%' " +
            "ORDER BY createdAt DESC"
    )
    fun search(query: String): Flow<List<TranscriptionEntity>>

    @Transaction
    @Query("SELECT * FROM transcriptions WHERE id = :id")
    fun observeWithSegments(id: Long): Flow<TranscriptionWithSegments?>

    @Transaction
    @Query("SELECT * FROM transcriptions WHERE id = :id")
    suspend fun getWithSegments(id: Long): TranscriptionWithSegments?

    @Query("DELETE FROM transcriptions WHERE id = :id")
    suspend fun deleteTranscription(id: Long)

    @Query("UPDATE transcriptions SET translationState = :state WHERE id = :id")
    suspend fun setTranslationState(id: Long, state: String)

    @Query("UPDATE transcriptions SET translatedText = :text WHERE id = :id")
    suspend fun setTranslatedText(id: Long, text: String)

    @Query("UPDATE segments SET translation = :translation WHERE id = :id")
    suspend fun setSegmentTranslation(id: Long, translation: String)
}
