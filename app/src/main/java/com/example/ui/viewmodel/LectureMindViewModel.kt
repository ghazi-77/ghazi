package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.LectureMindApp
import com.example.audio.LectureRecordingService
import com.example.audio.LiveRecordingStatus
import com.example.audio.PlaybackUiState
import com.example.data.local.LectureEntity
import com.example.data.local.LectureWithDetails
import com.example.data.local.TranscriptSegmentEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.ExportOptions
import com.example.domain.model.LectureDashboardStats
import com.example.domain.model.ProviderType
import com.example.domain.model.ReviewStatus
import com.example.domain.model.SegmentCategory
import com.example.domain.model.StorageSummary
import com.example.domain.model.TranscriptionStatus
import com.example.domain.model.UserPreferences
import com.example.transcription.TranscriptionWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data object Exporting : ExportUiState
    data class Success(val file: File, val options: ExportOptions) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class LectureMindViewModel(application: Application) : AndroidViewModel(application) {

    private val app: LectureMindApp = application as LectureMindApp
    val container: AppContainer = app.container
    private val repository = container.lectureRepository
    private val prefsRepo = container.preferencesRepository

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences
        .onEach { container.updateCachedPrefs(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val dashboardStats: StateFlow<LectureDashboardStats> = repository.dashboardStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LectureDashboardStats())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val lectures: StateFlow<List<LectureEntity>> = _searchQuery
        .flatMapLatest { q -> repository.searchLectures(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recordingStatus: StateFlow<LiveRecordingStatus> = LectureRecordingService.status

    val playbackState: StateFlow<PlaybackUiState> = container.audioPlayer.state

    private val _storageSummary = MutableStateFlow(StorageSummary())
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val recovered = repository.recoverInterruptedRecordingIfAny()
            if (recovered != null) {
                _bannerMessage.value = if (preferences.value.language.isRtl) {
                    "تمت استعادة تسجيل متوقف: ${recovered.title}"
                } else {
                    "Recovered interrupted recording: ${recovered.title}"
                }
            }
            refreshStorageSummary()
        }
    }

    fun observeLectureWithDetails(lectureId: String): Flow<LectureWithDetails?> =
        repository.observeLectureWithDetails(lectureId)

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearBannerMessage() {
        _bannerMessage.value = null
    }

    // --- Preferences ---
    fun completeOnboarding() = viewModelScope.launch {
        prefsRepo.setOnboardingCompleted(true)
    }

    fun setLanguage(lang: AppLanguage) = viewModelScope.launch {
        prefsRepo.setLanguage(lang)
    }

    fun setDarkTheme(dark: Boolean) = viewModelScope.launch {
        prefsRepo.setDarkTheme(dark)
    }

    fun setProviderType(type: ProviderType) = viewModelScope.launch {
        prefsRepo.setProviderType(type)
    }

    fun setChunkMaxMb(mb: Int) = viewModelScope.launch {
        prefsRepo.setChunkMaxMb(mb)
    }

    fun setCustomEndpointUrl(url: String) = viewModelScope.launch {
        prefsRepo.setCustomEndpointUrl(url)
    }

    fun setTransientBearerToken(token: String) {
        container.transientCustomBearerToken = token.trim().takeIf { it.isNotBlank() }
    }

    fun setDialectHint(hint: String) = viewModelScope.launch {
        prefsRepo.setDialectHint(hint)
    }

    // --- Recording Service Controls ---
    fun startRecording(title: String, courseName: String, lecturerName: String?) {
        val intent = Intent(app, LectureRecordingService::class.java).apply {
            action = LectureRecordingService.ACTION_START
            putExtra(LectureRecordingService.EXTRA_TITLE, title.trim())
            putExtra(LectureRecordingService.EXTRA_COURSE, courseName.trim())
            putExtra(LectureRecordingService.EXTRA_LECTURER, lecturerName?.trim().orEmpty())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.startForegroundService(intent)
        } else {
            app.startService(intent)
        }
    }

    fun pauseRecording() {
        app.startService(Intent(app, LectureRecordingService::class.java).setAction(LectureRecordingService.ACTION_PAUSE))
    }

    fun resumeRecording() {
        app.startService(Intent(app, LectureRecordingService::class.java).setAction(LectureRecordingService.ACTION_RESUME))
    }

    fun stopAndSaveRecording() {
        app.startService(Intent(app, LectureRecordingService::class.java).setAction(LectureRecordingService.ACTION_STOP))
    }

    fun discardRecording() {
        app.startService(Intent(app, LectureRecordingService::class.java).setAction(LectureRecordingService.ACTION_DISCARD))
    }

    fun acknowledgeSavedRecording() {
        LectureRecordingService.clearLastSaved()
        refreshStorageSummary()
    }

    // --- Lecture Management ---
    fun renameLecture(lectureId: String, title: String, course: String, lecturer: String?) = viewModelScope.launch {
        repository.updateLectureMetadata(lectureId, title, course, lecturer, renameAudioFile = true)
    }

    fun deleteLecture(lectureId: String) = viewModelScope.launch {
        TranscriptionWorker.cancel(app, lectureId)
        repository.deleteLecture(lectureId)
        refreshStorageSummary()
    }

    // --- Player Controls ---
    fun loadAudio(filePath: String, autoPlay: Boolean = false) {
        container.audioPlayer.load(filePath, autoPlay)
    }

    fun togglePlayPause() = container.audioPlayer.togglePlayPause()

    fun seekTo(positionMs: Long) = container.audioPlayer.seekTo(positionMs)

    fun seekBy(deltaMs: Long) = container.audioPlayer.seekBy(deltaMs)

    fun setPlaybackSpeed(speed: Float) = container.audioPlayer.setSpeed(speed)

    // --- Transcription with Explicit Consent ---
    fun startTranscriptionWithExplicitConsent(lectureId: String) = viewModelScope.launch {
        if (!isNetworkAvailable()) {
            val msg = if (preferences.value.language.isRtl) {
                "لا يوجد اتصال بالإنترنت حالياً. تسجيلك محفوظ محلياً ويمكنك المحاولة عند توفر الاتصال."
            } else {
                "No internet connection right now. Your recording is safely stored locally."
            }
            repository.updateTranscriptionStatus(lectureId, TranscriptionStatus.PAUSED, msg)
            _bannerMessage.value = msg
            return@launch
        }

        val provider = container.activeProvider()
        val label = if (preferences.value.language.isRtl) provider.displayNameAr else provider.displayNameEn
        repository.recordConsentAndStartStatus(lectureId, label)
        TranscriptionWorker.enqueueAfterConsent(app, lectureId)
    }

    fun cancelTranscription(lectureId: String) = viewModelScope.launch {
        TranscriptionWorker.cancel(app, lectureId)
        repository.updateTranscriptionStatus(
            lectureId,
            TranscriptionStatus.PAUSED,
            if (preferences.value.language.isRtl) "تم إيقاف التفريغ مؤقتاً." else "Transcription paused."
        )
    }

    // --- Speakers & Academic Review ---
    fun assignLecturer(lectureId: String, speakerId: String) = viewModelScope.launch {
        repository.assignLecturerManually(lectureId, speakerId)
    }

    fun renameSpeaker(lectureId: String, speakerId: String, newName: String) = viewModelScope.launch {
        repository.renameSpeaker(lectureId, speakerId, newName)
    }

    fun updateSegment(
        segment: TranscriptSegmentEntity,
        category: SegmentCategory = segment.parsedCategory,
        editedText: String? = segment.editedText,
        excluded: Boolean = segment.isExcludedFromAcademic,
        note: String? = segment.reviewNote
    ) = viewModelScope.launch {
        repository.updateSegment(segment, category, editedText, excluded, note)
    }

    fun updateReviewStatus(lectureId: String, status: ReviewStatus) = viewModelScope.launch {
        repository.updateReviewStatus(lectureId, status)
    }

    // --- Export ---
    fun resetExportState() {
        _exportState.value = ExportUiState.Idle
    }

    fun exportLecture(lectureId: String, options: ExportOptions) = viewModelScope.launch {
        _exportState.value = ExportUiState.Exporting
        try {
            val details = repository.getLectureWithDetails(lectureId)
                ?: throw IllegalStateException("Lecture not found")
            val file = container.exportManager.exportLecture(
                details = details,
                options = options,
                isArabic = preferences.value.language.isRtl
            )
            _exportState.value = ExportUiState.Success(file, options)
            refreshStorageSummary()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _exportState.value = ExportUiState.Error(e.localizedMessage ?: "Export failed")
        }
    }

    fun shareExportedFile(file: File, options: ExportOptions): Intent =
        container.exportManager.buildShareIntent(file, options.format)

    // --- Storage ---
    fun refreshStorageSummary() = viewModelScope.launch {
        _storageSummary.value = repository.computeStorageSummary()
    }

    fun clearChunkCache() = viewModelScope.launch {
        repository.clearChunkCache()
        refreshStorageSummary()
    }

    fun clearExportFiles() = viewModelScope.launch {
        repository.clearExportFiles()
        refreshStorageSummary()
    }

    fun deleteAllData() = viewModelScope.launch {
        repository.deleteAllData()
        refreshStorageSummary()
    }

    fun isNetworkAvailable(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun onCleared() {
        container.audioPlayer.release()
        super.onCleared()
    }
}
