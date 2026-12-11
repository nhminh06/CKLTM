package com.exam.wayground.data.model

data class UserDTO(
    val id: Int,
    val username: String,
    val fullName: String,
    val role: String,
    val token: String? = null
)

data class QuizDTO(
    val id: Int,
    val title: String,
    val description: String?,
    val teacherName: String,
    val timeLimitMinutes: Int,
    val questionCount: Int
)

data class QuizDetailDTO(
    val quiz: QuizDTO,
    val questions: List<QuestionDTO>
)

data class QuestionDTO(
    val id: Int = 0,
    val content: String,
    val options: List<String>,
    val correctIndex: Int? = null,
    val remainingMillis: Long = 0
)

data class SessionDTO(
    val sessionId: Int,
    val roomPin: String,
    val quizTitle: String,
    val timeLimitMinutes: Int,
    val active: Boolean
)

data class ExamResultDTO(
    val submissionId: Int = 0,
    val studentName: String,
    val score: Int,
    val totalQuestions: Int,
    val gradeScale10: Double,
    val submittedAt: String
)

data class ParticipantDTO(
    val studentId: Int,
    val studentName: String,
    val status: String,
    val joinedAt: String
)

data class QuestionReviewDTO(
    val questionId: Int,
    val content: String,
    val options: List<String>,
    val chosenIndex: Int?,
    val correctIndex: Int,
    val correct: Boolean
)

data class HealthResponse(
    val lanIp: String,
    val rmiServerIp: String,
    val rmiConnected: Boolean
)

data class LoginRequest(
    val username: String,
    val password: String
)

data class RegisterRequest(
    val username: String,
    val password: String,
    val fullName: String,
    val role: String
)

data class CreateQuizRequest(
    val teacherId: Int,
    val title: String,
    val description: String,
    val timeLimitMinutes: Int,
    val questions: List<QuestionDTO>
)

data class SubmitExamRequest(
    val studentId: Int,
    val answers: Map<Int, Int>
)

data class QrSessionPayload(
    val serverUrl: String,
    val roomPin: String
)

data class ErrorResponse(
    val error: String?
)
