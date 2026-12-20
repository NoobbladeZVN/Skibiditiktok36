package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DeckWithCards
import com.example.data.local.FlashcardDeckEntity
import com.example.data.local.SessionWithMessages
import com.example.data.local.SolvedSessionEntity
import com.example.data.local.WritingDraftEntity
import com.example.data.repository.StudyRepository
import com.example.model.EducationLevel
import com.example.model.HistoryCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UnifiedHistoryItem {
    val stableKey: String
    val updatedAt: Long
    val category: HistoryCategory

    data class SolvedItem(val data: SessionWithMessages) : UnifiedHistoryItem {
        override val stableKey: String = "solve_${data.session.id}"
        override val updatedAt: Long = data.session.updatedAt
        override val category: HistoryCategory = HistoryCategory.SOLVE
    }

    data class DeckItem(val data: DeckWithCards) : UnifiedHistoryItem {
        override val stableKey: String = "deck_${data.deck.id}"
        override val updatedAt: Long = data.deck.updatedAt
        override val category: HistoryCategory = HistoryCategory.FLASHCARDS
    }

    data class WritingItem(val data: WritingDraftEntity) : UnifiedHistoryItem {
        override val stableKey: String = "write_${data.id}"
        override val updatedAt: Long = data.updatedAt
        override val category: HistoryCategory = HistoryCategory.WRITING
    }
}

class HistoryViewModel(
    private val repository: StudyRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(HistoryCategory.ALL)
    val selectedCategory: StateFlow<HistoryCategory> = _selectedCategory.asStateFlow()

    private val _selectedFilterLevel = MutableStateFlow<EducationLevel?>(null)
    val selectedFilterLevel: StateFlow<EducationLevel?> = _selectedFilterLevel.asStateFlow()

    private val allItemsFlow = combine(
        repository.observeAllSessions(),
        repository.observeAllDecks(),
        repository.observeAllWritingDrafts()
    ) { sessions, decks, drafts ->
        val merged = buildList<UnifiedHistoryItem> {
            sessions.forEach { add(UnifiedHistoryItem.SolvedItem(it)) }
            decks.forEach { add(UnifiedHistoryItem.DeckItem(it)) }
            drafts.forEach { add(UnifiedHistoryItem.WritingItem(it)) }
        }
        merged.sortedByDescending { it.updatedAt }
    }

    val totalCount: StateFlow<Int> = allItemsFlow
        .combine(_searchQuery) { list, _ -> list.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val filteredItems: StateFlow<List<UnifiedHistoryItem>> = combine(
        allItemsFlow,
        _searchQuery,
        _selectedCategory,
        _selectedFilterLevel
    ) { items, query, category, levelFilter ->
        val normalizedQuery = query.trim().lowercase()
        items.filter { item ->
            val matchesCategory = category == HistoryCategory.ALL || item.category == category
            val matchesLevel = when (item) {
                is UnifiedHistoryItem.SolvedItem ->
                    levelFilter == null || item.data.session.educationLevel == levelFilter.name
                is UnifiedHistoryItem.DeckItem ->
                    levelFilter == null || item.data.deck.educationLevel == levelFilter.name
                is UnifiedHistoryItem.WritingItem ->
                    levelFilter == null || item.data.educationLevel == levelFilter.name
            }
            val matchesQuery = if (normalizedQuery.isBlank()) {
                true
            } else {
                when (item) {
                    is UnifiedHistoryItem.SolvedItem -> {
                        val s = item.data.session
                        s.title.lowercase().contains(normalizedQuery) ||
                            s.subject.lowercase().contains(normalizedQuery) ||
                            s.problemText.lowercase().contains(normalizedQuery) ||
                            s.finalAnswer.lowercase().contains(normalizedQuery)
                    }
                    is UnifiedHistoryItem.DeckItem -> {
                        val d = item.data.deck
                        d.title.lowercase().contains(normalizedQuery) ||
                            d.subject.lowercase().contains(normalizedQuery) ||
                            d.sourceText.lowercase().contains(normalizedQuery)
                    }
                    is UnifiedHistoryItem.WritingItem -> {
                        val w = item.data
                        w.title.lowercase().contains(normalizedQuery) ||
                            w.topic.lowercase().contains(normalizedQuery) ||
                            w.content.lowercase().contains(normalizedQuery)
                    }
                }
            }
            matchesCategory && matchesLevel && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: HistoryCategory) {
        _selectedCategory.value = category
    }

    fun selectFilterLevel(level: EducationLevel?) {
        _selectedFilterLevel.value = level
    }

    fun deleteSession(session: SolvedSessionEntity) {
        viewModelScope.launch { repository.deleteSession(session) }
    }

    fun deleteDeck(deck: FlashcardDeckEntity) {
        viewModelScope.launch { repository.deleteDeck(deck) }
    }

    fun deleteWritingDraft(draft: WritingDraftEntity) {
        viewModelScope.launch { repository.deleteWritingDraft(draft) }
    }

    class Factory(
        private val repository: StudyRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HistoryViewModel(repository) as T
        }
    }
}
