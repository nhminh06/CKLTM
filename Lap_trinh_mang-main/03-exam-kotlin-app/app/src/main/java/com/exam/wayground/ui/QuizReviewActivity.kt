package com.exam.wayground.ui

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.QuestionReviewDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityQuizReviewBinding
import com.exam.wayground.utils.SessionManager
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class QuizReviewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SUBMISSION_ID = "extra_submission_id"
        const val EXTRA_TITLE = "extra_title"
    }

    private lateinit var binding: ActivityQuizReviewBinding
    private lateinit var adapter: QuizReviewAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuizReviewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val submissionId = intent.getIntExtra(EXTRA_SUBMISSION_ID, 0)
        val title = intent.getStringExtra(EXTRA_TITLE)
        if (!title.isNullOrBlank()) {
            binding.tvReviewHeader.text = title
        }

        val studentId = SessionManager.getUser(this)?.id ?: run {
            finish()
            return
        }

        adapter = QuizReviewAdapter()
        binding.rvReviewQuestions.layoutManager = LinearLayoutManager(this)
        binding.rvReviewQuestions.adapter = adapter

        binding.btnCloseReview.setOnClickListener { finish() }

        if (submissionId <= 0) {
            Toast.makeText(this, "Không có dữ liệu chi tiết cho bài thi này", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadReview(submissionId, studentId)
    }

    private fun loadReview(submissionId: Int, studentId: Int) {
        RetrofitClient.getApi(this).getSubmissionReview(submissionId, studentId)
            .enqueue(object : Callback<List<QuestionReviewDTO>> {
                override fun onResponse(
                    call: Call<List<QuestionReviewDTO>>,
                    response: Response<List<QuestionReviewDTO>>
                ) {
                    val list = response.body().orEmpty()
                    if (response.isSuccessful) {
                        val correctCount = list.count { it.correct }
                        binding.tvReviewSummary.text =
                            if (list.isEmpty()) "Bài thi cũ chưa lưu chi tiết câu trả lời."
                            else "Kết quả: Đúng $correctCount / ${list.size} câu"
                        adapter.submitList(list)
                    } else {
                        Toast.makeText(this@QuizReviewActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<List<QuestionReviewDTO>>, t: Throwable) {
                    Toast.makeText(this@QuizReviewActivity, "Lỗi tải chi tiết: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            })
    }
}

