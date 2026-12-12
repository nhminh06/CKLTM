package com.exam.wayground.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.CreateQuizRequest
import com.exam.wayground.data.model.QuizDTO
import com.exam.wayground.data.model.QuizDetailDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityCreateQuizBinding
import com.exam.wayground.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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
    private var hasUnsavedChanges: Boolean = false
    private var isPopulatingInitialData: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateQuizBinding.inflate(layoutInflater)
        setContentView(binding.root)

        editQuizId = intent.getIntExtra(EXTRA_EDIT_QUIZ_ID, -1)
        binding.tvCreateQuizTitle.text = if (editQuizId > 0) "Chỉnh sửa bộ đề" else "Tạo bộ đề mới"
        binding.btnSaveQuiz.text = if (editQuizId > 0) "Cập nhật bộ đề" else "Lưu bộ đề"

        adapter = CreateQuestionAdapter(
            onModified = {
                if (!isPopulatingInitialData) hasUnsavedChanges = true
            },
            onRequestDelete = { pos, hasContent -> handleDeleteQuestion(pos, hasContent) }
        )
        binding.rvCreateQuestions.layoutManager = LinearLayoutManager(this)
        binding.rvCreateQuestions.adapter = adapter

        val headerWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.tilQuizTitle.error = null
                if (!isPopulatingInitialData) hasUnsavedChanges = true
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        binding.etQuizTitle.addTextChangedListener(headerWatcher)
        binding.etQuizDesc.addTextChangedListener(headerWatcher)
        binding.etTimeLimit.addTextChangedListener(headerWatcher)

        binding.btnBackCreateQuiz.setOnClickListener { confirmLeaveIfDirty() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                confirmLeaveIfDirty()
            }
        })

        if (editQuizId > 0) {
            loadQuizForEdit()
        } else {
            adapter.addEmptyQuestion(markDirty = false)
        }

        binding.btnAddQuestion.setOnClickListener {
            adapter.addEmptyQuestion(markDirty = true)
            binding.rvCreateQuestions.scrollToPosition(adapter.itemCount - 1)
        }

        binding.btnSaveQuiz.setOnClickListener { saveQuiz() }
    }

    private fun handleDeleteQuestion(pos: Int, hasContent: Boolean) {
        if (adapter.itemCount <= 1) {
            Toast.makeText(this, "Bộ đề phải có ít nhất 1 câu hỏi", Toast.LENGTH_SHORT).show()
            return
        }
        if (hasContent) {
            MaterialAlertDialogBuilder(this)
                .setTitle("Xóa câu ${pos + 1}?")
                .setMessage("Nội dung câu hỏi này sẽ bị xóa khỏi bộ đề.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa") { _, _ -> adapter.removeQuestionAt(pos) }
                .show()
        } else {
            adapter.removeQuestionAt(pos)
        }
    }

    private fun confirmLeaveIfDirty() {
        if (!hasUnsavedChanges) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Rời khỏi trang?")
            .setMessage("Bạn có thay đổi chưa lưu. Nếu thoát ngay, các chỉnh sửa sẽ bị mất.")
            .setNegativeButton("Ở lại", null)
            .setPositiveButton("Rời khỏi") { _, _ -> finish() }
            .show()
    }

    private fun loadQuizForEdit() {
        val teacherId = SessionManager.getUser(this)?.id ?: return
        binding.pbCreateQuizLoading.visibility = View.VISIBLE
        binding.btnSaveQuiz.isEnabled = false
        RetrofitClient.getApi(this).getQuizDetail(editQuizId, teacherId)
            .enqueue(object : Callback<QuizDetailDTO> {
                override fun onResponse(call: Call<QuizDetailDTO>, response: Response<QuizDetailDTO>) {
                    if (isDestroyed || isFinishing) return
                    binding.pbCreateQuizLoading.visibility = View.GONE
                    binding.btnSaveQuiz.isEnabled = true
                    val detail = response.body()
                    if (response.isSuccessful && detail != null) {
                        isPopulatingInitialData = true
                        binding.etQuizTitle.setText(detail.quiz.title)
                        binding.etQuizDesc.setText(detail.quiz.description ?: "")
                        binding.etTimeLimit.setText(detail.quiz.timeLimitMinutes.toString())
                        adapter.setQuestions(detail.questions)
                        isPopulatingInitialData = false
                        hasUnsavedChanges = false
                    } else {
                        showLoadEditError(RetrofitClient.parseError(response))
                    }
                }

                override fun onFailure(call: Call<QuizDetailDTO>, t: Throwable) {
                    if (isDestroyed || isFinishing) return
                    binding.pbCreateQuizLoading.visibility = View.GONE
                    binding.btnSaveQuiz.isEnabled = true
                    showLoadEditError("Lỗi tải bộ đề: ${t.localizedMessage}")
                }
            })
    }

    private fun showLoadEditError(message: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Không tải được bộ đề")
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("Thử lại") { _, _ -> loadQuizForEdit() }
            .setNegativeButton("Quay lại") { _, _ -> finish() }
            .show()
    }

    private fun saveQuiz() {
        val teacherId = SessionManager.getUser(this)?.id ?: return
        val title = binding.etQuizTitle.text?.toString()?.trim().orEmpty()
        val desc = binding.etQuizDesc.text?.toString()?.trim().orEmpty()
        val timeLimit = binding.etTimeLimit.text?.toString()?.toIntOrNull() ?: 5

        if (title.isEmpty()) {
            binding.tilQuizTitle.error = "Vui lòng nhập tiêu đề bộ đề"
            binding.etQuizTitle.requestFocus()
            return
        }
        binding.tilQuizTitle.error = null

        val validation = adapter.validateAndBuild()
        if (validation is CreateQuestionAdapter.ValidationResult.Invalid) {
            binding.rvCreateQuestions.smoothScrollToPosition(validation.questionIndex)
            Toast.makeText(this, validation.message, Toast.LENGTH_LONG).show()
            return
        }

        val questions = (validation as CreateQuestionAdapter.ValidationResult.Valid).questions

        binding.btnSaveQuiz.isEnabled = false
        binding.btnSaveQuiz.text = "Đang lưu…"
        val req = CreateQuizRequest(teacherId, title, desc, timeLimit, questions)
        val call = if (editQuizId > 0) {
            RetrofitClient.getApi(this).updateQuiz(editQuizId, req)
        } else {
            RetrofitClient.getApi(this).createQuiz(req)
        }

        call.enqueue(object : Callback<QuizDTO> {
            override fun onResponse(call: Call<QuizDTO>, response: Response<QuizDTO>) {
                if (isDestroyed || isFinishing) return
                binding.btnSaveQuiz.isEnabled = true
                binding.btnSaveQuiz.text = if (editQuizId > 0) "Cập nhật bộ đề" else "Lưu bộ đề"
                if (response.isSuccessful) {
                    hasUnsavedChanges = false
                    Toast.makeText(this@CreateQuizActivity, "Lưu bộ đề thành công!", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    Toast.makeText(this@CreateQuizActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<QuizDTO>, t: Throwable) {
                if (isDestroyed || isFinishing) return
                binding.btnSaveQuiz.isEnabled = true
                binding.btnSaveQuiz.text = if (editQuizId > 0) "Cập nhật bộ đề" else "Lưu bộ đề"
                Toast.makeText(this@CreateQuizActivity, "Lỗi mạng: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        })
    }
}
