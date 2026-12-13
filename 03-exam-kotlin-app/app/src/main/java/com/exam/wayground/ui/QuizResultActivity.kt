package com.exam.wayground.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityQuizResultBinding
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Locale

class QuizResultActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROOM_PIN = "extra_room_pin"
        const val EXTRA_STUDENT_NAME = "extra_student_name"
        const val EXTRA_SCORE = "extra_score"
        const val EXTRA_TOTAL = "extra_total"
        const val EXTRA_GRADE = "extra_grade"
        const val EXTRA_GAME_POINTS = "extra_game_points"
        const val EXTRA_MAX_STREAK = "extra_max_streak"
    }

    private lateinit var binding: ActivityQuizResultBinding
    private lateinit var adapter: LeaderboardAdapter
    private var roomPin: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuizResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        roomPin = intent.getStringExtra(EXTRA_ROOM_PIN).orEmpty()
        val studentName = intent.getStringExtra(EXTRA_STUDENT_NAME).orEmpty()
        val score = intent.getIntExtra(EXTRA_SCORE, 0)
        val total = intent.getIntExtra(EXTRA_TOTAL, 0)
        val grade = intent.getDoubleExtra(EXTRA_GRADE, 0.0)
        val gamePoints = intent.getIntExtra(EXTRA_GAME_POINTS, 0)
        val maxStreak = intent.getIntExtra(EXTRA_MAX_STREAK, 0)

        binding.btnBackResult.setOnClickListener { finish() }

        val perQuestionPoint = if (total > 0) 10.0 / total else 0.0
        val computedGrade = if (total > 0) (score * 10.0 / total) else grade

        binding.tvResultStudent.text = studentName
        binding.tvResultGrade.text = String.format(Locale.US, "%.2f / 10", computedGrade)
        binding.tvResultScore.text = "Đúng $score/$total câu"
        binding.tvResultGameMeta.text = String.format(
            Locale.US,
            "Chia đều 10đ: %.2f đ/câu • 🔥 Chuỗi đúng tốt nhất: %d",
            perQuestionPoint,
            maxStreak
        )

        adapter = LeaderboardAdapter()
        binding.rvResultLeaderboard.layoutManager = LinearLayoutManager(this)
        binding.rvResultLeaderboard.adapter = adapter

        if (roomPin.isNotEmpty()) {
            loadLeaderboard()
        } else {
            binding.tvEmptyLeaderboard.visibility = View.VISIBLE
        }

        binding.btnReviewAnswers.setOnClickListener {
            val intent = Intent(this, ReviewAnswersActivity::class.java).apply {
                putExtra(ReviewAnswersActivity.EXTRA_ROOM_PIN, roomPin)
            }
            startActivity(intent)
        }

        binding.btnBackHome.setOnClickListener {
            val intent = Intent(this, StudentHomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
            finish()
        }
    }

    private fun loadLeaderboard() {
        binding.pbResultLeaderboard.visibility = View.VISIBLE
        binding.tvEmptyLeaderboard.visibility = View.GONE
        RetrofitClient.getApi(this).getLeaderboard(roomPin)
            .enqueue(object : Callback<List<ExamResultDTO>> {
                override fun onResponse(call: Call<List<ExamResultDTO>>, response: Response<List<ExamResultDTO>>) {
                    if (isDestroyed || isFinishing) return
                    binding.pbResultLeaderboard.visibility = View.GONE
                    if (response.isSuccessful) {
                        val items = response.body().orEmpty()
                        adapter.submitList(items)
                        binding.tvEmptyLeaderboard.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                    } else {
                        showLeaderboardRetry(RetrofitClient.parseError(response))
                    }
                }

                override fun onFailure(call: Call<List<ExamResultDTO>>, t: Throwable) {
                    if (isDestroyed || isFinishing) return
                    binding.pbResultLeaderboard.visibility = View.GONE
                    showLeaderboardRetry("Không tải được bảng xếp hạng")
                }
            })
    }

    private fun showLeaderboardRetry(message: String) {
        if (isFinishing || isDestroyed) return
        Snackbar.make(binding.root, message, Snackbar.LENGTH_INDEFINITE)
            .setAction("Thử lại") { loadLeaderboard() }
            .show()
    }
}
