package com.example.data.repository

import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig

object StudyAiSchemas {

    private const val NO_LATEX_RULE =
        "TUYỆT ĐỐI KHÔNG dùng cú pháp LaTeX hay dấu đô-la ($, $$, \\frac, \\mathbf, \\text, \\sqrt). " +
            "Hãy viết ký hiệu toán học trực tiếp bằng Unicode như sách giáo khoa: x², x³, √, ±, ≤, ≥, ≠, ⇒, ⇔, ×, ÷, phân số viết a/b."

    val solutionSchema = Schema.obj(
        properties = mapOf(
            "subject" to Schema.string(
                description = "Môn học ngắn gọn bằng tiếng Việt (VD: Toán, Vật lý, Hóa học, Ngữ văn, Tiếng Anh, Sinh học, Tin học)"
            ),
            "title" to Schema.string(
                description = "Tiêu đề ngắn gọn mô tả dạng bài tập (tối đa 10 từ)"
            ),
            "finalAnswer" to Schema.string(
                description = "Đáp án chốt ngắn gọn, chính xác, không dùng dấu $ hay ký tự LaTeX"
            ),
            "detailedSteps" to Schema.string(
                description = "Các bước giải ngắn gọn, mỗi bước xuống dòng riêng (Bước 1: ...\\nBước 2: ...), dùng ký hiệu Unicode và tuyệt đối không dùng dấu $"
            ),
            "similarExercise" to Schema.string(
                description = "1 bài tập tương tự cùng dạng, không dùng dấu $ hay LaTeX"
            ),
            "similarExerciseHint" to Schema.string(
                description = "Gợi ý ngắn gọn và đáp số của bài tập tương tự, không dùng dấu $"
            )
        )
    )

    val quizDeckSchema = Schema.obj(
        properties = mapOf(
            "subject" to Schema.string(
                description = "Môn học ngắn gọn bằng tiếng Việt"
            ),
            "title" to Schema.string(
                description = "Tên bộ thẻ trắc nghiệm (tối đa 10 từ)"
            ),
            "cards" to Schema.array(
                description = "Danh sách các câu hỏi trắc nghiệm ABCD đã tách",
                items = Schema.obj(
                    properties = mapOf(
                        "questionNumber" to Schema.integer(
                            description = "Số thứ tự câu hỏi gốc nếu có (bắt đầu từ 1)"
                        ),
                        "question" to Schema.string(
                            description = "Nội dung câu hỏi đầy đủ, rõ ràng, không dùng dấu $"
                        ),
                        "optionA" to Schema.string(
                            description = "Nội dung phương án A (không cần lặp lại chữ 'A.' ở đầu)"
                        ),
                        "optionB" to Schema.string(
                            description = "Nội dung phương án B (không cần lặp lại chữ 'B.' ở đầu)"
                        ),
                        "optionC" to Schema.string(
                            description = "Nội dung phương án C (không cần lặp lại chữ 'C.' ở đầu)"
                        ),
                        "optionD" to Schema.string(
                            description = "Nội dung phương án D (không cần lặp lại chữ 'D.' ở đầu)"
                        ),
                        "correctOption" to Schema.enumeration(
                            values = listOf("A", "B", "C", "D"),
                            description = "Ký tự đáp án đúng duy nhất: A, B, C hoặc D"
                        ),
                        "answerExplanation" to Schema.string(
                            description = "Giải thích chi tiết, ngắn gọn và dễ hiểu lý do tại sao chọn đáp án đó"
                        )
                    )
                )
            )
        )
    )

    val classicDeckSchema = Schema.obj(
        properties = mapOf(
            "subject" to Schema.string(
                description = "Môn học hoặc chủ đề ngắn gọn bằng tiếng Việt"
            ),
            "title" to Schema.string(
                description = "Tên bộ thẻ lật ghi nhớ (tối đa 10 từ)"
            ),
            "cards" to Schema.array(
                description = "Danh sách thẻ lật (mặt trước là câu hỏi/từ khóa, mặt sau là đáp án/giải thích)",
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string(
                            description = "Mặt trước: chỉ ghi ngắn gọn 1 câu hỏi, khái niệm hoặc từ khóa cần nhớ"
                        ),
                        "back" to Schema.string(
                            description = "Mặt sau: đáp án rõ ràng kèm giải thích/ví dụ ngắn gọn để dễ thuộc"
                        )
                    )
                )
            )
        )
    )

    val writingSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(
                description = "Tiêu đề bài viết hoặc dòng Subject ngắn gọn cho email"
            ),
            "content" to Schema.string(
                description = "Toàn bộ nội dung bài viết/email hoàn chỉnh, chia đoạn rõ ràng bằng xuống dòng, không dùng markdown ### hoặc dấu $"
            ),
            "keyPointsNote" to Schema.string(
                description = "2 đến 3 mẹo ngắn gọn giúp đạt điểm cao hoặc gây ấn tượng với bài viết này"
            )
        )
    )

    val solverConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = solutionSchema
    }

    val quizDeckConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = quizDeckSchema
    }

    val classicDeckConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = classicDeckSchema
    }

    val writingConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = writingSchema
    }

    val solverSystemInstruction = content {
        text(
            "Bạn là gia sư AI xuất sắc của ứng dụng 'Học não to', giúp học sinh và sinh viên Việt Nam ôn thi cuối kỳ đạt điểm 10. " +
                "Quy tắc trình bày BẮT BUỘC:\n" +
                "1. Luôn trả lời bằng tiếng Việt ngắn gọn, súc tích, đúng trọng tâm và chuẩn cấp học.\n" +
                "2. $NO_LATEX_RULE\n" +
                "3. Trong phần các bước giải chi tiết, mỗi bước bắt buộc xuống 1 dòng mới (ví dụ: 'Bước 1: ...\\nBước 2: ...'), KHÔNG viết dồn thành 1 đoạn dài và KHÔNG viết lời tự kiểm tra nháp.\n" +
                "4. Nếu ảnh mờ hoặc thiếu dữ kiện, hãy nêu rõ phần đọc được rồi hướng dẫn giải chính xác nhất có thể."
        )
    }

    val chatSystemInstruction = content {
        text(
            "Bạn là gia sư AI thân thiện của 'Học não to'. Hãy giải đáp thắc mắc tiếp nối bằng tiếng Việt thật gọn gàng, dễ hiểu và đúng cấp học.\n" +
                "Quy tắc trình bày BẮT BUỘC:\n" +
                "- $NO_LATEX_RULE\n" +
                "- KHÔNG dùng tiêu đề ### hay gạch ngang ---.\n" +
                "- Chia ý ngắn gọn bằng gạch đầu dòng (•) và xuống dòng thoáng."
        )
    }

    val quizDeckSystemInstruction = content {
        text(
            "Bạn là chuyên gia biên soạn đề thi trắc nghiệm của 'Học não to'. Nhiệm vụ: tách chính xác câu hỏi trắc nghiệm từ ảnh hoặc văn bản thành các thẻ câu hỏi ABCD riêng biệt.\n" +
                "Quy tắc BẮT BUỘC:\n" +
                "1. Nếu người dùng chỉ định số thứ tự câu (ví dụ 1, 3, 5 hoặc 1-10), CHỈ tách đúng các câu đó (nếu tồn tại trong đề).\n" +
                "2. Nếu câu gốc trong ảnh/văn bản có đủ 4 đáp án A, B, C, D thì giữ nguyên trung thực và không lặp lại tiền tố 'A.', 'B.', 'C.', 'D.' trong nội dung phương án.\n" +
                "3. Nếu người dùng cung cấp kiến thức chưa có đáp án ABCD, hãy tự biên soạn câu hỏi trắc nghiệm sát ý nhất.\n" +
                "4. Luôn giải chi tiết và chính xác lý do chọn đáp án đúng bằng tiếng Việt dễ hiểu.\n" +
                "5. $NO_LATEX_RULE"
        )
    }

    val classicDeckSystemInstruction = content {
        text(
            "Bạn là gia sư chuyên tạo Flashcard ghi nhớ siêu tốc của 'Học não to'.\n" +
                "Quy tắc BẮT BUỘC:\n" +
                "1. Mặt trước CHỈ chứa 1 câu hỏi ngắn hoặc 1 từ khóa/khái niệm/công thức cần nhớ — tuyệt đối không tiết lộ đáp án ở mặt trước.\n" +
                "2. Mặt sau trình bày đáp án súc tích kèm giải thích hoặc ví dụ ngắn dễ nhớ.\n" +
                "3. Tạo tối thiểu 4 và tối đa 15 thẻ chất lượng cao, phủ kín ý trọng tâm trong ảnh/nội dung người dùng gửi.\n" +
                "4. $NO_LATEX_RULE"
        )
    }

    val writingSystemInstruction = content {
        text(
            "Bạn là gia sư luyện viết tiếng Việt xuất sắc của 'Học não to'.\n" +
                "Quy tắc BẮT BUỘC:\n" +
                "1. Tạo bài viết hoàn chỉnh, tự nhiên, mạch lạc, đúng thể loại (Email hoặc Bài văn), đúng cấp học và đúng phong cách người dùng chọn.\n" +
                "2. Với Email: trình bày rõ dòng 'Tiêu đề:', lời chào, các đoạn nội dung lịch sự, lời kết và chữ ký (để trống chỗ [Tên của bạn] nếu người dùng chưa nêu tên).\n" +
                "3. Với Bài văn: trình bày rõ các đoạn Mở bài, Thân bài và Kết bài mượt mà, giàu giá trị ôn thi.\n" +
                "4. KHÔNG dùng ký tự markdown thô (###, ***, ---) và $NO_LATEX_RULE"
        )
    }
}
