package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {

    // Solved Problem Sessions & Chat
    @Transaction
    @Query("SELECT * FROM solved_sessions ORDER BY updatedAt DESC")
    fun observeAllSessionsWithMessages(): Flow<List<SessionWithMessages>>

    @Transaction
    @Query("SELECT * FROM solved_sessions WHERE id = :sessionId")
    fun observeSessionById(sessionId: Long): Flow<SessionWithMessages?>

    @Query("SELECT * FROM solved_sessions WHERE id = :sessionId")
    suspend fun getSessionOnce(sessionId: Long): SolvedSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SolvedSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("UPDATE solved_sessions SET updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionTimestamp(sessionId: Long, updatedAt: Long)

    @Query("DELETE FROM solved_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    // Flashcard Decks & Cards
    @Transaction
    @Query("SELECT * FROM flashcard_decks ORDER BY updatedAt DESC")
    fun observeAllDecksWithCards(): Flow<List<DeckWithCards>>

    @Transaction
    @Query("SELECT * FROM flashcard_decks WHERE id = :deckId")
    fun observeDeckById(deckId: Long): Flow<DeckWithCards?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeck(deck: FlashcardDeckEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<FlashcardEntity>)

    @Query("UPDATE flashcards SET selectedOption = :selectedOption WHERE id = :cardId")
    suspend fun updateCardSelectedOption(cardId: Long, selectedOption: String?)

    @Query("UPDATE flashcards SET isMastered = :isMastered WHERE id = :cardId")
    suspend fun updateCardMastered(cardId: Long, isMastered: Boolean)

    @Query("UPDATE flashcards SET selectedOption = NULL, isMastered = 0 WHERE deckId = :deckId")
    suspend fun resetDeckProgress(deckId: Long)

    @Query("UPDATE flashcard_decks SET updatedAt = :updatedAt WHERE id = :deckId")
    suspend fun updateDeckTimestamp(deckId: Long, updatedAt: Long)

    @Query("DELETE FROM flashcard_decks WHERE id = :deckId")
    suspend fun deleteDeckById(deckId: Long)

    // Writing Drafts
    @Query("SELECT * FROM writing_drafts ORDER BY updatedAt DESC")
    fun observeAllWritingDrafts(): Flow<List<WritingDraftEntity>>

    @Query("SELECT * FROM writing_drafts WHERE id = :draftId")
    fun observeWritingDraftById(draftId: Long): Flow<WritingDraftEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWritingDraft(draft: WritingDraftEntity): Long

    @Query("DELETE FROM writing_drafts WHERE id = :draftId")
    suspend fun deleteWritingDraftById(draftId: Long)
}
