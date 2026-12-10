package com.exam.wayground.data.network

import com.exam.wayground.data.model.CreateQuizRequest
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.data.model.HealthResponse
import com.exam.wayground.data.model.LoginRequest
import com.exam.wayground.data.model.ParticipantDTO
import com.exam.wayground.data.model.QuestionDTO
import com.exam.wayground.data.model.QuestionReviewDTO
import com.exam.wayground.data.model.QuizDTO
import com.exam.wayground.data.model.QuizDetailDTO
import com.exam.wayground.data.model.RegisterRequest
import com.exam.wayground.data.model.SessionDTO
import com.exam.wayground.data.model.SubmitExamRequest
import com.exam.wayground.data.model.UserDTO
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface WaygroundApiService {

    @GET("api/health")
    fun health(): Call<HealthResponse>

    @POST("api/auth/login")
    fun login(@Body req: LoginRequest): Call<UserDTO>

    @POST("api/auth/register")
    fun register(@Body req: RegisterRequest): Call<UserDTO>

    @POST("api/quizzes")
    fun createQuiz(@Body req: CreateQuizRequest): Call<QuizDTO>

    @GET("api/quizzes/{quizId}")
    fun getQuizDetail(@Path("quizId") quizId: Int, @Query("teacherId") teacherId: Int): Call<QuizDetailDTO>

    @PUT("api/quizzes/{quizId}")
    fun updateQuiz(@Path("quizId") quizId: Int, @Body req: CreateQuizRequest): Call<QuizDTO>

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

    @POST("api/sessions/close/{roomPin}")
    fun closeSession(@Path("roomPin") roomPin: String): Call<Map<String, Boolean>>

    @GET("api/sessions/join/{roomPin}")
    fun joinSession(@Path("roomPin") roomPin: String): Call<SessionDTO>

    @GET("api/sessions/{roomPin}/questions")
    fun getQuestions(@Path("roomPin") roomPin: String, @Query("studentId") studentId: Int): Call<List<QuestionDTO>>

    @POST("api/sessions/{roomPin}/submit")
    fun submitExam(@Path("roomPin") roomPin: String, @Body req: SubmitExamRequest): Call<ExamResultDTO>

    @GET("api/sessions/{roomPin}/leaderboard")
    fun getLeaderboard(@Path("roomPin") roomPin: String): Call<List<ExamResultDTO>>

    @GET("api/sessions/{roomPin}/participants")
    fun getParticipants(@Path("roomPin") roomPin: String): Call<List<ParticipantDTO>>

    @Streaming
    @GET("api/sessions/{roomPin}/export")
    fun exportLeaderboard(@Path("roomPin") roomPin: String): Call<ResponseBody>

    @GET("api/submissions/{submissionId}/review")
    fun getSubmissionReview(
        @Path("submissionId") submissionId: Int,
        @Query("studentId") studentId: Int
    ): Call<List<QuestionReviewDTO>>

    @GET("api/students/{studentId}/history")
    fun getStudentHistory(@Path("studentId") studentId: Int): Call<List<ExamResultDTO>>
}
