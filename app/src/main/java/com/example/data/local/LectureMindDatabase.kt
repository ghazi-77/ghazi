package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LectureEntity::class,
        AudioChunkEntity::class,
        SpeakerEntity::class,
        TranscriptSegmentEntity::class,
        RecordingSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LectureMindDatabase : RoomDatabase() {
    abstract fun lectureDao(): LectureDao

    companion object {
        const val DATABASE_NAME = "lecturemind_local.db"

        @Volatile
        private var INSTANCE: LectureMindDatabase? = null

        fun getInstance(context: Context): LectureMindDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LectureMindDatabase::class.java,
                    DATABASE_NAME
                ).build().also { INSTANCE = it }
            }
        }
    }
}
