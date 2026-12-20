package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.WritingDraftEntity
import com.example.data.repository.StudyRepository
import com.example.model.EducationLevel
import com.example.model.WritingGenre
import com.example.model.WritingStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "WritingViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class WritingViewModel(
    private val repository: StudyRepository
) : ViewModel() {

    private val _selectedLevel = MutableStateFlow(EducationLevel.HIGH_SCHOOL)
    val selectedLevel: StateFlow<EducationLevel> = _selectedLevel.asStateFlow()

    private val _genre = MutableStateFlow(WritingGenre.EMAIL)
    val genre: StateFlow<WritingGenre> = _genre.asStateFlow()

    private val _style = MutableStateFlow(WritingStyle.FORMAL)
    val style: StateFlow<WritingStyle> = _style.asStateFlow()

    private val _topicText = MutableStateFlow("")
    val topicText: StateFlow<String> = _topicText.asStateFlow()

    private val _status = MutableStateFlow<GenerationStatus>(GenerationStatus.Idle)
    val status: StateFlow<GenerationStatus> = _status.asStateFlow()

    private val _inputWarning = MutableStateFlow<String?>(null)
    val inputWarning: StateFlow<String?> = _inputWarning.asStateFlow()

    private val _activeDraftId = MutableStateFlow<Long?>(null)

    val activeDraft: StateFlow<WritingDraftEntity?> = _activeDraftId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repository.observeWritingDraftById(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    fun selectEducationLevel(level: EducationLevel) {
        _selectedLevel.value = level
    }

    fun selectGenre(genre: WritingGenre) {
        _genre.value = genre
    }

    fun selectStyle(style: WritingStyle) {
        _style.value = style
    }

    fun updateTopicText(text: String) {
        _topicText.value = text
        if (_inputWarning.value != null) _inputWarning.value = null
    }

    fun clearInputWarning() {
        _inputWarning.value = null
    }

    fun generateWriting() {
        val topic = _topicText.value.trim()
        if (topic.isBlank()) {
            _inputWarning.value = "Vui lòng nhập chủ đề hoặc các ý chính để AI soạn bài."
            return
        }
        if (_status.value is GenerationStatus.Loading) return

        viewModelScope.launch {
            _status.value = GenerationStatus.Loading
            try {
                val draftId = repository.generateAndSaveWriting(
                    level = _selectedLevel.value,
                    genre = _genre.value,
                    style = _style.value,
                    topic = topic
                )
                _activeDraftId.value = draftId
                _status.value = GenerationStatus.Success
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Writing generation timed out", e)
                _status.value = GenerationStatus.Error(StudyRepository.toFriendlyVietnameseError(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate writing", e)
                _status.value = GenerationStatus.Error(StudyRepository.toFriendlyVietnameseError(e))
            }
        }
    }

    fun startNewDraft() {
        _activeDraftId.value = null
        _topicText.value = ""
        _status.value = GenerationStatus.Idle
        _inputWarning.value = null
    }

    class Factory(
        private val repository: StudyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WritingViewModel(repository) as T
        }
    }
}
