package com.example

import com.example.core.MathTextFormatter
import com.example.data.repository.FRIENDLY_OVERLOAD_ERROR
import com.example.data.repository.StudyRepository
import com.example.model.EducationLevel
import com.example.model.FlashcardDeckType
import com.example.model.QuestionRangeParser
import com.example.model.WritingGenre
import com.example.model.WritingStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class StudyModelsUnitTest {

    @Test
    fun `education level restores safely with default fallback`() {
        assertEquals(EducationLevel.PRIMARY, EducationLevel.fromStored("PRIMARY"))
        assertEquals(EducationLevel.MIDDLE_SCHOOL, EducationLevel.fromStored("MIDDLE_SCHOOL"))
        assertEquals(EducationLevel.HIGH_SCHOOL, EducationLevel.fromStored("HIGH_SCHOOL"))
        assertEquals(EducationLevel.UNIVERSITY, EducationLevel.fromStored("UNIVERSITY"))
        assertEquals(EducationLevel.HIGH_SCHOOL, EducationLevel.fromStored("UNKNOWN"))
    }

    @Test
    fun `study mode enums restore safely with default fallbacks`() {
        assertEquals(FlashcardDeckType.QUIZ_MCQ, FlashcardDeckType.fromStored("QUIZ_MCQ"))
        assertEquals(FlashcardDeckType.CLASSIC_FLIP, FlashcardDeckType.fromStored("CLASSIC_FLIP"))
        assertEquals(FlashcardDeckType.QUIZ_MCQ, FlashcardDeckType.fromStored("UNKNOWN"))

        assertEquals(WritingGenre.EMAIL, WritingGenre.fromStored("EMAIL"))
        assertEquals(WritingGenre.ESSAY, WritingGenre.fromStored("ESSAY"))
        assertEquals(WritingGenre.ESSAY, WritingGenre.fromStored("UNKNOWN"))

        assertEquals(WritingStyle.FORMAL, WritingStyle.fromStored("FORMAL"))
        assertEquals(WritingStyle.EMOTIONAL, WritingStyle.fromStored("EMOTIONAL"))
        assertEquals(WritingStyle.ARGUMENTATIVE, WritingStyle.fromStored("ARGUMENTATIVE"))
        assertEquals(WritingStyle.CONCISE, WritingStyle.fromStored("CONCISE"))
        assertEquals(WritingStyle.FORMAL, WritingStyle.fromStored("UNKNOWN"))
    }

    @Test
    fun `question range parser handles lists ranges duplicates and blank input`() {
        assertEquals(emptyList<Int>(), QuestionRangeParser.parseQuestionNumbers(""))
        assertEquals(emptyList<Int>(), QuestionRangeParser.parseQuestionNumbers("   "))
        assertEquals(listOf(1, 3, 5), QuestionRangeParser.parseQuestionNumbers("1, 3, 5"))
        assertEquals(listOf(1, 2, 3, 4, 5), QuestionRangeParser.parseQuestionNumbers("1-5"))
        assertEquals(listOf(2, 4, 5, 6, 9), QuestionRangeParser.parseQuestionNumbers("2, 4-6, 2, 9"))
        assertEquals(listOf(3, 4, 5), QuestionRangeParser.parseQuestionNumbers("5-3"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `question range parser rejects non numeric token`() {
        QuestionRangeParser.parseQuestionNumbers("abc")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `question range parser rejects zero`() {
        QuestionRangeParser.parseQuestionNumbers("0")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `question range parser rejects overly large range`() {
        QuestionRangeParser.parseQuestionNumbers("1-100")
    }

    @Test
    fun `503 high demand error maps to friendly Vietnamese overload message`() {
        val error503 = RuntimeException("HTTP 503: The model is currently experiencing high demand.")
        assertTrue(StudyRepository.isTransientOverloadError(error503))
        assertEquals(FRIENDLY_OVERLOAD_ERROR, StudyRepository.toFriendlyVietnameseError(error503))
    }

    @Test
    fun `quota exceeded error triggers fallback and surfaces Vietnamese quota message`() {
        val quotaError = RuntimeException(
            "You exceeded your current quota, please check your plan and billing details."
        )
        assertTrue(StudyRepository.isQuotaOrRateLimitError(quotaError))
        val mapped = StudyRepository.toFriendlyVietnameseError(quotaError)
        assertTrue(mapped.contains("Quota Exceeded"))
    }

    @Test
    fun `non-overload error surfaces diagnostic detail instead of masking as 503`() {
        val modelError = IllegalArgumentException("Model gemini-x not found (404)")
        assertFalse(StudyRepository.isTransientOverloadError(modelError))
        val mapped = StudyRepository.toFriendlyVietnameseError(modelError)
        assertTrue(mapped.contains("Model gemini-x not found (404)"))
    }

    @Test
    fun `app check 403 error maps to clear Vietnamese App Check diagnostic`() {
        val appCheckError = RuntimeException("AppCheck token rejected with HTTP 403")
        val mapped = StudyRepository.toFriendlyVietnameseError(appCheckError)
        assertTrue(mapped.contains("App Check"))
        assertTrue(mapped.contains("403"))
    }

    @Test
    fun `network io error maps to friendly Vietnamese network message`() {
        val networkError = IOException("Unable to resolve host")
        assertEquals(
            "Kết nối mạng đang chập chờn. Bạn kiểm tra lại Wi-Fi/4G rồi bấm Thử lại nhé!",
            StudyRepository.toFriendlyVietnameseError(networkError)
        )
    }

    @Test
    fun `math formatter strips dollar latex and formats readable unicode steps`() {
        val raw = "$\$A = (\\mathbf{x^2 - 4x + 4}) - (\\mathbf{x^2 - 4})$$\n* \$x^2 - x^2 = 0\$\n### **Ý 2: Tìm \$x\$**"
        val clean = MathTextFormatter.formatToReadableText(raw, splitSteps = true)
        assertFalse(clean.contains("$"))
        assertFalse(clean.contains("\\mathbf"))
        assertFalse(clean.contains("###"))
        assertTrue(clean.contains("x²"))
        assertTrue(clean.contains("• x² - x² = 0"))
        assertTrue(clean.contains("**Ý 2: Tìm x**"))

        val packedSteps = "Bước 1: Viết lại biểu thức. Bước 2: Khai triển hằng đẳng thức."
        val split = MathTextFormatter.formatToReadableText(packedSteps, splitSteps = true)
        assertTrue(split.contains("Bước 1: Viết lại biểu thức.\n\nBước 2: Khai triển hằng đẳng thức."))
    }
}
