package com.exam.wayground.data.network

import com.exam.wayground.data.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.*

interface WaygroundApiService {

    @GET("api/health")
    fun health(): Call<HealthResponse>

    @POST("api/auth/login")
    fun login(@Body req: LoginRequest): Call<UserDTO>

    @POST("api/auth/register")
    fun register(@Body req: RegisterRequest): Call<UserDTO>

    @Streaming
    @GET("api/quizzes/template")
    fun downloadTemplate(): Call<ResponseBody>

    @POST("api/quizzes")
    fun createQuiz(@Body req: CreateQuizRequest): Call<QuizDTO>

    @GET("api/quizzes/{quizId}")
    fun getQuizDetail(@Path("quizId") quizId: Int, @Query("teacherId") teacherId: Int): Call<QuizDetailDTO>

    @PUT("api/quizzes/{quizId}")
    fun updateQuiz(@Path("quizId") quizId: Int, @Body req: CreateQuizRequest): Call<QuizDTO>

    @POST("api/quizzes/{quizId}/duplicate")
    fun duplicateQuiz(@Path("quizId") quizId: Int, @Query("teacherId") teacherId: Int): Call<QuizDTO>

    @Multipart
    @POST("api/quizzes/import-excel")
    fun importExcel(
        @Part file: MultipartBody.Part,
        @Part("teacherId") teacherId: RequestBody,
        @Part("title") title: RequestBody,
        @Part("description") description: RequestBody,
        @Part("timeLimit") timeLimit: RequestBody
    ): Call<QuizDTO>

    @GET("api/quizzes/teacher/{teacherId}")
    fun getQuizzesByTeacher(@Path("teacherId") teacherId: Int): Call<List<QuizDTO>>

    @DELETE("api/quizzes/{quizId}")
    fun deleteQuiz(@Path("quizId") quizId: Int, @Query("teacherId") teacherId: Int): Call<Map<String, Boolean>>

    @POST("api/sessions/open/{quizId}")
    fun openSession(@Path("quizId") quizId: Int): Call<SessionDTO>

    @POST("api/sessions/{roomPin}/start")
    fun startSession(@Path("roomPin") roomPin: String, @Body req: StartSessionRequest): Call<SessionDTO>

    @POST("api/sessions/close/{roomPin}")
    fun closeSession(@Path("roomPin") roomPin: String): Call<Map<String, Boolean>>

    @GET("api/sessions/join/{roomPin}")
    fun joinSession(@Path("roomPin") roomPin: String, @Query("studentId") studentId: Int): Call<SessionDTO>

    @GET("api/sessions/{roomPin}/status")
    fun getSessionStatus(@Path("roomPin") roomPin: String): Call<SessionStatusDTO>

    @GET("api/sessions/{roomPin}/questions")
    fun getQuestions(@Path("roomPin") roomPin: String): Call<List<QuestionDTO>>

    @POST("api/sessions/{roomPin}/answer")
    fun submitAnswer(@Path("roomPin") roomPin: String, @Body req: SubmitAnswerRequest): Call<AnswerFeedbackDTO>

    @POST("api/sessions/{roomPin}/submit")
    fun submitExam(@Path("roomPin") roomPin: String, @Body req: SubmitExamRequest): Call<ExamResultDTO>

    @GET("api/sessions/{roomPin}/leaderboard")
    fun getLeaderboard(@Path("roomPin") roomPin: String): Call<List<ExamResultDTO>>

    @GET("api/sessions/{roomPin}/analytics")
    fun getAnalytics(@Path("roomPin") roomPin: String): Call<SessionAnalyticsDTO>

    @GET("api/sessions/{roomPin}/review/{studentId}")
    fun getStudentReview(@Path("roomPin") roomPin: String, @Path("studentId") studentId: Int): Call<List<QuestionReviewDTO>>

    @Streaming
    @GET("api/sessions/{roomPin}/export-excel")
    fun exportExcel(@Path("roomPin") roomPin: String): Call<ResponseBody>

    @GET("api/students/{studentId}/history")
    fun getStudentHistory(@Path("studentId") studentId: Int): Call<List<ExamResultDTO>>

    @GET("api/teachers/{teacherId}/sessions/history")
    fun getTeacherSessionHistory(@Path("teacherId") teacherId: Int): Call<List<TeacherSessionHistoryDTO>>
}
