package com.exam.wayground.ui

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.CreateQuizRequest
import com.exam.wayground.data.model.QuizDTO
import com.exam.wayground.data.model.QuizDetailDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityCreateQuizBinding
import com.exam.wayground.utils.SessionManager
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class CreateQuizActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_EDIT_QUIZ_ID = "extra_edit_quiz_id"
    }

    private lateinit var binding: ActivityCreateQuizBinding
    private lateinit var adapter: CreateQuestionAdapter
    private var editQuizId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateQuizBinding.inflate(layoutInflater)
        setContentView(binding.root)

        editQuizId = intent.getIntExtra(EXTRA_EDIT_QUIZ_ID, -1)

        adapter = CreateQuestionAdapter()
        binding.rvCreateQuestions.layoutManager = LinearLayoutManager(this)
        binding.rvCreateQuestions.adapter = adapter

        if (editQuizId > 0) {
            binding.tvCreateQuizHeader.text = "Chi tiết & Chỉnh sửa bộ đề"
            binding.btnSaveQuiz.text = "Cập nhật bộ đề"
            loadQuizDetail(editQuizId)
        } else {
            adapter.addEmptyQuestion()
        }

        binding.btnAddQuestion.setOnClickListener {
            adapter.addEmptyQuestion()
            binding.rvCreateQuestions.scrollToPosition(adapter.itemCount - 1)
        }

        binding.btnSaveQuiz.setOnClickListener { saveQuiz() }
    }

    private fun loadQuizDetail(quizId: Int) {
        val teacherId = SessionManager.getUser(this)?.id ?: return
        binding.btnSaveQuiz.isEnabled = false
        RetrofitClient.getApi(this).getQuizDetail(quizId, teacherId)
            .enqueue(object : Callback<QuizDetailDTO> {
                override fun onResponse(call: Call<QuizDetailDTO>, response: Response<QuizDetailDTO>) {
                    binding.btnSaveQuiz.isEnabled = true
                    val detail = response.body()
                    if (response.isSuccessful && detail != null) {
                        binding.etQuizTitle.setText(detail.quiz.title)
                        binding.etQuizDesc.setText(detail.quiz.description ?: "")
                        binding.etTimeLimit.setText(detail.quiz.timeLimitMinutes.toString())
                        adapter.setQuestions(detail.questions)
                    } else {
                        Toast.makeText(this@CreateQuizActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                        finish()
                    }
                }

                override fun onFailure(call: Call<QuizDetailDTO>, t: Throwable) {
                    binding.btnSaveQuiz.isEnabled = true
                    Toast.makeText(this@CreateQuizActivity, "Lỗi tải bộ đề: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                    finish()
                }
            })
    }

    private fun saveQuiz() {
        val teacherId = SessionManager.getUser(this)?.id ?: return
        val title = binding.etQuizTitle.text?.toString()?.trim().orEmpty()
        val desc = binding.etQuizDesc.text?.toString()?.trim().orEmpty()
        val timeLimit = binding.etTimeLimit.text?.toString()?.toIntOrNull() ?: 5

        if (title.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập tiêu đề bộ đề", Toast.LENGTH_SHORT).show()
            return
        }

        val questions = adapter.buildQuestionList()
        if (questions == null) {
            Toast.makeText(this, "Vui lòng điền đủ nội dung và 4 đáp án cho mọi câu hỏi", Toast.LENGTH_LONG).show()
            return
        }

        binding.btnSaveQuiz.isEnabled = false
        val req = CreateQuizRequest(teacherId, title, desc, timeLimit, questions)
        val call = if (editQuizId > 0) {
            RetrofitClient.getApi(this).updateQuiz(editQuizId, req)
        } else {
            RetrofitClient.getApi(this).createQuiz(req)
        }

        call.enqueue(object : Callback<QuizDTO> {
            override fun onResponse(call: Call<QuizDTO>, response: Response<QuizDTO>) {
                binding.btnSaveQuiz.isEnabled = true
                if (response.isSuccessful) {
                    val msg = if (editQuizId > 0) "Cập nhật bộ đề thành công!" else "Lưu bộ đề thành công!"
                    Toast.makeText(this@CreateQuizActivity, msg, Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    Toast.makeText(this@CreateQuizActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<QuizDTO>, t: Throwable) {
                binding.btnSaveQuiz.isEnabled = true
                Toast.makeText(this@CreateQuizActivity, "Lỗi mạng: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        })
    }
}
