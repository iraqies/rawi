package com.iraqies.rawi.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TranscriptionEntity::class, SegmentEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class RawiDatabase : RoomDatabase() {
    abstract fun transcriptionDao(): TranscriptionDao

    companion object {
        fun build(context: Context): RawiDatabase =
            Room.databaseBuilder(context.applicationContext, RawiDatabase::class.java, "rawi.db")
                .build()
    }
}
