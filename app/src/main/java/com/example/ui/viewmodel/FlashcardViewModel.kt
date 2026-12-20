package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ImageUtils
import com.example.data.local.DeckWithCards
import com.example.data.local.FlashcardEntity
import com.example.data.repository.StudyRepository
import com.example.model.EducationLevel
import com.example.model.FlashcardDeckType
import com.example.model.QuestionRangeParser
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
import java.io.File

private const val TAG = "FlashcardViewModel"

sealed interface GenerationStatus {
    data object Idle : GenerationStatus
    data object Loading : GenerationStatus
    data object Success : GenerationStatus
    data class Error(val message: String) : GenerationStatus
}

@OptIn(ExperimentalCoroutinesApi::class)
class FlashcardViewModel(
    application: Application,
    private val repository: StudyRepository
) : AndroidViewModel(application) {

    private val _selectedLevel = MutableStateFlow(EducationLevel.HIGH_SCHOOL)
    val selectedLevel: StateFlow<EducationLevel> = _selectedLevel.asStateFlow()

    private val _deckType = MutableStateFlow(FlashcardDeckType.QUIZ_MCQ)
    val deckType: StateFlow<FlashcardDeckType> = _deckType.asStateFlow()

    private val _sourceText = MutableStateFlow("")
    val sourceText: StateFlow<String> = _sourceText.asStateFlow()

    private val _questionFilterText = MutableStateFlow("")
    val questionFilterText: StateFlow<String> = _questionFilterText.asStateFlow()

    private val _pendingImageUri = MutableStateFlow<Uri?>(null)
    val pendingImageUri: StateFlow<Uri?> = _pendingImageUri.asStateFlow()

    private var cachedPendingImagePath: String? = null
    private var imageSavedInDeck: Boolean = false

    private val _status = MutableStateFlow<GenerationStatus>(GenerationStatus.Idle)
    val status: StateFlow<GenerationStatus> = _status.asStateFlow()

    private val _inputWarning = MutableStateFlow<String?>(null)
    val inputWarning: StateFlow<String?> = _inputWarning.asStateFlow()

    private val _activeDeckId = MutableStateFlow<Long?>(null)

    val activeDeck: StateFlow<DeckWithCards?> = _activeDeckId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repository.observeDeckById(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val recentDecks: StateFlow<List<DeckWithCards>> = repository.observeAllDecks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isFlipped = MutableStateFlow(false)
    val isFlipped: StateFlow<Boolean> = _isFlipped.asStateFlow()

    fun selectEducationLevel(level: EducationLevel) {
        _selectedLevel.value = level
    }

    fun selectDeckType(type: FlashcardDeckType) {
        _deckType.value = type
        if (_inputWarning.value != null) _inputWarning.value = null
    }

    fun updateSourceText(text: String) {
        _sourceText.value = text
        if (_inputWarning.value != null) _inputWarning.value = null
    }

    fun updateQuestionFilter(text: String) {
        _questionFilterText.value = text
        if (_inputWarning.value != null) _inputWarning.value = null
    }

    fun clearInputWarning() {
        _inputWarning.value = null
    }

    fun setPendingImage(uri: Uri?) {
        if (!imageSavedInDeck && cachedPendingImagePath != null) {
            ImageUtils.deleteProblemImage(cachedPendingImagePath)
        }
        cachedPendingImagePath = null
        imageSavedInDeck = false
        _pendingImageUri.value = uri

        if (uri != null) {
            if (_inputWarning.value != null) _inputWarning.value = null
            viewModelScope.launch {
                val localPath = ImageUtils.saveProblemImageLocally(getApplication(), uri)
                if (_pendingImageUri.value == uri) {
                    if (localPath != null) {
                        cachedPendingImagePath = localPath
                    } else {
                        _pendingImageUri.value = null
                        _inputWarning.value = "Không thể đọc ảnh đã chọn. Bạn hãy chọn ảnh khác hoặc chụp lại nhé."
                    }
                } else {
                    ImageUtils.deleteProblemImage(localPath)
                }
            }
        }
    }

    fun generateDeck() {
        val text = _sourceText.value.trim()
        val imageUri = _pendingImageUri.value
        val type = _deckType.value
        val rawFilter = _questionFilterText.value.trim()

        if (text.isBlank() && imageUri == null) {
            _inputWarning.value = "Vui lòng chụp/tải ảnh đề bài hoặc nhập nội dung để tạo bộ thẻ."
            return
        }

        val parsedNumbers = if (type == FlashcardDeckType.QUIZ_MCQ && rawFilter.isNotBlank()) {
            try {
                QuestionRangeParser.parseQuestionNumbers(rawFilter)
            } catch (e: IllegalArgumentException) {
                _inputWarning.value = e.message ?: "Định dạng số câu hỏi chưa hợp lệ."
                return
            }
        } else {
            emptyList()
        }

        if (_status.value is GenerationStatus.Loading) return

        viewModelScope.launch {
            _status.value = GenerationStatus.Loading
            try {
                var localImagePath = cachedPendingImagePath?.takeIf { File(it).exists() }
                if (imageUri != null && localImagePath == null) {
                    localImagePath = ImageUtils.saveProblemImageLocally(getApplication(), imageUri)
                        ?: throw IllegalStateException("Không thể đọc ảnh đã chọn. Vui lòng chọn lại ảnh khác.")
                    cachedPendingImagePath = localImagePath
                }

                val newDeckId = repository.generateAndSaveFlashcardDeck(
                    level = _selectedLevel.value,
                    deckType = type,
                    sourceText = text,
                    localImagePath = localImagePath,
                    questionNumbers = parsedNumbers,
                    questionFilterRaw = rawFilter
                )
                imageSavedInDeck = true
                _currentIndex.value = 0
                _isFlipped.value = false
                _activeDeckId.value = newDeckId
                _status.value = GenerationStatus.Success
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Deck generation timed out", e)
                _status.value = GenerationStatus.Error(StudyRepository.toFriendlyVietnameseError(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate deck", e)
                _status.value = GenerationStatus.Error(StudyRepository.toFriendlyVietnameseError(e))
            }
        }
    }

    fun openExistingDeck(deckId: Long) {
        _activeDeckId.value = deckId
        _currentIndex.value = 0
        _isFlipped.value = false
        _status.value = GenerationStatus.Success
    }

    fun backToCreator() {
        if (!imageSavedInDeck && cachedPendingImagePath != null) {
            ImageUtils.deleteProblemImage(cachedPendingImagePath)
        }
        cachedPendingImagePath = null
        imageSavedInDeck = false
        _activeDeckId.value = null
        _currentIndex.value = 0
        _isFlipped.value = false
        _sourceText.value = ""
        _questionFilterText.value = ""
        _pendingImageUri.value = null
        _status.value = GenerationStatus.Idle
        _inputWarning.value = null
    }

    fun toggleFlip() {
        _isFlipped.value = !_isFlipped.value
    }

    fun goToCard(index: Int, totalCards: Int) {
        if (totalCards <= 0) return
        val clamped = index.coerceIn(0, totalCards - 1)
        _currentIndex.value = clamped
        _isFlipped.value = false
    }

    fun selectQuizOption(card: FlashcardEntity, option: String) {
        if (card.selectedOption != null) return
        viewModelScope.launch {
            repository.answerQuizCard(card.deckId, card.id, option)
        }
    }

    fun markMasteredAndAdvance(card: FlashcardEntity, allCards: List<FlashcardEntity>) {
        viewModelScope.launch {
            val newState = !card.isMastered
            repository.markCardMastered(card.deckId, card.id, newState)
            if (newState && allCards.size > 1) {
                val sorted = allCards.sortedBy { it.orderIndex }
                val currentPos = sorted.indexOfFirst { it.id == card.id }.coerceAtLeast(0)
                val nextUnmastered = sorted.indices
                    .map { (currentPos + 1 + it) % sorted.size }
                    .firstOrNull { idx -> idx != currentPos && !sorted[idx].isMastered }
                if (nextUnmastered != null) {
                    _currentIndex.value = nextUnmastered
                    _isFlipped.value = false
                }
            }
        }
    }

    fun resetActiveDeckProgress() {
        val deckId = _activeDeckId.value ?: return
        viewModelScope.launch {
            repository.resetDeckProgress(deckId)
            _currentIndex.value = 0
            _isFlipped.value = false
        }
    }

    class Factory(
        private val application: Application,
        private val repository: StudyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FlashcardViewModel(application, repository) as T
        }
    }
}
