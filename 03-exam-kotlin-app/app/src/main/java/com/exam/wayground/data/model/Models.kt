package com.exam.wayground.data.model

data class UserDTO(
    val id: Int,
    val username: String,
    val fullName: String,
    val role: String
)

data class QuizDTO(
    val id: Int,
    val title: String,
    val description: String?,
    val teacherName: String,
    val timeLimitMinutes: Int,
    val questionCount: Int
)

data class QuestionDTO(
    val id: Int = 0,
    val content: String,
    val options: List<String>,
    val correctIndex: Int? = null,
    val questionType: String = "SINGLE",
    val correctIndices: List<Int>? = null,
    val timeLimitSeconds: Int = 30,
    val explanation: String? = null
)

data class QuizDetailDTO(
    val quiz: QuizDTO,
    val questions: List<QuestionDTO>
)

data class SessionDTO(
    val sessionId: Int,
    val roomPin: String,
    val quizTitle: String,
    val timeLimitMinutes: Int,
    val active: Boolean,
    val status: String = "WAITING",
    val shuffleQuestions: Boolean = false,
    val shuffleOptions: Boolean = false,
    val showAnswers: Boolean = true
)

data class ParticipantDTO(
    val studentId: Int,
    val studentName: String,
    val score: Int,
    val totalQuestions: Int,
    val gamePoints: Int,
    val currentStreak: Int,
    val maxStreak: Int,
    val answeredCount: Int
)

data class SessionStatusDTO(
    val session: SessionDTO,
    val participants: List<ParticipantDTO>
)

data class AnswerFeedbackDTO(
    val correct: Boolean,
    val correctIndices: List<Int>,
    val explanation: String?,
    val pointsEarned: Int,
    val totalGamePoints: Int,
    val currentStreak: Int,
    val maxStreak: Int,
    val currentScore: Int
)

data class ExamResultDTO(
    val studentName: String,
    val score: Int,
    val totalQuestions: Int,
    val gradeScale10: Double,
    val submittedAt: String,
    val gamePoints: Int = 0,
    val maxStreak: Int = 0,
    val roomPin: String? = null
)

data class TeacherSessionHistoryDTO(
    val sessionId: Int,
    val roomPin: String,
    val quizTitle: String,
    val status: String,
    val createdAt: String,
    val participantCount: Int,
    val completedCount: Int
)

data class QuestionReviewDTO(
    val questionId: Int,
    val content: String,
    val options: List<String>,
    val questionType: String,
    val selectedIndices: List<Int>,
    val correctIndices: List<Int>,
    val correct: Boolean,
    val answered: Boolean = true,
    val explanation: String?
)

data class SessionAnalyticsDTO(
    val roomPin: String,
    val quizTitle: String,
    val totalParticipants: Int,
    val classAccuracyPercent: Double,
    val toughQuestionContent: String,
    val toughQuestionWrongRate: Double,
    val leaderboard: List<ExamResultDTO>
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

data class StartSessionRequest(
    val shuffleQuestions: Boolean,
    val shuffleOptions: Boolean,
    val showAnswers: Boolean
)

data class SubmitAnswerRequest(
    val studentId: Int,
    val questionId: Int,
    val selectedIndices: List<Int>,
    val timeSpentMs: Int,
    val isRedemption: Boolean = false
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
