package com.exam.wayground.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityQuizResultBinding
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Locale

class QuizResultActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SUBMISSION_ID = "extra_submission_id"
        const val EXTRA_ROOM_PIN = "extra_room_pin"
        const val EXTRA_STUDENT_NAME = "extra_student_name"
        const val EXTRA_SCORE = "extra_score"
        const val EXTRA_TOTAL = "extra_total"
        const val EXTRA_GRADE = "extra_grade"
    }

    private lateinit var binding: ActivityQuizResultBinding
    private lateinit var adapter: LeaderboardAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuizResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val submissionId = intent.getIntExtra(EXTRA_SUBMISSION_ID, 0)
        val roomPin = intent.getStringExtra(EXTRA_ROOM_PIN).orEmpty()
        val studentName = intent.getStringExtra(EXTRA_STUDENT_NAME).orEmpty()
        val score = intent.getIntExtra(EXTRA_SCORE, 0)
        val total = intent.getIntExtra(EXTRA_TOTAL, 0)
        val grade = intent.getDoubleExtra(EXTRA_GRADE, 0.0)

        binding.tvResultStudent.text = studentName
        binding.tvResultGrade.text = String.format(Locale.US, "%.2f", grade)
        binding.tvResultScore.text = "Đúng $score / $total câu"

        adapter = LeaderboardAdapter()
        binding.rvResultLeaderboard.layoutManager = LinearLayoutManager(this)
        binding.rvResultLeaderboard.adapter = adapter

        if (submissionId > 0) {
            binding.btnReviewAnswers.visibility = View.VISIBLE
            binding.btnReviewAnswers.setOnClickListener {
                val intent = Intent(this, QuizReviewActivity::class.java).apply {
                    putExtra(QuizReviewActivity.EXTRA_SUBMISSION_ID, submissionId)
                    putExtra(QuizReviewActivity.EXTRA_TITLE, "Chi tiết bài làm ($score/$total)")
                }
                startActivity(intent)
            }
        } else {
            binding.btnReviewAnswers.visibility = View.GONE
        }

        if (roomPin.isNotEmpty()) {
            RetrofitClient.getApi(this).getLeaderboard(roomPin)
                .enqueue(object : Callback<List<ExamResultDTO>> {
                    override fun onResponse(call: Call<List<ExamResultDTO>>, response: Response<List<ExamResultDTO>>) {
                        if (response.isSuccessful) {
                            adapter.submitList(response.body().orEmpty())
                        }
                    }

                    override fun onFailure(call: Call<List<ExamResultDTO>>, t: Throwable) {
                    }
                })
        }

        binding.btnBackHome.setOnClickListener {
            val intent = Intent(this, StudentHomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
            finish()
        }
    }
}
