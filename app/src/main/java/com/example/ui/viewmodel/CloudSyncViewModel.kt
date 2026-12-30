package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudLecture
import com.example.data.cloud.CloudLectureRepository
import com.example.data.local.LectureEntity
import com.example.data.repository.LectureRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState {
    data object Loading : CloudUiState
    data class Success(val lectures: List<CloudLecture>) : CloudUiState
    data class Error(val message: String) : CloudUiState
}

class CloudSyncViewModel(
    private val cloudRepository: CloudLectureRepository,
    private val localRepository: LectureRepository
) : ViewModel() {

    val cloudState: StateFlow<CloudUiState> = cloudRepository.observeCloudLectures()
        .map<List<CloudLecture>, CloudUiState> { list -> CloudUiState.Success(list) }
        .catch { error ->
            if (error is CancellationException) {
                var cause: Throwable? = error.cause
                while (cause != null) {
                    if (cause is FirebaseFirestoreException) {
                        emit(CloudUiState.Error(cause.localizedMessage ?: "Cloud sync permission or network error."))
                        return@catch
                    }
                    cause = cause.cause
                }
                throw error
            }
            emit(CloudUiState.Error(error.localizedMessage ?: "Failed to load cloud lectures."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CloudUiState.Loading
        )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun syncLectureById(lectureId: String, isArabic: Boolean) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val details = localRepository.observeLectureWithDetails(lectureId).first()
                if (details == null) {
                    _syncMessage.value = if (isArabic) "المحاضرة غير موجودة محلياً." else "Lecture not found locally."
                    return@launch
                }
                val result = cloudRepository.syncLecture(details.lecture, details.segments.size)
                _syncMessage.value = result.fold(
                    onSuccess = {
                        if (isArabic) "تمت مزامنة النص والبيانات مع الأرشيف السحابي (الصوت بقي محلياً)."
                        else "Synced metadata and transcript to Cloud Archive (audio stayed local)."
                    },
                    onFailure = { err ->
                        err.localizedMessage ?: if (isArabic) "فشلت المزامنة السحابية." else "Cloud sync failed."
                    }
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun syncAllLectures(localLectures: List<LectureEntity>, isArabic: Boolean) {
        if (localLectures.isEmpty()) {
            _syncMessage.value = if (isArabic) "لا توجد محاضرات محلية لمزامنتها." else "No local lectures to sync."
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            var succeeded = 0
            var failed = 0
            try {
                for (lecture in localLectures) {
                    val segCount = localRepository.observeLectureWithDetails(lecture.id).first()?.segments?.size ?: 0
                    val result = cloudRepository.syncLecture(lecture, segCount)
                    if (result.isSuccess) succeeded++ else failed++
                }
                _syncMessage.value = if (failed == 0) {
                    if (isArabic) "تمت مزامنة $succeeded محاضرة بنجاح." else "Synced $succeeded lecture(s) successfully."
                } else {
                    if (isArabic) "تمت مزامنة $succeeded وفشلت $failed محاضرة." else "Synced $succeeded, failed $failed lecture(s)."
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun deleteCloudLecture(lectureId: String, isArabic: Boolean) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val result = cloudRepository.deleteCloudLecture(lectureId)
                _syncMessage.value = result.fold(
                    onSuccess = {
                        if (isArabic) "تم حذف النسخة السحابية (التسجيل المحلي محفوظ)."
                        else "Deleted from Cloud Archive (local recording kept)."
                    },
                    onFailure = { err ->
                        err.localizedMessage ?: if (isArabic) "فشل حذف النسخة السحابية." else "Failed to delete cloud lecture."
                    }
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }
}
