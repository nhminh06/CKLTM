package com.exam.wayground.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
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
import com.google.android.material.snackbar.Snackbar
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
    private var isJoiningRoom: Boolean = false

    private val qrLauncher = registerForActivityResult(ScanContract()) { result ->
        val raw = result.contents ?: return@registerForActivityResult
        try {
            val payload = Gson().fromJson(raw, QrSessionPayload::class.java)
            if (payload != null && payload.roomPin.isNotBlank()) {
                val url = payload.serverUrl
                val isLoopback = url.contains("127.0.0.1") || url.contains("localhost") || url.contains("10.0.2.2")
                if (url.isNotBlank() && !isLoopback) {
                    RetrofitClient.updateServerUrl(this, url)
                }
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

        val user = SessionManager.getUser(this)
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        studentId = user.id
        binding.tvStudentWelcome.text = "Xin chào, ${user.fullName}"

        historyAdapter = HistoryAdapter { pin ->
            startActivity(Intent(this, ReviewAnswersActivity::class.java).apply {
                putExtra(ReviewAnswersActivity.EXTRA_ROOM_PIN, pin)
            })
        }
        binding.rvHistory.layoutManager = LinearLayoutManager(this)
        binding.rvHistory.adapter = historyAdapter

        binding.etRoomPin.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.tilRoomPin.error = null
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnLogout.setOnClickListener {
            SessionManager.logout(this)
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        binding.btnJoinPin.setOnClickListener {
            val pin = binding.etRoomPin.text?.toString()?.trim().orEmpty()
            if (pin.length != 6) {
                binding.tilRoomPin.error = "Vui lòng nhập đủ mã PIN 6 số"
                return@setOnClickListener
            }
            binding.tilRoomPin.error = null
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

    private fun setJoinLoading(loading: Boolean) {
        isJoiningRoom = loading
        binding.btnJoinPin.isEnabled = !loading
        binding.btnScanQrRoom.isEnabled = !loading
        binding.btnJoinPin.text = if (loading) "Đang kết nối…" else "Vào phòng"
    }

    private fun joinRoom(pin: String) {
        if (isJoiningRoom) return
        setJoinLoading(true)
        RetrofitClient.getApi(this).joinSession(pin, studentId).enqueue(object : Callback<SessionDTO> {
            override fun onResponse(call: Call<SessionDTO>, response: Response<SessionDTO>) {
                if (isDestroyed || isFinishing) return
                setJoinLoading(false)
                val session = response.body()
                if (response.isSuccessful && session != null) {
                    val target = if (session.status == "PLAYING") {
                        Intent(this@StudentHomeActivity, QuizPlayActivity::class.java).apply {
                            putExtra(QuizPlayActivity.EXTRA_ROOM_PIN, session.roomPin)
                            putExtra(QuizPlayActivity.EXTRA_QUIZ_TITLE, session.quizTitle)
                            putExtra(QuizPlayActivity.EXTRA_TIME_LIMIT, session.timeLimitMinutes)
                            putExtra(QuizPlayActivity.EXTRA_SHUFFLE_OPTIONS, session.shuffleOptions)
                            putExtra(QuizPlayActivity.EXTRA_SHOW_ANSWERS, session.showAnswers)
                        }
                    } else {
                        Intent(this@StudentHomeActivity, StudentLobbyActivity::class.java).apply {
                            putExtra(StudentLobbyActivity.EXTRA_ROOM_PIN, session.roomPin)
                            putExtra(StudentLobbyActivity.EXTRA_QUIZ_TITLE, session.quizTitle)
                            putExtra(StudentLobbyActivity.EXTRA_TIME_LIMIT, session.timeLimitMinutes)
                        }
                    }
                    startActivity(target)
                } else {
                    val errMsg = RetrofitClient.parseError(response)
                    binding.tilRoomPin.error = errMsg
                }
            }

            override fun onFailure(call: Call<SessionDTO>, t: Throwable) {
                if (isDestroyed || isFinishing) return
                setJoinLoading(false)
                binding.tilRoomPin.error = "Lỗi kết nối: ${t.localizedMessage}"
            }
        })
    }

    private fun loadHistory() {
        binding.pbHistoryLoading.visibility = View.VISIBLE
        binding.tvEmptyHistory.visibility = View.GONE
        RetrofitClient.getApi(this).getStudentHistory(studentId)
            .enqueue(object : Callback<List<ExamResultDTO>> {
                override fun onResponse(call: Call<List<ExamResultDTO>>, response: Response<List<ExamResultDTO>>) {
                    if (isDestroyed || isFinishing) return
                    binding.pbHistoryLoading.visibility = View.GONE
                    if (response.isSuccessful) {
                        val list = response.body().orEmpty()
                        historyAdapter.submitList(list)
                        binding.tvEmptyHistory.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    } else {
                        showHistoryRetry(RetrofitClient.parseError(response))
                    }
                }

                override fun onFailure(call: Call<List<ExamResultDTO>>, t: Throwable) {
                    if (isDestroyed || isFinishing) return
                    binding.pbHistoryLoading.visibility = View.GONE
                    showHistoryRetry("Không tải được lịch sử bài làm")
                }
            })
    }

    private fun showHistoryRetry(message: String) {
        if (isFinishing || isDestroyed) return
        Snackbar.make(binding.root, message, Snackbar.LENGTH_INDEFINITE)
            .setAction("Thử lại") { loadHistory() }
            .show()
    }
}
