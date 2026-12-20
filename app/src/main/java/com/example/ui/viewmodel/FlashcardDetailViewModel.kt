package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DeckWithCards
import com.example.data.local.FlashcardEntity
import com.example.data.repository.StudyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FlashcardDetailViewModel(
    private val deckId: Long,
    private val repository: StudyRepository
) : ViewModel() {

    val deckState: StateFlow<DeckWithCards?> = repository.observeDeckById(deckId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isFlipped = MutableStateFlow(false)
    val isFlipped: StateFlow<Boolean> = _isFlipped.asStateFlow()

    fun toggleFlip() {
        _isFlipped.value = !_isFlipped.value
    }

    fun goToCard(index: Int, totalCards: Int) {
        if (totalCards <= 0) return
        _currentIndex.value = index.coerceIn(0, totalCards - 1)
        _isFlipped.value = false
    }

    fun selectQuizOption(card: FlashcardEntity, option: String) {
        if (card.selectedOption != null) return
        viewModelScope.launch {
            repository.answerQuizCard(deckId, card.id, option)
        }
    }

    fun markMasteredAndAdvance(card: FlashcardEntity, allCards: List<FlashcardEntity>) {
        viewModelScope.launch {
            val newState = !card.isMastered
            repository.markCardMastered(deckId, card.id, newState)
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

    fun resetProgress() {
        viewModelScope.launch {
            repository.resetDeckProgress(deckId)
            _currentIndex.value = 0
            _isFlipped.value = false
        }
    }

    class Factory(
        private val deckId: Long,
        private val repository: StudyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FlashcardDetailViewModel(deckId, repository) as T
        }
    }
}
