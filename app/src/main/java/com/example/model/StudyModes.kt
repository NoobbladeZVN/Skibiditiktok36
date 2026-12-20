package com.example.model

enum class FlashcardDeckType(val displayName: String) {
    QUIZ_MCQ("Trắc nghiệm ABCD"),
    CLASSIC_FLIP("Thẻ lật truyền thống");

    companion object {
        fun fromStored(value: String): FlashcardDeckType {
            return entries.firstOrNull { it.name == value } ?: QUIZ_MCQ
        }
    }
}

enum class WritingGenre(val displayName: String, val aiDescription: String) {
    EMAIL(
        displayName = "Viết Email",
        aiDescription = "Email chuẩn mực có dòng Tiêu đề (Subject), lời chào mở đầu, nội dung chia đoạn rõ ràng, lời kết và chữ ký."
    ),
    ESSAY(
        displayName = "Viết Văn",
        aiDescription = "Bài văn hoàn chỉnh có bố cục 3 phần rõ ràng (Mở bài, Thân bài chia luận điểm/đoạn mạch lạc, Kết bài ấn tượng)."
    );

    companion object {
        fun fromStored(value: String): WritingGenre {
            return entries.firstOrNull { it.name == value } ?: ESSAY
        }
    }
}

enum class WritingStyle(val displayName: String, val aiInstruction: String) {
    FORMAL(
        displayName = "Trang trọng",
        aiInstruction = "giọng văn lịch sự, chuẩn mực, chuyên nghiệp, dùng từ ngữ chỉn chu và tôn trọng người đọc"
    ),
    EMOTIONAL(
        displayName = "Cảm xúc",
        aiInstruction = "giọng văn giàu cảm xúc, chân thành, tinh tế, giàu hình ảnh gợi tả để chạm đến người đọc"
    ),
    ARGUMENTATIVE(
        displayName = "Lập luận",
        aiInstruction = "giọng văn sắc bén, logic, có luận điểm rõ ràng, lý lẽ thuyết phục và dẫn chứng cụ thể"
    ),
    CONCISE(
        displayName = "Ngắn gọn",
        aiInstruction = "giọng văn súc tích, đi thẳng vào trọng tâm, câu chữ mạch lạc, dễ đọc nhanh"
    );

    companion object {
        fun fromStored(value: String): WritingStyle {
            return entries.firstOrNull { it.name == value } ?: FORMAL
        }
    }
}

enum class HistoryCategory(val displayName: String) {
    ALL("Tất cả"),
    SOLVE("Giải bài"),
    FLASHCARDS("Thẻ nhớ"),
    WRITING("Viết bài")
}

object QuestionRangeParser {
    private const val MAX_EXPANDED_ITEMS = 60

    /**
     * Parses expressions like "1, 3, 5" or "1-10" or "2, 4-6, 9" into sorted distinct integers.
     * Returns an empty list if blank. Throws IllegalArgumentException on malformed non-empty tokens.
     */
    fun parseQuestionNumbers(raw: String): List<Int> {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return emptyList()

        val result = linkedSetOf<Int>()
        val parts = cleaned.split(",", ";", " ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        for (part in parts) {
            if (part.contains("-")) {
                val bounds = part.split("-").map { it.trim() }
                if (bounds.size != 2) {
                    throw IllegalArgumentException("Định dạng khoảng câu '$part' chưa đúng (VD: 1-10).")
                }
                val start = bounds[0].toIntOrNull()
                val end = bounds[1].toIntOrNull()
                if (start == null || end == null || start <= 0 || end <= 0) {
                    throw IllegalArgumentException("Số thứ tự câu phải là số nguyên dương (VD: 1-10).")
                }
                val low = minOf(start, end)
                val high = maxOf(start, end)
                if (high - low + 1 > MAX_EXPANDED_ITEMS) {
                    throw IllegalArgumentException("Mỗi lần tách tối đa $MAX_EXPANDED_ITEMS câu để AI xử lý chính xác.")
                }
                for (num in low..high) {
                    result.add(num)
                }
            } else {
                val number = part.toIntOrNull()
                if (number == null || number <= 0) {
                    throw IllegalArgumentException("Số thứ tự câu '$part' chưa hợp lệ (VD: 1, 3, 5 hoặc 1-10).")
                }
                result.add(number)
            }
            if (result.size > MAX_EXPANDED_ITEMS) {
                throw IllegalArgumentException("Mỗi lần tách tối đa $MAX_EXPANDED_ITEMS câu.")
            }
        }
        return result.sorted()
    }
}
