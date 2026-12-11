package com.exam.wayground.ui

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.data.model.QuestionDTO
import com.exam.wayground.data.model.SubmitExamRequest
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityQuizPlayBinding
import com.exam.wayground.utils.SessionManager
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Locale

internal fun optionOrder(questionId: Int, studentId: Int) =
    (0..3).toList().shuffled(java.util.Random(31L * questionId + studentId))

class QuizPlayActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROOM_PIN = "extra_room_pin"
        const val EXTRA_QUIZ_TITLE = "extra_quiz_title"
        const val EXTRA_TIME_LIMIT = "extra_time_limit"
    }

    private lateinit var binding: ActivityQuizPlayBinding
    private var roomPin: String = ""
    private var deadline = Long.MAX_VALUE
    private var studentId: Int = -1

    private var questions: List<QuestionDTO> = emptyList()
    // Maps questionId -> shuffled permutation of original option indices [0, 1, 2, 3]
    private val optionPermutations = mutableMapOf<Int, List<Int>>()
    // Maps questionId -> ORIGINAL option index (0..3) sent to server for grading
    private val selectedAnswers = mutableMapOf<Int, Int>()
    private var currentIndex = 0
    private var countDownTimer: CountDownTimer? = null
    private var isSubmitting = false

    private lateinit var optionCards: List<MaterialCardView>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuizPlayBinding.inflate(layoutInflater)
        setContentView(binding.root)

        studentId = SessionManager.getUser(this)?.id ?: run {
            finish()
            return
        }
        roomPin = intent.getStringExtra(EXTRA_ROOM_PIN).orEmpty()
        val quizTitle = intent.getStringExtra(EXTRA_QUIZ_TITLE).orEmpty()
        currentIndex = savedInstanceState?.getInt("index") ?: 0
        savedInstanceState?.getBundle("answers")?.let { answers ->
            for (key in answers.keySet()) selectedAnswers[key.toInt()] = answers.getInt(key)
        }
        binding.btnSubmitQuiz.isEnabled = false
        binding.tvQuestionProgress.text = "Đang tải đề…"

        binding.tvQuizHeaderTitle.text = quizTitle
        optionCards = listOf(binding.cardOptA, binding.cardOptB, binding.cardOptC, binding.cardOptD)

        optionCards.forEachIndexed { displayIdx, card ->
            card.setOnClickListener {
                if (questions.isNotEmpty() && !isSubmitting && android.os.SystemClock.elapsedRealtime() < deadline) {
                    val q = questions[currentIndex]
                    val perm = optionPermutations[q.id] ?: listOf(0, 1, 2, 3)
                    val originalIdx = perm.getOrElse(displayIdx) { displayIdx }
                    selectedAnswers[q.id] = originalIdx
                    renderCurrentQuestion()
                }
            }
        }

        binding.btnPrev.setOnClickListener {
            if (currentIndex > 0) {
                currentIndex--
                renderCurrentQuestion()
            }
        }

        binding.btnNext.setOnClickListener {
            if (currentIndex < questions.size - 1) {
                currentIndex++
                renderCurrentQuestion()
            }
        }

        binding.btnSubmitQuiz.setOnClickListener { confirmSubmit() }

        loadQuestions()
    }

    private fun loadQuestions() {
        RetrofitClient.getApi(this).getQuestions(roomPin, studentId)
            .enqueue(object : Callback<List<QuestionDTO>> {
                override fun onResponse(call: Call<List<QuestionDTO>>, response: Response<List<QuestionDTO>>) {
                    if (isDestroyed || isFinishing) return
                    val list = response.body()
                    if (response.isSuccessful && !list.isNullOrEmpty()) {
                        questions = list
                        optionPermutations.clear()
                        for (q in list) {
                            optionPermutations[q.id] = optionOrder(q.id, studentId)
                        }
                        currentIndex = currentIndex.coerceIn(list.indices)
                        binding.btnSubmitQuiz.isEnabled = true
                        renderCurrentQuestion()
                        deadline = android.os.SystemClock.elapsedRealtime() + list.first().remainingMillis
                        startTimer(list.first().remainingMillis)
                    } else {
                        Toast.makeText(this@QuizPlayActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                        finish()
                    }
                }

                override fun onFailure(call: Call<List<QuestionDTO>>, t: Throwable) {
                    Toast.makeText(this@QuizPlayActivity, "Lỗi tải câu hỏi: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                    finish()
                }
            })
    }

    private fun renderCurrentQuestion() {
        if (questions.isEmpty()) return
        val q = questions[currentIndex]
        val perm = optionPermutations[q.id] ?: listOf(0, 1, 2, 3)

        binding.tvQuestionProgress.text = "Câu ${currentIndex + 1}/${questions.size} · Đã trả lời ${selectedAnswers.size}/${questions.size}"
        binding.progressQuiz.max = questions.size
        binding.progressQuiz.progress = selectedAnswers.size
        binding.tvQuestionContent.text = q.content

        val opts = q.options
        binding.tvOptA.text = "A. ${opts.getOrElse(perm[0]) { "" }}"
        binding.tvOptB.text = "B. ${opts.getOrElse(perm[1]) { "" }}"
        binding.tvOptC.text = "C. ${opts.getOrElse(perm[2]) { "" }}"
        binding.tvOptD.text = "D. ${opts.getOrElse(perm[3]) { "" }}"

        val chosenOriginalIdx = selectedAnswers[q.id]
        optionCards.forEachIndexed { displayIdx, card ->
            val mappedOriginal = perm.getOrElse(displayIdx) { displayIdx }
            if (chosenOriginalIdx != null && chosenOriginalIdx == mappedOriginal) {
                card.strokeWidth = 8
                card.strokeColor = androidx.core.content.ContextCompat.getColor(this, com.exam.wayground.R.color.primary_purple_dark)
                val label = listOf(binding.tvOptA, binding.tvOptB, binding.tvOptC, binding.tvOptD)[displayIdx]
                label.text = "✓ ${label.text}"
            } else {
                card.strokeWidth = 0
            }
        }

        binding.btnPrev.isEnabled = currentIndex > 0
        binding.btnNext.isEnabled = currentIndex < questions.size - 1
    }

    private fun startTimer(durationMs: Long) {
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(durationMs, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val totalSec = millisUntilFinished / 1000
                binding.tvTimer.text = String.format(Locale.US, "%02d:%02d", totalSec / 60, totalSec % 60)
            }

            override fun onFinish() {
                binding.tvTimer.text = "00:00"
                Toast.makeText(this@QuizPlayActivity, "Hết giờ! Tự động nộp bài.", Toast.LENGTH_SHORT).show()
                submitExam()
            }
        }.start()
    }

    private fun confirmSubmit() {
        val answered = selectedAnswers.size
        val total = questions.size
        MaterialAlertDialogBuilder(this)
            .setTitle("Xác nhận nộp bài")
            .setMessage("Bạn đã trả lời $answered/$total câu hỏi. Bạn muốn nộp bài ngay?")
            .setNegativeButton("Làm tiếp", null)
            .setPositiveButton("Nộp bài") { _, _ -> submitExam() }
            .show()
    }

    private fun submitExam() {
        if (isSubmitting) return
        isSubmitting = true
        binding.btnSubmitQuiz.text = "Đang nộp…"
        binding.btnSubmitQuiz.isEnabled = false

        val req = SubmitExamRequest(studentId = studentId, answers = selectedAnswers.toMap())
        RetrofitClient.getApi(this).submitExam(roomPin, req)
            .enqueue(object : Callback<ExamResultDTO> {
                override fun onResponse(call: Call<ExamResultDTO>, response: Response<ExamResultDTO>) {
                    if (isDestroyed || isFinishing) return
                    val result = response.body()
                    if (response.isSuccessful && result != null) {
                        val intent = Intent(this@QuizPlayActivity, QuizResultActivity::class.java).apply {
                            putExtra(QuizResultActivity.EXTRA_SUBMISSION_ID, result.submissionId)
                            putExtra(QuizResultActivity.EXTRA_ROOM_PIN, roomPin)
                            putExtra(QuizResultActivity.EXTRA_STUDENT_NAME, result.studentName)
                            putExtra(QuizResultActivity.EXTRA_SCORE, result.score)
                            putExtra(QuizResultActivity.EXTRA_TOTAL, result.totalQuestions)
                            putExtra(QuizResultActivity.EXTRA_GRADE, result.gradeScale10)
                        }
                        startActivity(intent)
                        finish()
                    } else {
                        isSubmitting = false
                        binding.btnSubmitQuiz.text = "Nộp lỗi · Thử lại"
                        binding.btnSubmitQuiz.isEnabled = true
                        Toast.makeText(this@QuizPlayActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<ExamResultDTO>, t: Throwable) {
                    isSubmitting = false
                    binding.btnSubmitQuiz.text = "Nộp lỗi · Thử lại"
                    binding.btnSubmitQuiz.isEnabled = true
                    Toast.makeText(this@QuizPlayActivity, "Lỗi nộp bài: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("index", currentIndex)
        outState.putBundle("answers", Bundle().apply {
            selectedAnswers.forEach { (id, answer) -> putInt(id.toString(), answer) }
        })
    }

    override fun onDestroy() {
        countDownTimer?.cancel()
        super.onDestroy()
    }
}
