package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LectureDao {

    @Query("SELECT * FROM lectures ORDER BY createdAtEpochMs DESC")
    fun observeAllLectures(): Flow<List<LectureEntity>>

    @Query(
        """
        SELECT * FROM lectures 
        WHERE title LIKE '%' || :query || '%' 
           OR courseName LIKE '%' || :query || '%' 
           OR COALESCE(lecturerName, '') LIKE '%' || :query || '%'
           OR rawTranscript LIKE '%' || :query || '%'
        ORDER BY createdAtEpochMs DESC
        """
    )
    fun searchLectures(query: String): Flow<List<LectureEntity>>

    @Query("SELECT * FROM lectures WHERE id = :lectureId")
    fun observeLectureById(lectureId: String): Flow<LectureEntity?>

    @Query("SELECT * FROM lectures WHERE id = :lectureId")
    suspend fun getLectureById(lectureId: String): LectureEntity?

    @Transaction
    @Query("SELECT * FROM lectures WHERE id = :lectureId")
    fun observeLectureWithDetails(lectureId: String): Flow<LectureWithDetails?>

    @Transaction
    @Query("SELECT * FROM lectures WHERE id = :lectureId")
    suspend fun getLectureWithDetails(lectureId: String): LectureWithDetails?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLecture(lecture: LectureEntity)

    @Update
    suspend fun updateLecture(lecture: LectureEntity)

    @Query("DELETE FROM lectures WHERE id = :lectureId")
    suspend fun deleteLectureById(lectureId: String)

    @Query("DELETE FROM lectures")
    suspend fun deleteAllLectures()

    // --- Chunks ---
    @Query("SELECT * FROM audio_chunks WHERE lectureId = :lectureId ORDER BY chunkIndex ASC")
    fun observeChunks(lectureId: String): Flow<List<AudioChunkEntity>>

    @Query("SELECT * FROM audio_chunks WHERE lectureId = :lectureId ORDER BY chunkIndex ASC")
    suspend fun getChunks(lectureId: String): List<AudioChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunks(chunks: List<AudioChunkEntity>)

    @Update
    suspend fun updateChunk(chunk: AudioChunkEntity)

    @Query("DELETE FROM audio_chunks WHERE lectureId = :lectureId")
    suspend fun deleteChunksForLecture(lectureId: String)

    // --- Speakers ---
    @Query("SELECT * FROM speakers WHERE lectureId = :lectureId ORDER BY speakerKey ASC")
    fun observeSpeakers(lectureId: String): Flow<List<SpeakerEntity>>

    @Query("SELECT * FROM speakers WHERE lectureId = :lectureId ORDER BY speakerKey ASC")
    suspend fun getSpeakers(lectureId: String): List<SpeakerEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSpeakersIgnore(speakers: List<SpeakerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpeaker(speaker: SpeakerEntity)

    @Query("UPDATE speakers SET isLecturer = 0 WHERE lectureId = :lectureId")
    suspend fun clearLecturerFlag(lectureId: String)

    @Query("UPDATE speakers SET isLecturer = 1 WHERE id = :speakerId AND lectureId = :lectureId")
    suspend fun markSpeakerAsLecturer(lectureId: String, speakerId: String)

    @Query("UPDATE speakers SET displayName = :newName WHERE id = :speakerId")
    suspend fun renameSpeaker(speakerId: String, newName: String)

    // --- Transcript Segments ---
    @Query("SELECT * FROM transcript_segments WHERE lectureId = :lectureId ORDER BY sequenceIndex ASC, startMs ASC")
    fun observeSegments(lectureId: String): Flow<List<TranscriptSegmentEntity>>

    @Query("SELECT * FROM transcript_segments WHERE lectureId = :lectureId ORDER BY sequenceIndex ASC, startMs ASC")
    suspend fun getSegments(lectureId: String): List<TranscriptSegmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSegments(segments: List<TranscriptSegmentEntity>)

    @Update
    suspend fun updateSegment(segment: TranscriptSegmentEntity)

    @Query("DELETE FROM transcript_segments WHERE lectureId = :lectureId AND chunkIndex = :chunkIndex")
    suspend fun deleteSegmentsForChunk(lectureId: String, chunkIndex: Int)

    @Query("DELETE FROM transcript_segments WHERE lectureId = :lectureId")
    suspend fun deleteSegmentsForLecture(lectureId: String)

    // --- Recording Session Recovery ---
    @Query("SELECT * FROM recording_sessions WHERE id = 1")
    fun observeRecordingSession(): Flow<RecordingSessionEntity?>

    @Query("SELECT * FROM recording_sessions WHERE id = 1")
    suspend fun getRecordingSession(): RecordingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecordingSession(session: RecordingSessionEntity)

    @Query("DELETE FROM recording_sessions WHERE id = 1")
    suspend fun clearRecordingSession()
}
