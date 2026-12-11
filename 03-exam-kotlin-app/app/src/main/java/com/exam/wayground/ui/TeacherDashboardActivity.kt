package com.exam.wayground.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.QuizDTO
import com.exam.wayground.data.model.SessionDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityTeacherDashboardBinding
import com.exam.wayground.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.File

class TeacherDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTeacherDashboardBinding
    private lateinit var adapter: TeacherQuizAdapter
    private var teacherId: Int = -1

    private val excelPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            showImportExcelDialog(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTeacherDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val user = SessionManager.getUser(this)
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        teacherId = user.id
        binding.tvTeacherWelcome.text = "Xin chào, ${user.fullName}"

        adapter = TeacherQuizAdapter(
            onOpenSession = { quiz -> openExamSession(quiz) },
            onEditQuiz = { quiz ->
                val intent = Intent(this, CreateQuizActivity::class.java).apply {
                    putExtra(CreateQuizActivity.EXTRA_EDIT_QUIZ_ID, quiz.id)
                }
                startActivity(intent)
            },
            onDuplicateQuiz = { quiz -> duplicateQuiz(quiz) },
            onDeleteQuiz = { quiz -> confirmDeleteQuiz(quiz) }
        )

        binding.rvTeacherQuizzes.layoutManager = LinearLayoutManager(this)
        binding.rvTeacherQuizzes.adapter = adapter

        binding.btnLogout.setOnClickListener {
            SessionManager.logout(this)
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        binding.btnCreateManual.setOnClickListener {
            startActivity(Intent(this, CreateQuizActivity::class.java))
        }

        binding.btnDownloadTemplate.setOnClickListener { downloadExcelTemplate() }

        binding.btnImportExcel.setOnClickListener {
            excelPickerLauncher.launch(
                arrayOf(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/vnd.ms-excel",
                    "text/csv",
                    "text/comma-separated-values",
                    "*/*"
                )
            )
        }

        binding.swipeRefresh.setOnRefreshListener { loadQuizzes() }
    }

    override fun onResume() {
        super.onResume()
        loadQuizzes()
    }

    private fun loadQuizzes() {
        binding.swipeRefresh.isRefreshing = true
        RetrofitClient.getApi(this).getQuizzesByTeacher(teacherId)
            .enqueue(object : Callback<List<QuizDTO>> {
                override fun onResponse(call: Call<List<QuizDTO>>, response: Response<List<QuizDTO>>) {
                    binding.swipeRefresh.isRefreshing = false
                    val list = response.body().orEmpty()
                    adapter.submitList(list)
                    binding.tvEmptyQuizzes.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                }

                override fun onFailure(call: Call<List<QuizDTO>>, t: Throwable) {
                    binding.swipeRefresh.isRefreshing = false
                    Toast.makeText(this@TeacherDashboardActivity, "Lỗi tải đề: ${t.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun downloadExcelTemplate() {
        RetrofitClient.getApi(this).downloadTemplate().enqueue(object : Callback<ResponseBody> {
            override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                    val file = File(dir, "NodeQuiz_Template.xlsx")
                    file.writeBytes(body.bytes())
                    MaterialAlertDialogBuilder(this@TeacherDashboardActivity)
                        .setTitle("Đã tải file mẫu")
                        .setMessage("File mẫu 8 cột đã được lưu tại:\n${file.absolutePath}")
                        .setPositiveButton("OK", null)
                        .show()
                } else {
                    Toast.makeText(this@TeacherDashboardActivity, "Không tải được file mẫu", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
                Toast.makeText(this@TeacherDashboardActivity, "Lỗi tải file mẫu: ${t.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun showImportExcelDialog(uri: Uri) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etTitle = EditText(this).apply { hint = "Tên bộ đề (VD: Kiểm tra chương 2)" }
        val etTime = EditText(this).apply {
            hint = "Thời gian làm bài (phút)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText("5")
        }
        layout.addView(etTitle)
        layout.addView(etTime)

        MaterialAlertDialogBuilder(this)
            .setTitle("Import từ Excel / CSV")
            .setView(layout)
            .setPositiveButton("Tải lên") { _, _ ->
                val title = etTitle.text.toString().trim()
                val timeLimit = etTime.text.toString().toIntOrNull() ?: 5
                if (title.isEmpty()) {
                    Toast.makeText(this, "Vui lòng nhập tên bộ đề", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                uploadExcelFile(uri, title, timeLimit)
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun uploadExcelFile(uri: Uri, title: String, timeLimit: Int) {
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null || bytes.isEmpty()) {
            Toast.makeText(this, "Không đọc được file đã chọn", Toast.LENGTH_SHORT).show()
            return
        }

        val fileName = getFileName(uri)
        val reqFile = bytes.toRequestBody("application/octet-stream".toMediaTypeOrNull())
        val filePart = MultipartBody.Part.createFormData("file", fileName, reqFile)
        val teacherPart = teacherId.toString().toRequestBody("text/plain".toMediaTypeOrNull())
        val titlePart = title.toRequestBody("text/plain".toMediaTypeOrNull())
        val descPart = "Import từ file $fileName".toRequestBody("text/plain".toMediaTypeOrNull())
        val timePart = timeLimit.toString().toRequestBody("text/plain".toMediaTypeOrNull())

        binding.swipeRefresh.isRefreshing = true
        RetrofitClient.getApi(this).importExcel(filePart, teacherPart, titlePart, descPart, timePart)
            .enqueue(object : Callback<QuizDTO> {
                override fun onResponse(call: Call<QuizDTO>, response: Response<QuizDTO>) {
                    binding.swipeRefresh.isRefreshing = false
                    if (response.isSuccessful) {
                        Toast.makeText(this@TeacherDashboardActivity, "Import bộ đề thành công!", Toast.LENGTH_SHORT).show()
                        loadQuizzes()
                    } else {
                        MaterialAlertDialogBuilder(this@TeacherDashboardActivity)
                            .setTitle("Lỗi định dạng file Excel/CSV")
                            .setMessage(RetrofitClient.parseError(response))
                            .setPositiveButton("Đã hiểu", null)
                            .show()
                    }
                }

                override fun onFailure(call: Call<QuizDTO>, t: Throwable) {
                    binding.swipeRefresh.isRefreshing = false
                    Toast.makeText(this@TeacherDashboardActivity, "Lỗi upload: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            })
    }

    private fun getFileName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "quiz.xlsx"
            }
        }
        return "quiz.xlsx"
    }

    private fun duplicateQuiz(quiz: QuizDTO) {
        RetrofitClient.getApi(this).duplicateQuiz(quiz.id, teacherId)
            .enqueue(object : Callback<QuizDTO> {
                override fun onResponse(call: Call<QuizDTO>, response: Response<QuizDTO>) {
                    if (response.isSuccessful) {
                        Toast.makeText(this@TeacherDashboardActivity, "Đã nhân bản '${quiz.title}'", Toast.LENGTH_SHORT).show()
                        loadQuizzes()
                    } else {
                        Toast.makeText(this@TeacherDashboardActivity, RetrofitClient.parseError(response), Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onFailure(call: Call<QuizDTO>, t: Throwable) {
                    Toast.makeText(this@TeacherDashboardActivity, "Lỗi nhân bản", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun openExamSession(quiz: QuizDTO) {
        RetrofitClient.getApi(this).openSession(quiz.id).enqueue(object : Callback<SessionDTO> {
            override fun onResponse(call: Call<SessionDTO>, response: Response<SessionDTO>) {
                val session = response.body()
                if (response.isSuccessful && session != null) {
                    val intent = Intent(this@TeacherDashboardActivity, HostSessionActivity::class.java).apply {
                        putExtra(HostSessionActivity.EXTRA_ROOM_PIN, session.roomPin)
                        putExtra(HostSessionActivity.EXTRA_QUIZ_TITLE, session.quizTitle)
                    }
                    startActivity(intent)
                } else {
                    Toast.makeText(this@TeacherDashboardActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<SessionDTO>, t: Throwable) {
                Toast.makeText(this@TeacherDashboardActivity, "Lỗi mở phòng: ${t.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun confirmDeleteQuiz(quiz: QuizDTO) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Xóa bộ đề")
            .setMessage("Bạn có chắc chắn muốn xóa '${quiz.title}'?")
            .setPositiveButton("Xóa") { _, _ ->
                RetrofitClient.getApi(this).deleteQuiz(quiz.id, teacherId)
                    .enqueue(object : Callback<Map<String, Boolean>> {
                        override fun onResponse(call: Call<Map<String, Boolean>>, response: Response<Map<String, Boolean>>) {
                            if (response.isSuccessful) {
                                Toast.makeText(this@TeacherDashboardActivity, "Đã xóa bộ đề", Toast.LENGTH_SHORT).show()
                                loadQuizzes()
                            }
                        }

                        override fun onFailure(call: Call<Map<String, Boolean>>, t: Throwable) {
                            Toast.makeText(this@TeacherDashboardActivity, "Lỗi xóa đề", Toast.LENGTH_SHORT).show()
                        }
                    })
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
}
