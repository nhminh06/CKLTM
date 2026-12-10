package com.exam.wayground.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.R
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.data.model.QrSessionPayload
import com.exam.wayground.data.model.SessionDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityStudentHomeBinding
import com.exam.wayground.utils.SessionManager
import com.google.gson.Gson
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class StudentHomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStudentHomeBinding
    private lateinit var historyAdapter: HistoryAdapter
    private var studentId: Int = -1

    private val qrLauncher = registerForActivityResult(ScanContract()) { result ->
        val raw = result.contents ?: return@registerForActivityResult
        try {
            val payload = Gson().fromJson(raw, QrSessionPayload::class.java)
            if (payload != null && payload.serverUrl.isNotBlank() && payload.roomPin.isNotBlank()) {
                RetrofitClient.updateServerUrl(this, payload.serverUrl)
                binding.etRoomPin.setText(payload.roomPin)
                joinRoom(payload.roomPin)
            } else {
                Toast.makeText(this, "Mã QR không hợp lệ", Toast.LENGTH_LONG).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Không đọc được dữ liệu QR phòng thi", Toast.LENGTH_LONG).show()
        }
    }

    private val cameraPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchScanner()
        else Toast.makeText(this, "Cần quyền Camera để quét QR", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStudentHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnToggleTheme.setOnClickListener { com.exam.wayground.utils.ThemeManager.toggleTheme(this) }

        val user = SessionManager.getUser(this)
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        studentId = user.id
        binding.tvStudentWelcome.text = "Xin chào, ${user.fullName}"

        historyAdapter = HistoryAdapter { item ->
            if (item.submissionId > 0) {
                val intent = Intent(this, QuizReviewActivity::class.java).apply {
                    putExtra(QuizReviewActivity.EXTRA_SUBMISSION_ID, item.submissionId)
                    putExtra(QuizReviewActivity.EXTRA_TITLE, item.studentName)
                }
                startActivity(intent)
            }
        }
        binding.rvHistory.layoutManager = LinearLayoutManager(this)
        binding.rvHistory.adapter = historyAdapter

        binding.btnLogout.setOnClickListener {
            SessionManager.logout(this)
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        binding.btnJoinPin.setOnClickListener {
            val pin = binding.etRoomPin.text?.toString()?.trim().orEmpty()
            if (pin.length != 6) {
                Toast.makeText(this, "Vui lòng nhập đủ mã PIN 6 số", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            joinRoom(pin)
        }

        binding.btnScanQrRoom.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
            ) {
                launchScanner()
            } else {
                cameraPermLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            if (item.itemId == R.id.nav_join) {
                binding.layoutJoinTab.visibility = View.VISIBLE
                binding.layoutHistoryTab.visibility = View.GONE
            } else {
                binding.layoutJoinTab.visibility = View.GONE
                binding.layoutHistoryTab.visibility = View.VISIBLE
                loadHistory()
            }
            true
        }
    }

    private fun launchScanner() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Quét mã QR phòng thi trên màn hình Giáo viên")
            setBeepEnabled(true)
            setOrientationLocked(false)
        }
        qrLauncher.launch(options)
    }

    private fun joinRoom(pin: String) {
        RetrofitClient.getApi(this).joinSession(pin).enqueue(object : Callback<SessionDTO> {
            override fun onResponse(call: Call<SessionDTO>, response: Response<SessionDTO>) {
                if (response.code() == 401) {
                    SessionManager.logout(this@StudentHomeActivity)
                    startActivity(Intent(this@StudentHomeActivity, LoginActivity::class.java))
                    finish()
                    return
                }
                val session = response.body()
                if (response.isSuccessful && session != null) {
                    val intent = Intent(this@StudentHomeActivity, QuizPlayActivity::class.java).apply {
                        putExtra(QuizPlayActivity.EXTRA_ROOM_PIN, session.roomPin)
                        putExtra(QuizPlayActivity.EXTRA_QUIZ_TITLE, session.quizTitle)
                        putExtra(QuizPlayActivity.EXTRA_TIME_LIMIT, session.timeLimitMinutes)
                    }
                    startActivity(intent)
                } else {
                    Toast.makeText(this@StudentHomeActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<SessionDTO>, t: Throwable) {
                Toast.makeText(this@StudentHomeActivity, "Lỗi kết nối: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        })
    }

    private fun loadHistory() {
        RetrofitClient.getApi(this).getStudentHistory(studentId)
            .enqueue(object : Callback<List<ExamResultDTO>> {
                override fun onResponse(call: Call<List<ExamResultDTO>>, response: Response<List<ExamResultDTO>>) {
                    if (response.code() == 401) {
                        SessionManager.logout(this@StudentHomeActivity)
                        startActivity(Intent(this@StudentHomeActivity, LoginActivity::class.java))
                        finish()
                        return
                    }
                    val list = response.body().orEmpty()
                    historyAdapter.submitList(list)
                    binding.tvEmptyHistory.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                }

                override fun onFailure(call: Call<List<ExamResultDTO>>, t: Throwable) {
                    Toast.makeText(this@StudentHomeActivity, "Lỗi tải lịch sử", Toast.LENGTH_SHORT).show()
                }
            })
    }
}
