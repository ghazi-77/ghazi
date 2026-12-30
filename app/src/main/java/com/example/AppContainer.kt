package com.example

import android.content.Context
import com.example.audio.AudioChunker
import com.example.audio.AudioPlayerController
import com.example.data.cloud.CloudLectureRepository
import com.example.data.local.LectureMindDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.LectureRepository
import com.example.domain.model.ProviderType
import com.example.domain.model.UserPreferences
import com.example.export.LectureExportManager
import com.example.transcription.CustomHttpsSttProvider
import com.example.transcription.FirebaseAiTranscriptionProvider
import com.example.transcription.TranscriptionPipelineCoordinator
import com.example.transcription.TranscriptionProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: LectureMindDatabase = LectureMindDatabase.getInstance(appContext)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val lectureRepository: LectureRepository = LectureRepository(appContext, database.lectureDao())
    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val cloudLectureRepository: CloudLectureRepository by lazy {
        CloudLectureRepository(firestore)
    }
    val audioPlayer: AudioPlayerController = AudioPlayerController(appContext)
    val audioChunker: AudioChunker = AudioChunker(lectureRepository.chunksDir)
    val exportManager: LectureExportManager = LectureExportManager(appContext, lectureRepository.exportsDir)

    @Volatile
    private var cachedPrefs: UserPreferences = UserPreferences()

    @Volatile
    var transientCustomBearerToken: String? = null

    val firebaseProvider: TranscriptionProvider = FirebaseAiTranscriptionProvider()
    val customHttpsProvider: TranscriptionProvider = CustomHttpsSttProvider(
        endpointUrlProvider = { cachedPrefs.customEndpointUrl },
        sessionBearerTokenProvider = { transientCustomBearerToken }
    )

    fun updateCachedPrefs(prefs: UserPreferences) {
        cachedPrefs = prefs
    }

    fun activeProvider(): TranscriptionProvider =
        when (cachedPrefs.providerType) {
            ProviderType.FIREBASE_GEMINI -> firebaseProvider
            ProviderType.CUSTOM_HTTPS -> customHttpsProvider
        }

    val pipelineCoordinator: TranscriptionPipelineCoordinator = TranscriptionPipelineCoordinator(
        repository = lectureRepository,
        chunker = audioChunker,
        providerResolver = {
            activeProvider()
        },
        dialectHintProvider = {
            preferencesRepository.preferences.first().dialectHint
        },
        maxChunkBytesProvider = {
            val mb = preferencesRepository.preferences.first().chunkMaxMb
            mb.toLong() * 1024L * 1024L
        }
    )
}
