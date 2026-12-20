package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.core.ImageUtils
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DeckWithCards
import com.example.data.local.FlashcardDeckEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.SessionWithMessages
import com.example.data.local.SolvedSessionEntity
import com.example.data.local.StudyDao
import com.example.data.local.WritingDraftEntity
import com.example.model.EducationLevel
import com.example.model.FlashcardDeckType
import com.example.model.WritingGenre
import com.example.model.WritingStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException

private const val TAG = "StudyRepository"
private const val PRIMARY_MODEL = "gemini-3.8-flash"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val MAX_PRIMARY_RETRIES = 2
private const val MAX_FALLBACK_RETRIES = 1
private const val REQUEST_TIMEOUT_MS = 35_000L

const val FRIENDLY_OVERLOAD_ERROR =
    "Máy chủ AI đang hơi đông bạn học, hãy bấm Thử lại sau vài giây nhé!"

data class GeneratedSolution(
    val subject: String,
    val title: String,
    val finalAnswer: String,
    val detailedSteps: String,
    val similarExercise: String,
    val similarExerciseHint: String
)

class StudyRepository(private val studyDao: StudyDao) {

    // Solver models
    private val primarySolverModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = StudyAiSchemas.solverConfig,
            systemInstruction = StudyAiSchemas.solverSystemInstruction
        )
    }
    private val fallbackSolverModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = StudyAiSchemas.solverConfig,
            systemInstruction = StudyAiSchemas.solverSystemInstruction
        )
    }

    // Chat models
    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = StudyAiSchemas.chatSystemInstruction
        )
    }
    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = StudyAiSchemas.chatSystemInstruction
        )
    }

    // Flashcard Quiz (ABCD) models
    private val primaryQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = StudyAiSchemas.quizDeckConfig,
            systemInstruction = StudyAiSchemas.quizDeckSystemInstruction
        )
    }
    private val fallbackQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = StudyAiSchemas.quizDeckConfig,
            systemInstruction = StudyAiSchemas.quizDeckSystemInstruction
        )
    }

    // Flashcard Classic Flip models
    private val primaryFlipModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = StudyAiSchemas.classicDeckConfig,
            systemInstruction = StudyAiSchemas.classicDeckSystemInstruction
        )
    }
    private val fallbackFlipModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = StudyAiSchemas.classicDeckConfig,
            systemInstruction = StudyAiSchemas.classicDeckSystemInstruction
        )
    }

    // Writing models
    private val primaryWritingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = StudyAiSchemas.writingConfig,
            systemInstruction = StudyAiSchemas.writingSystemInstruction
        )
    }
    private val fallbackWritingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = StudyAiSchemas.writingConfig,
            systemInstruction = StudyAiSchemas.writingSystemInstruction
        )
    }

    // Reactive Room streams
    fun observeAllSessions(): Flow<List<SessionWithMessages>> =
        studyDao.observeAllSessionsWithMessages()

    fun observeSessionById(sessionId: Long): Flow<SessionWithMessages?> =
        studyDao.observeSessionById(sessionId)

    fun observeAllDecks(): Flow<List<DeckWithCards>> =
        studyDao.observeAllDecksWithCards()

    fun observeDeckById(deckId: Long): Flow<DeckWithCards?> =
        studyDao.observeDeckById(deckId)

    fun observeAllWritingDrafts(): Flow<List<WritingDraftEntity>> =
        studyDao.observeAllWritingDrafts()

    fun observeWritingDraftById(draftId: Long): Flow<WritingDraftEntity?> =
        studyDao.observeWritingDraftById(draftId)

    // Mode 1: Solve problem
    suspend fun solveAndSaveProblem(
        level: EducationLevel,
        problemText: String,
        localImagePath: String?
    ): Long {
        val bitmap: Bitmap? = localImagePath?.let { ImageUtils.loadBitmapFromPath(it) }
        val trimmedText = problemText.trim()

        val instruction = buildString {
            append("Cấp học của người học: ${level.displayName} (${level.gradeSubtitle}).\n")
            append("Yêu cầu sư phạm: ${level.aiInstruction}\n\n")
            if (trimmedText.isNotBlank()) {
                append("Đề bài / yêu cầu của học sinh:\n$trimmedText\n\n")
            } else {
                append("Hãy đọc đề bài trong hình ảnh đính kèm và giải đầy đủ.\n\n")
            }
            append(
                "Hãy phân tích và trả về kết quả đúng cấu trúc gồm:\n" +
                    "- Đáp án chốt\n" +
                    "- Các bước giải chi tiết\n" +
                    "- 1 bài tập tương tự kèm gợi ý tự kiểm tra."
            )
        }

        val requestContent = content {
            if (bitmap != null) image(bitmap)
            text(instruction)
        }

        val rawJson = executeJsonWithRetryAndFallback(
            label = "solver",
            primaryModel = primarySolverModel,
            fallbackModel = fallbackSolverModel,
            requestContent = requestContent
        )
        val parsed = parseSolutionJson(rawJson)
        val now = System.currentTimeMillis()
        val session = SolvedSessionEntity(
            educationLevel = level.name,
            subject = parsed.subject,
            title = parsed.title,
            problemText = trimmedText,
            imagePath = localImagePath,
            finalAnswer = parsed.finalAnswer,
            detailedSteps = parsed.detailedSteps,
            similarExercise = parsed.similarExercise,
            similarExerciseHint = parsed.similarExerciseHint,
            createdAt = now,
            updatedAt = now
        )
        return studyDao.insertSession(session)
    }

    // Mode 2: Flashcards (Quiz ABCD & Classic Flip)
    suspend fun generateAndSaveFlashcardDeck(
        level: EducationLevel,
        deckType: FlashcardDeckType,
        sourceText: String,
        localImagePath: String?,
        questionNumbers: List<Int>,
        questionFilterRaw: String
    ): Long {
        val bitmap: Bitmap? = localImagePath?.let { ImageUtils.loadBitmapFromPath(it) }
        val trimmedText = sourceText.trim()

        val prompt = buildString {
            append("Cấp học: ${level.displayName} (${level.gradeSubtitle}).\n")
            if (deckType == FlashcardDeckType.QUIZ_MCQ) {
                if (questionNumbers.isNotEmpty()) {
                    append("CHỈ tách các câu hỏi có số thứ tự sau: ${questionNumbers.joinToString(", ")}.\n")
                } else {
                    append("Hãy tách tất cả câu hỏi trắc nghiệm có trong ảnh/văn bản (tối đa 15 câu rõ nhất).\n")
                }
                append("Mỗi câu bắt buộc có đủ 4 lựa chọn A, B, C, D, đáp án đúng (A/B/C/D) và giải thích chi tiết lý do.\n\n")
            } else {
                append("Hãy tạo bộ thẻ lật truyền thống giúp học sinh ghi nhớ nhanh kiến thức trọng tâm từ ảnh/văn bản sau.\n")
                append("Mặt trước ngắn gọn là câu hỏi hoặc từ khóa. Mặt sau là đáp án và giải thích dễ nhớ.\n\n")
            }
            if (trimmedText.isNotBlank()) {
                append("Nội dung người dùng cung cấp:\n$trimmedText")
            } else {
                append("Nội dung đề bài / bài học nằm trong hình ảnh đính kèm.")
            }
        }

        val requestContent = content {
            if (bitmap != null) image(bitmap)
            text(prompt)
        }

        val rawJson = if (deckType == FlashcardDeckType.QUIZ_MCQ) {
            executeJsonWithRetryAndFallback(
                label = "quiz_deck",
                primaryModel = primaryQuizModel,
                fallbackModel = fallbackQuizModel,
                requestContent = requestContent
            )
        } else {
            executeJsonWithRetryAndFallback(
                label = "flip_deck",
                primaryModel = primaryFlipModel,
                fallbackModel = fallbackFlipModel,
                requestContent = requestContent
            )
        }

        val json = JSONObject(stripCodeFence(rawJson))
        val subject = json.optString("subject", "Tổng hợp").ifBlank { "Tổng hợp" }
        val title = json.optString("title", deckType.displayName).ifBlank { deckType.displayName }
        val cardsArray = json.optJSONArray("cards")
            ?: throw IllegalStateException("AI chưa tạo được thẻ nào từ nội dung này. Bạn hãy thử chụp rõ hơn hoặc bổ sung văn bản nhé!")

        if (cardsArray.length() == 0) {
            throw IllegalStateException("Không tìm thấy câu hỏi hoặc nội dung phù hợp để tách thẻ.")
        }

        val now = System.currentTimeMillis()
        val deckId = studyDao.insertDeck(
            FlashcardDeckEntity(
                deckType = deckType.name,
                educationLevel = level.name,
                subject = subject,
                title = title,
                sourceText = trimmedText,
                imagePath = localImagePath,
                questionFilter = questionFilterRaw.trim(),
                createdAt = now,
                updatedAt = now
            )
        )

        val entities = buildList {
            for (i in 0 until cardsArray.length()) {
                val obj = cardsArray.optJSONObject(i) ?: continue
                if (deckType == FlashcardDeckType.QUIZ_MCQ) {
                    val correct = obj.optString("correctOption", "A").trim().uppercase().take(1)
                    val safeCorrect = if (correct in listOf("A", "B", "C", "D")) correct else "A"
                    add(
                        FlashcardEntity(
                            deckId = deckId,
                            orderIndex = obj.optInt("questionNumber", i + 1).takeIf { it > 0 } ?: (i + 1),
                            question = obj.optString("question", "").ifBlank { "Câu hỏi ${i + 1}" },
                            optionA = obj.optString("optionA", "Phương án A"),
                            optionB = obj.optString("optionB", "Phương án B"),
                            optionC = obj.optString("optionC", "Phương án C"),
                            optionD = obj.optString("optionD", "Phương án D"),
                            correctOption = safeCorrect,
                            answerExplanation = obj.optString("answerExplanation", "Xem lại lý thuyết liên quan để củng cố kiến thức.")
                        )
                    )
                } else {
                    val front = obj.optString("front", "").trim()
                    val back = obj.optString("back", "").trim()
                    if (front.isNotBlank() || back.isNotBlank()) {
                        add(
                            FlashcardEntity(
                                deckId = deckId,
                                orderIndex = i + 1,
                                question = front.ifBlank { "Thẻ ghi nhớ ${i + 1}" },
                                optionA = "",
                                optionB = "",
                                optionC = "",
                                optionD = "",
                                correctOption = "",
                                answerExplanation = back.ifBlank { "Chưa có giải thích." }
                            )
                        )
                    }
                }
            }
        }

        if (entities.isEmpty()) {
            studyDao.deleteDeckById(deckId)
            throw IllegalStateException("Không tạo được thẻ hợp lệ. Vui lòng thử lại với nội dung rõ hơn.")
        }

        studyDao.insertCards(entities)
        return deckId
    }

    suspend fun answerQuizCard(deckId: Long, cardId: Long, selectedOption: String) {
        studyDao.updateCardSelectedOption(cardId, selectedOption)
        studyDao.updateDeckTimestamp(deckId, System.currentTimeMillis())
    }

    suspend fun markCardMastered(deckId: Long, cardId: Long, mastered: Boolean) {
        studyDao.updateCardMastered(cardId, mastered)
        studyDao.updateDeckTimestamp(deckId, System.currentTimeMillis())
    }

    suspend fun resetDeckProgress(deckId: Long) {
        studyDao.resetDeckProgress(deckId)
        studyDao.updateDeckTimestamp(deckId, System.currentTimeMillis())
    }

    suspend fun deleteDeck(deck: FlashcardDeckEntity) {
        ImageUtils.deleteProblemImage(deck.imagePath)
        studyDao.deleteDeckById(deck.id)
    }

    // Mode 3: Writing (Email & Essay)
    suspend fun generateAndSaveWriting(
        level: EducationLevel,
        genre: WritingGenre,
        style: WritingStyle,
        topic: String
    ): Long {
        val trimmedTopic = topic.trim()
        val prompt = buildString {
            append("Thể loại: ${genre.displayName} — ${genre.aiDescription}\n")
            append("Cấp học người viết: ${level.displayName} (${level.gradeSubtitle}).\n")
            append("Phong cách: ${style.displayName} (${style.aiInstruction}).\n\n")
            append("Chủ đề / các ý chính:\n$trimmedTopic\n\n")
            append("Hãy viết hoàn chỉnh, tự nhiên, bố cục rõ ràng và kèm 2-3 mẹo ngắn giúp ghi điểm cao.")
        }

        val rawJson = executeJsonWithRetryAndFallback(
            label = "writing",
            primaryModel = primaryWritingModel,
            fallbackModel = fallbackWritingModel,
            requestContent = content { text(prompt) }
        )

        val json = JSONObject(stripCodeFence(rawJson))
        val now = System.currentTimeMillis()
        val draft = WritingDraftEntity(
            genre = genre.name,
            style = style.name,
            educationLevel = level.name,
            topic = trimmedTopic,
            title = json.optString("title", genre.displayName).ifBlank { genre.displayName },
            content = json.optString("content", "").ifBlank { "AI chưa tạo được nội dung. Vui lòng thử lại." },
            keyPointsNote = json.optString("keyPointsNote", ""),
            createdAt = now,
            updatedAt = now
        )
        return studyDao.insertWritingDraft(draft)
    }

    suspend fun deleteWritingDraft(draft: WritingDraftEntity) {
        studyDao.deleteWritingDraftById(draft.id)
    }

    // Follow-up streaming chat for solved problems
    fun streamFollowUpReply(
        session: SolvedSessionEntity,
        priorMessages: List<ChatMessageEntity>,
        question: String
    ): Flow<String> = flow {
        val level = EducationLevel.fromStored(session.educationLevel)
        val attachedBitmap = session.imagePath?.let { ImageUtils.loadBitmapFromPath(it, 1200) }

        val history = buildList {
            add(
                content("user") {
                    if (attachedBitmap != null) image(attachedBitmap)
                    text(
                        buildString {
                            append("Cấp học: ${level.displayName} (${level.gradeSubtitle}).\n")
                            if (session.problemText.isNotBlank()) {
                                append("Đề bài: ${session.problemText}")
                            } else {
                                append("Đề bài nằm trong ảnh đính kèm.")
                            }
                        }
                    )
                }
            )
            add(
                content("model") {
                    text(
                        """
                        1. Đáp án chốt:
                        ${session.finalAnswer}

                        2. Các bước giải chi tiết:
                        ${session.detailedSteps}

                        3. Bài tập tương tự:
                        ${session.similarExercise}
                        """.trimIndent()
                    )
                }
            )
            priorMessages.forEach { msg ->
                add(content(if (msg.isUser) "user" else "model") { text(msg.content) })
            }
        }

        var succeeded = false
        for (attempt in 0..MAX_PRIMARY_RETRIES) {
            val accumulated = StringBuilder()
            try {
                streamFromModel(primaryChatModel, history, question, accumulated) { partial ->
                    emit(partial)
                }
                succeeded = true
                break
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Primary chat attempt ${attempt + 1} timed out", e)
                if (accumulated.isNotEmpty()) throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Primary chat attempt ${attempt + 1} failed: ${e.message}", e)
                if (accumulated.isNotEmpty()) throw e
                if (isQuotaOrRateLimitError(e) || isModelUnavailableError(e)) break
                if (!isTransientOverloadError(e)) throw e
            }
            if (attempt < MAX_PRIMARY_RETRIES) {
                delay(800L * (attempt + 1))
            }
        }

        if (!succeeded) {
            Log.i(TAG, "Switching follow-up chat to fallback model $FALLBACK_MODEL")
            val accumulated = StringBuilder()
            streamFromModel(fallbackChatModel, history, question, accumulated) { partial ->
                emit(partial)
            }
        }
    }

    suspend fun saveChatTurn(sessionId: Long, isUser: Boolean, content: String) {
        val now = System.currentTimeMillis()
        studyDao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                isUser = isUser,
                content = content,
                createdAt = now
            )
        )
        studyDao.updateSessionTimestamp(sessionId, now)
    }

    suspend fun deleteSession(session: SolvedSessionEntity) {
        ImageUtils.deleteProblemImage(session.imagePath)
        studyDao.deleteSessionById(session.id)
    }

    // Shared retry + fallback engine across all Gemini JSON calls
    private suspend fun executeJsonWithRetryAndFallback(
        label: String,
        primaryModel: GenerativeModel,
        fallbackModel: GenerativeModel,
        requestContent: Content
    ): String {
        var lastError: Throwable? = null

        for (attempt in 0..MAX_PRIMARY_RETRIES) {
            try {
                val response = withTimeout(REQUEST_TIMEOUT_MS) {
                    primaryModel.generateContent(requestContent)
                }
                val text = response.text
                if (!text.isNullOrBlank()) return text
                throw IllegalStateException("Model $PRIMARY_MODEL trả về nội dung trống.")
            } catch (e: TimeoutCancellationException) {
                lastError = e
                Log.w(TAG, "[$label] Primary ($PRIMARY_MODEL) attempt ${attempt + 1} timed out", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "[$label] Primary ($PRIMARY_MODEL) attempt ${attempt + 1} failed: ${e.message}", e)
                if (isQuotaOrRateLimitError(e) || isModelUnavailableError(e)) break
                if (!isTransientOverloadError(e)) throw e
            }
            if (attempt < MAX_PRIMARY_RETRIES) {
                delay(800L * (attempt + 1))
            }
        }

        Log.i(TAG, "[$label] Switching to fallback model $FALLBACK_MODEL")
        for (attempt in 0..MAX_FALLBACK_RETRIES) {
            try {
                val fallbackResponse = withTimeout(REQUEST_TIMEOUT_MS) {
                    fallbackModel.generateContent(requestContent)
                }
                val fallbackText = fallbackResponse.text
                if (!fallbackText.isNullOrBlank()) return fallbackText
                throw IllegalStateException("Model $FALLBACK_MODEL trả về nội dung trống.")
            } catch (e: TimeoutCancellationException) {
                lastError = e
                Log.w(TAG, "[$label] Fallback ($FALLBACK_MODEL) attempt ${attempt + 1} timed out", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.e(TAG, "[$label] Fallback ($FALLBACK_MODEL) attempt ${attempt + 1} failed: ${e.message}", e)
                if (!isTransientOverloadError(e)) throw e
            }
            if (attempt < MAX_FALLBACK_RETRIES) {
                delay(1_000L)
            }
        }

        throw lastError ?: IllegalStateException(FRIENDLY_OVERLOAD_ERROR)
    }

    private suspend fun streamFromModel(
        model: GenerativeModel,
        history: List<Content>,
        question: String,
        accumulated: StringBuilder,
        onPartial: suspend (String) -> Unit
    ) {
        val chat = model.startChat(history = history)
        withTimeout(REQUEST_TIMEOUT_MS) {
            chat.sendMessageStream(question).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    onPartial(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("AI chưa trả về nội dung.")
        }
    }

    private fun stripCodeFence(rawJson: String): String {
        val text = rawJson.trim()
        return if (text.startsWith("```")) {
            text.removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        } else {
            text
        }
    }

    private fun parseSolutionJson(rawJson: String): GeneratedSolution {
        val json = JSONObject(stripCodeFence(rawJson))
        return GeneratedSolution(
            subject = json.optString("subject", "Tổng hợp").ifBlank { "Tổng hợp" },
            title = json.optString("title", "Bài giải ôn thi").ifBlank { "Bài giải ôn thi" },
            finalAnswer = json.optString("finalAnswer", "").ifBlank { "Chưa có đáp án chốt." },
            detailedSteps = json.optString("detailedSteps", "").ifBlank { "Chưa có lời giải chi tiết." },
            similarExercise = json.optString("similarExercise", "").ifBlank {
                "Hãy thử thay đổi số liệu trong đề bài trên để tự luyện lại."
            },
            similarExerciseHint = json.optString("similarExerciseHint", "")
        )
    }

    companion object {
        fun isTransientOverloadError(throwable: Throwable): Boolean {
            var current: Throwable? = throwable
            while (current != null) {
                if (current is TimeoutCancellationException) return true
                val msg = current.message?.lowercase().orEmpty()
                if (
                    msg.contains("503") ||
                    msg.contains("high demand") ||
                    msg.contains("overload") ||
                    msg.contains("unavailable") ||
                    msg.contains("try again later") ||
                    msg.contains("temporarily") ||
                    msg.contains("deadline")
                ) {
                    return true
                }
                current = current.cause
            }
            return false
        }

        fun isQuotaOrRateLimitError(throwable: Throwable): Boolean {
            var current: Throwable? = throwable
            while (current != null) {
                val msg = current.message?.lowercase().orEmpty()
                if (
                    msg.contains("exceeded your current quota") ||
                    msg.contains("quota") ||
                    msg.contains("rate-limits") ||
                    msg.contains("rate limit") ||
                    msg.contains("resource exhausted") ||
                    msg.contains("429") ||
                    msg.contains("too many requests") ||
                    msg.contains("billing details")
                ) {
                    return true
                }
                current = current.cause
            }
            return false
        }

        private fun isModelUnavailableError(throwable: Throwable): Boolean {
            var current: Throwable? = throwable
            while (current != null) {
                val msg = current.message?.lowercase().orEmpty()
                if (
                    msg.contains("404") ||
                    msg.contains("not found") ||
                    msg.contains("not_found") ||
                    msg.contains("unsupported")
                ) {
                    return true
                }
                current = current.cause
            }
            return false
        }

        fun toFriendlyVietnameseError(throwable: Throwable): String {
            if (isQuotaOrRateLimitError(throwable)) {
                return "Dự án AI Studio / Firebase đã hết hạn mức gọi miễn phí (Quota Exceeded). Hãy kiểm tra gói & hạn mức tại Google AI Studio hoặc đợi ít phút rồi bấm Thử lại nhé!"
            }
            if (isTransientOverloadError(throwable)) {
                return FRIENDLY_OVERLOAD_ERROR
            }
            var current: Throwable? = throwable
            while (current != null) {
                val msg = current.message?.lowercase().orEmpty()
                if (
                    msg.contains("403") ||
                    msg.contains("app check") ||
                    msg.contains("appcheck") ||
                    msg.contains("attestation") ||
                    msg.contains("permission_denied") ||
                    msg.contains("permission denied")
                ) {
                    val detail = current.message?.take(140) ?: "HTTP 403"
                    return "Lỗi xác thực Firebase App Check ($detail). Hãy mở lại ứng dụng hoặc kiểm tra cấu hình App Check."
                }
                if (
                    current is IOException ||
                    msg.contains("network") ||
                    msg.contains("unable to resolve host") ||
                    msg.contains("failed to connect") ||
                    msg.contains("socket")
                ) {
                    return "Kết nối mạng đang chập chờn. Bạn kiểm tra lại Wi-Fi/4G rồi bấm Thử lại nhé!"
                }
                current = current.cause
            }
            val rawDetail = throwable.localizedMessage?.take(180)
                ?: throwable.javaClass.simpleName
            return "Không thể xử lý lúc này ($rawDetail). Bạn hãy bấm Thử lại nhé!"
        }
    }
}
