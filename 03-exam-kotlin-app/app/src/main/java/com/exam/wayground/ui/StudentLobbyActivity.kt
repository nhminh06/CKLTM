package com.exam.wayground.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.data.model.SessionStatusDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityStudentLobbyBinding
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class StudentLobbyActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROOM_PIN = "extra_room_pin"
        const val EXTRA_QUIZ_TITLE = "extra_quiz_title"
        const val EXTRA_TIME_LIMIT = "extra_time_limit"
    }

    private lateinit var binding: ActivityStudentLobbyBinding
    private lateinit var adapter: LeaderboardAdapter
    private var roomPin: String = ""
    private var quizTitle: String = ""
    private var timeLimit: Int = 5
    private var launchedQuiz = false

    private val handler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!launchedQuiz) {
                pollStatus()
                handler.postDelayed(this, 2000)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStudentLobbyBinding.inflate(layoutInflater)
        setContentView(binding.root)

        roomPin = intent.getStringExtra(EXTRA_ROOM_PIN).orEmpty()
        quizTitle = intent.getStringExtra(EXTRA_QUIZ_TITLE).orEmpty()
        timeLimit = intent.getIntExtra(EXTRA_TIME_LIMIT, 5)

        binding.tvLobbyQuizTitle.text = quizTitle
        binding.tvLobbyPin.text = "PIN: $roomPin"

        adapter = LeaderboardAdapter()
        binding.rvLobbyParticipants.layoutManager = LinearLayoutManager(this)
        binding.rvLobbyParticipants.adapter = adapter

        binding.btnLeaveLobby.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        handler.post(pollRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(pollRunnable)
    }

    private fun pollStatus() {
        RetrofitClient.getApi(this).getSessionStatus(roomPin)
            .enqueue(object : Callback<SessionStatusDTO> {
                override fun onResponse(call: Call<SessionStatusDTO>, response: Response<SessionStatusDTO>) {
                    val statusDto = response.body() ?: return
                    val session = statusDto.session
                    val participants = statusDto.participants
                    binding.tvLobbyCount.text = "Bạn bè trong phòng (${participants.size})"
                    adapter.submitList(
                        participants.map {
                            ExamResultDTO(it.studentName, it.score, it.totalQuestions, 0.0, "", it.gamePoints, it.maxStreak)
                        },
                        hideScore = true
                    )

                    if (session.status == "PLAYING" && !launchedQuiz) {
                        launchedQuiz = true
                        val intent = Intent(this@StudentLobbyActivity, QuizPlayActivity::class.java).apply {
                            putExtra(QuizPlayActivity.EXTRA_ROOM_PIN, roomPin)
                            putExtra(QuizPlayActivity.EXTRA_QUIZ_TITLE, session.quizTitle)
                            putExtra(QuizPlayActivity.EXTRA_TIME_LIMIT, session.timeLimitMinutes)
                            putExtra(QuizPlayActivity.EXTRA_SHUFFLE_OPTIONS, session.shuffleOptions)
                            putExtra(QuizPlayActivity.EXTRA_SHOW_ANSWERS, session.showAnswers)
                            putExtra(QuizPlayActivity.EXTRA_NO_TIMER, binding.swNoTimer.isChecked)
                        }
                        startActivity(intent)
                        finish()
                    } else if (session.status == "FINISHED" || !session.active) {
                        Toast.makeText(this@StudentLobbyActivity, "Phòng thi đã kết thúc", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }

                override fun onFailure(call: Call<SessionStatusDTO>, t: Throwable) {
                }
            })
    }
}
