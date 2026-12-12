package com.exam.wayground.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.exam.wayground.R
import com.exam.wayground.data.model.*
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityQuizPlayBinding
import com.exam.wayground.utils.SessionManager
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class QuizPlayActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROOM_PIN = "extra_room_pin"
        const val EXTRA_QUIZ_TITLE = "extra_quiz_title"
        const val EXTRA_TIME_LIMIT = "extra_time_limit"
        const val EXTRA_SHUFFLE_OPTIONS = "extra_shuffle_options"
        const val EXTRA_SHOW_ANSWERS = "extra_show_answers"
    }

    private lateinit var binding: ActivityQuizPlayBinding
    private var roomPin: String = ""
    private var studentId: Int = -1
    private var shuffleOptions: Boolean = false
    private var showAnswers: Boolean = true

    private var questions: List<QuestionDTO> = emptyList()
    private val wrongQuestions = mutableListOf<QuestionDTO>()
    private var currentIndex = 0
    private var isRedemptionMode = false
    private var redemptionQuestion: QuestionDTO? = null
    private var redemptionDone = false

    // Maps displayed card index (0..3) -> original option index (0..3)
    private var displayedOrder = listOf(0, 1, 2, 3)
    private val selectedOriginalIndices = mutableSetOf<Int>()

    private var questionTimer: CountDownTimer? = null
    private var questionStartTimeMs: Long = 0L
    private var isLockedForFeedback = false
    private var retryAction: (() -> Unit)? = null
    private var isSubmittingFinal = false
    private var roomClosedNotified = false

    private val handler = Handler(Looper.getMainLooper())
    private var autoAdvanceRunnable: Runnable? = null

    private val sessionCheckRunnable = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed && !isSubmittingFinal && !roomClosedNotified) {
                checkRoomStillOpen()
                handler.postDelayed(this, 5000)
            }
        }
    }

    private lateinit var optionCards: List<MaterialCardView>
    private lateinit var optionTextViews: List<TextView>
    private lateinit var defaultCardColors: List<Int>
    private val optionLabels = listOf("A", "B", "C", "D")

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
        shuffleOptions = intent.getBooleanExtra(EXTRA_SHUFFLE_OPTIONS, false)
        showAnswers = intent.getBooleanExtra(EXTRA_SHOW_ANSWERS, true)

        binding.tvQuizHeaderTitle.text = quizTitle
        optionCards = listOf(binding.cardOptA, binding.cardOptB, binding.cardOptC, binding.cardOptD)
        optionTextViews = listOf(binding.tvOptA, binding.tvOptB, binding.tvOptC, binding.tvOptD)
        defaultCardColors = List(4) { ContextCompat.getColor(this, R.color.surface_white) }

        optionCards.forEachIndexed { cardPos, card ->
            card.setOnClickListener { onOptionCardClicked(cardPos) }
        }

        binding.btnActionBottom.setOnClickListener {
            val retry = retryAction
            if (retry != null) {
                retryAction = null
                retry()
            } else if (isLockedForFeedback) {
                cancelAutoAdvanceAndMoveNext()
            } else {
                submitCurrentQuestion(isTimeout = false)
            }
        }

        loadQuestions()
    }

    override fun onResume() {
        super.onResume()
        if (roomPin.isNotEmpty() && !roomClosedNotified) {
            handler.removeCallbacks(sessionCheckRunnable)
            handler.postDelayed(sessionCheckRunnable, 5000)
        }
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(sessionCheckRunnable)
    }

    private fun checkRoomStillOpen() {
        RetrofitClient.getApi(this).getSessionStatus(roomPin)
            .enqueue(object : Callback<SessionStatusDTO> {
                override fun onResponse(call: Call<SessionStatusDTO>, response: Response<SessionStatusDTO>) {
                    if (isDestroyed || isFinishing || isSubmittingFinal || roomClosedNotified) return
                    val session = response.body()?.session ?: return
                    if (!session.active || session.status == "FINISHED") {
                        notifyRoomClosed()
                    }
                }

                override fun onFailure(call: Call<SessionStatusDTO>, t: Throwable) {
                }
            })
    }

    private fun notifyRoomClosed() {
        if (roomClosedNotified || isFinishing || isDestroyed) return
        roomClosedNotified = true
        questionTimer?.cancel()
        autoAdvanceRunnable?.let { handler.removeCallbacks(it) }
        handler.removeCallbacks(sessionCheckRunnable)
        MaterialAlertDialogBuilder(this)
            .setTitle("Phòng thi đã đóng")
            .setMessage("Giáo viên đã kết thúc phòng thi này.")
            .setCancelable(false)
            .setPositiveButton("Đóng") { _, _ -> finish() }
            .show()
    }

    private fun loadQuestions() {
        RetrofitClient.getApi(this).getQuestions(roomPin)
            .enqueue(object : Callback<List<QuestionDTO>> {
                override fun onResponse(call: Call<List<QuestionDTO>>, response: Response<List<QuestionDTO>>) {
                    if (isDestroyed || isFinishing) return
                    val list = response.body()
                    if (response.isSuccessful && !list.isNullOrEmpty()) {
                        questions = list
                        currentIndex = 0
                        showQuestion(questions[0])
                    } else {
                        showLoadQuestionsError(RetrofitClient.parseError(response))
                    }
                }

                override fun onFailure(call: Call<List<QuestionDTO>>, t: Throwable) {
                    if (isDestroyed || isFinishing) return
                    showLoadQuestionsError("Lỗi tải câu hỏi: ${t.localizedMessage}")
                }
            })
    }

    private fun showLoadQuestionsError(message: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Không tải được câu hỏi")
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("Thử lại") { _, _ -> loadQuestions() }
            .setNegativeButton("Quay lại") { _, _ -> finish() }
            .show()
    }

    private fun activeQuestion(): QuestionDTO =
        if (isRedemptionMode && redemptionQuestion != null) redemptionQuestion!! else questions[currentIndex]

    private fun optionTextFor(q: QuestionDTO, cardPos: Int, prefix: String = ""): String {
        val origIdx = displayedOrder[cardPos]
        return "$prefix${optionLabels[cardPos]}. ${q.options.getOrElse(origIdx) { "" }}"
    }

    private fun showQuestion(q: QuestionDTO) {
        isLockedForFeedback = false
        retryAction = null
        selectedOriginalIndices.clear()
        binding.cardFeedback.visibility = View.GONE
        binding.scrollQuizContent.scrollTo(0, 0)

        if (isRedemptionMode) {
            binding.tvQuestionProgress.text = "Gỡ điểm!"
        } else {
            binding.tvQuestionProgress.text = "Câu ${currentIndex + 1}/${questions.size}"
            binding.progressQuiz.max = questions.size
            binding.progressQuiz.progress = currentIndex + 1
        }

        val isMultiple = "MULTIPLE".equals(q.questionType, ignoreCase = true)
        binding.tvQuestionTypeBadge.text = if (isMultiple) "Chọn nhiều đáp án" else "Chọn 1 đáp án"
        binding.tvQuestionContent.text = q.content

        displayedOrder = if (shuffleOptions) listOf(0, 1, 2, 3).shuffled() else listOf(0, 1, 2, 3)

        val defaultStrokeColor = ContextCompat.getColor(this, R.color.border_light)
        val defaultTextColor = ContextCompat.getColor(this, R.color.text_primary)
        val defaultStrokeWidth = (1.5f * resources.displayMetrics.density).toInt()

        for (pos in 0..3) {
            optionTextViews[pos].text = optionTextFor(q, pos)
            optionTextViews[pos].setTextColor(defaultTextColor)
            optionCards[pos].setCardBackgroundColor(defaultCardColors[pos])
            optionCards[pos].strokeColor = defaultStrokeColor
            optionCards[pos].strokeWidth = defaultStrokeWidth
            optionCards[pos].alpha = 1f
        }

        binding.btnActionBottom.backgroundTintList =
            android.content.res.ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primary_purple))
        binding.btnActionBottom.isEnabled = true
        binding.btnActionBottom.text = "Xác nhận đáp án"
        binding.btnActionBottom.visibility = if (isMultiple) View.VISIBLE else View.GONE

        startQuestionTimer(q.timeLimitSeconds.coerceAtLeast(5))
    }

    private fun startQuestionTimer(seconds: Int) {
        questionTimer?.cancel()
        questionStartTimeMs = System.currentTimeMillis()
        questionTimer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                binding.tvTimer.text = "${millisUntilFinished / 1000}s"
            }

            override fun onFinish() {
                binding.tvTimer.text = "0s"
                if (!isLockedForFeedback) {
                    submitCurrentQuestion(isTimeout = true)
                }
            }
        }.start()
    }

    private fun onOptionCardClicked(cardPos: Int) {
        if (questions.isEmpty() || isLockedForFeedback || roomClosedNotified) return
        val q = activeQuestion()
        val origIdx = displayedOrder[cardPos]
        val isMultiple = "MULTIPLE".equals(q.questionType, ignoreCase = true)

        val selectedBg = ContextCompat.getColor(this, R.color.primary_purple_soft)
        val selectedStroke = ContextCompat.getColor(this, R.color.primary_purple)
        val defaultStrokeColor = ContextCompat.getColor(this, R.color.border_light)
        val defaultStrokeWidth = (1.5f * resources.displayMetrics.density).toInt()
        val selectedStrokeWidth = (2.5f * resources.displayMetrics.density).toInt()

        if (isMultiple) {
            if (selectedOriginalIndices.contains(origIdx)) {
                selectedOriginalIndices.remove(origIdx)
                optionCards[cardPos].setCardBackgroundColor(defaultCardColors[cardPos])
                optionCards[cardPos].strokeColor = defaultStrokeColor
                optionCards[cardPos].strokeWidth = defaultStrokeWidth
                optionTextViews[cardPos].text = optionTextFor(q, cardPos)
            } else {
                selectedOriginalIndices.add(origIdx)
                optionCards[cardPos].setCardBackgroundColor(selectedBg)
                optionCards[cardPos].strokeColor = selectedStroke
                optionCards[cardPos].strokeWidth = selectedStrokeWidth
                optionTextViews[cardPos].text = optionTextFor(q, cardPos, prefix = "✓ ")
            }
        } else {
            selectedOriginalIndices.clear()
            selectedOriginalIndices.add(origIdx)
            optionCards[cardPos].setCardBackgroundColor(selectedBg)
            optionCards[cardPos].strokeColor = selectedStroke
            optionCards[cardPos].strokeWidth = selectedStrokeWidth
            submitCurrentQuestion(isTimeout = false)
        }
    }

    private fun submitCurrentQuestion(isTimeout: Boolean) {
        if (isLockedForFeedback || roomClosedNotified) return
        isLockedForFeedback = true
        questionTimer?.cancel()

        val q = activeQuestion()
        val elapsedMs = (System.currentTimeMillis() - questionStartTimeMs).toInt().coerceAtLeast(0)
        val req = SubmitAnswerRequest(
            studentId = studentId,
            questionId = q.id,
            selectedIndices = selectedOriginalIndices.toList().sorted(),
            timeSpentMs = elapsedMs,
            isRedemption = isRedemptionMode
        )

        sendAnswer(q, req, isTimeout)
    }

    private fun sendAnswer(q: QuestionDTO, req: SubmitAnswerRequest, isTimeout: Boolean) {
        binding.btnActionBottom.backgroundTintList =
            android.content.res.ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primary_purple))
        binding.btnActionBottom.isEnabled = false
        binding.btnActionBottom.visibility = View.VISIBLE
        binding.btnActionBottom.text = "Đang gửi…"
        RetrofitClient.getApi(this).submitAnswer(roomPin, req)
            .enqueue(object : Callback<AnswerFeedbackDTO> {
                override fun onResponse(call: Call<AnswerFeedbackDTO>, response: Response<AnswerFeedbackDTO>) {
                    if (isDestroyed || isFinishing || roomClosedNotified) return
                    val fb = response.body()
                    if (response.isSuccessful && fb != null) {
                        applyInstantFeedback(q, fb, isTimeout)
                    } else {
                        offerRetry("Chưa xác nhận được đáp án") { sendAnswer(q, req, isTimeout) }
                    }
                }

                override fun onFailure(call: Call<AnswerFeedbackDTO>, t: Throwable) {
                    if (!isDestroyed && !isFinishing && !roomClosedNotified) {
                        offerRetry("Chưa xác nhận được đáp án") { sendAnswer(q, req, isTimeout) }
                    }
                }
            })
    }

    private fun offerRetry(message: String, action: () -> Unit) {
        retryAction = action
        binding.btnActionBottom.apply {
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(this@QuizPlayActivity, R.color.status_error)
            )
            visibility = View.VISIBLE
            isEnabled = true
            text = "$message · Thử lại"
        }
    }

    private fun applyInstantFeedback(q: QuestionDTO, fb: AnswerFeedbackDTO, isTimeout: Boolean) {
        if (!fb.correct && !isRedemptionMode) {
            wrongQuestions.add(q)
        }

        binding.tvGamePoints.text = "${fb.totalGamePoints} đ"
        if (fb.currentStreak >= 2) {
            binding.tvStreakBadge.visibility = View.VISIBLE
            binding.tvStreakBadge.text = "🔥 x${fb.currentStreak}"
        } else {
            binding.tvStreakBadge.visibility = View.GONE
        }

        triggerVibration(fb.correct)

        val green = ContextCompat.getColor(this, R.color.status_success)
        val red = ContextCompat.getColor(this, R.color.status_error)

        if (showAnswers) {
            for (pos in 0..3) {
                val origIdx = displayedOrder[pos]
                val isCorrectOpt = fb.correctIndices.contains(origIdx)
                val isSelectedOpt = selectedOriginalIndices.contains(origIdx)
                if (isCorrectOpt) {
                    optionCards[pos].setCardBackgroundColor(green)
                    optionCards[pos].strokeColor = green
                    optionTextViews[pos].setTextColor(Color.WHITE)
                    optionTextViews[pos].text = optionTextFor(q, pos, prefix = "✓ ")
                } else if (isSelectedOpt) {
                    optionCards[pos].setCardBackgroundColor(red)
                    optionCards[pos].strokeColor = red
                    optionTextViews[pos].setTextColor(Color.WHITE)
                    optionTextViews[pos].text = optionTextFor(q, pos, prefix = "✕ ")
                } else {
                    optionCards[pos].alpha = 0.65f
                }
            }

            binding.cardFeedback.visibility = View.VISIBLE
            binding.cardFeedback.strokeColor = if (fb.correct) green else red
            binding.tvFeedbackTitle.setTextColor(if (fb.correct) green else red)
            binding.tvFeedbackTitle.text = when {
                fb.correct && fb.currentStreak >= 2 -> "✓ Chính xác! +${fb.pointsEarned} đ (🔥 Streak x${fb.currentStreak})"
                fb.correct -> "✓ Chính xác! +${fb.pointsEarned} đ"
                isTimeout -> "⏱ Hết giờ! +0 đ"
                else -> "✕ Chưa đúng! +0 đ"
            }
            if (!fb.explanation.isNullOrBlank()) {
                binding.tvFeedbackExplanation.visibility = View.VISIBLE
                binding.tvFeedbackExplanation.text = "Giải thích: ${fb.explanation}"
            } else {
                binding.tvFeedbackExplanation.visibility = View.GONE
                binding.tvFeedbackExplanation.text = ""
            }
        } else {
            binding.cardFeedback.visibility = View.VISIBLE
            binding.cardFeedback.strokeColor = ContextCompat.getColor(this, R.color.primary_purple)
            binding.tvFeedbackTitle.setTextColor(ContextCompat.getColor(this, R.color.primary_purple))
            binding.tvFeedbackTitle.text = "Đã ghi nhận đáp án (+${fb.pointsEarned} đ)"
            binding.tvFeedbackExplanation.visibility = View.GONE
            binding.tvFeedbackExplanation.text = ""
        }

        binding.btnActionBottom.isEnabled = true
        binding.btnActionBottom.text = "Câu tiếp theo"
        binding.btnActionBottom.visibility = View.VISIBLE

        val runnable = Runnable { moveNextOrFinish() }
        autoAdvanceRunnable = runnable
        handler.postDelayed(runnable, 2600)
    }

    private fun cancelAutoAdvanceAndMoveNext() {
        autoAdvanceRunnable?.let { handler.removeCallbacks(it) }
        autoAdvanceRunnable = null
        moveNextOrFinish()
    }

    private fun moveNextOrFinish() {
        if (roomClosedNotified || isFinishing || isDestroyed) return
        if (isRedemptionMode) {
            redemptionDone = true
            isRedemptionMode = false
            finalizeExam()
            return
        }

        if (currentIndex < questions.size - 1) {
            currentIndex++
            showQuestion(questions[currentIndex])
        } else if (wrongQuestions.size >= 2 && !redemptionDone) {
            offerRedemptionQuestion()
        } else {
            finalizeExam()
        }
    }

    private fun offerRedemptionQuestion() {
        val titles = wrongQuestions.mapIndexed { idx, q ->
            val shortText = if (q.content.length > 55) q.content.take(55) + "..." else q.content
            "${idx + 1}. $shortText"
        }.toTypedArray()

        MaterialAlertDialogBuilder(this)
            .setTitle("Cơ hội gỡ điểm!")
            .setMessage("Bạn làm sai ${wrongQuestions.size} câu. Hãy chọn 1 câu để thử làm lại lần 2!")
            .setSingleChoiceItems(titles, 0, null)
            .setCancelable(false)
            .setPositiveButton("Làm lại câu này") { dialog, _ ->
                val listView = (dialog as androidx.appcompat.app.AlertDialog).listView
                val selectedPos = listView.checkedItemPosition.coerceAtLeast(0)
                redemptionQuestion = wrongQuestions[selectedPos]
                isRedemptionMode = true
                showQuestion(redemptionQuestion!!)
            }
            .setNegativeButton("Bỏ qua & Nộp bài") { _, _ ->
                redemptionDone = true
                finalizeExam()
            }
            .show()
    }

    private fun finalizeExam() {
        if (isSubmittingFinal || roomClosedNotified) return
        isSubmittingFinal = true
        binding.btnActionBottom.backgroundTintList =
            android.content.res.ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primary_purple))
        binding.btnActionBottom.isEnabled = false
        binding.btnActionBottom.text = "Đang nộp bài…"
        questionTimer?.cancel()
        handler.removeCallbacks(sessionCheckRunnable)

        val req = SubmitExamRequest(studentId = studentId, answers = emptyMap())
        RetrofitClient.getApi(this).submitExam(roomPin, req)
            .enqueue(object : Callback<ExamResultDTO> {
                override fun onResponse(call: Call<ExamResultDTO>, response: Response<ExamResultDTO>) {
                    if (isDestroyed || isFinishing) return
                    val result = response.body()
                    if (response.isSuccessful && result != null) {
                        val intent = Intent(this@QuizPlayActivity, QuizResultActivity::class.java).apply {
                            putExtra(QuizResultActivity.EXTRA_ROOM_PIN, roomPin)
                            putExtra(QuizResultActivity.EXTRA_STUDENT_NAME, result.studentName)
                            putExtra(QuizResultActivity.EXTRA_SCORE, result.score)
                            putExtra(QuizResultActivity.EXTRA_TOTAL, result.totalQuestions)
                            putExtra(QuizResultActivity.EXTRA_GRADE, result.gradeScale10)
                            putExtra(QuizResultActivity.EXTRA_GAME_POINTS, result.gamePoints)
                            putExtra(QuizResultActivity.EXTRA_MAX_STREAK, result.maxStreak)
                        }
                        startActivity(intent)
                        finish()
                    } else {
                        isSubmittingFinal = false
                        offerRetry("Chưa xác nhận nộp bài", ::finalizeExam)
                        Toast.makeText(this@QuizPlayActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<ExamResultDTO>, t: Throwable) {
                    if (isDestroyed || isFinishing) return
                    isSubmittingFinal = false
                    offerRetry("Chưa xác nhận nộp bài", ::finalizeExam)
                    Toast.makeText(this@QuizPlayActivity, "Lỗi nộp bài: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            })
    }

    @Suppress("DEPRECATION")
    private fun triggerVibration(isCorrect: Boolean) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (isCorrect) {
                    vibrator.vibrate(VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 50, 100), -1))
                }
            } else {
                vibrator.vibrate(if (isCorrect) 70L else 180L)
            }
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        questionTimer?.cancel()
        autoAdvanceRunnable?.let { handler.removeCallbacks(it) }
        handler.removeCallbacks(sessionCheckRunnable)
        super.onDestroy()
    }
}
