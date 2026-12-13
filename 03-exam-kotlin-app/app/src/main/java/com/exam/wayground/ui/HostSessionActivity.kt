package com.exam.wayground.ui

import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.*
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityHostSessionBinding
import com.exam.wayground.utils.ExcelFileHelper
import com.exam.wayground.utils.ServerConfigManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.File

class HostSessionActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROOM_PIN = "extra_room_pin"
        const val EXTRA_QUIZ_TITLE = "extra_quiz_title"
        const val EXTRA_HISTORY_READ_ONLY = "extra_history_read_only"
    }

    private lateinit var binding: ActivityHostSessionBinding
    private lateinit var adapter: LeaderboardAdapter
    private var roomPin: String = ""
    private var currentStatus: String = "WAITING"
    private var historyReadOnly: Boolean = false

    private val handler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() {
            if (currentStatus != "FINISHED") {
                fetchSessionStatus()
                handler.postDelayed(this, 2500)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHostSessionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        roomPin = intent.getStringExtra(EXTRA_ROOM_PIN).orEmpty()
        val quizTitle = intent.getStringExtra(EXTRA_QUIZ_TITLE).orEmpty()
        historyReadOnly = intent.getBooleanExtra(EXTRA_HISTORY_READ_ONLY, false)

        binding.btnBackHostSession.setOnClickListener { finish() }
        binding.tvHostQuizTitle.text = quizTitle
        binding.tvRoomPin.text = roomPin

        adapter = LeaderboardAdapter()
        binding.rvLeaderboard.layoutManager = LinearLayoutManager(this)
        binding.rvLeaderboard.adapter = adapter

        generateQrWithLanIp()

        binding.btnStartSession.setOnClickListener { startSession() }
        binding.btnCloseSession.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Kết thúc phòng thi?")
                .setMessage("Học sinh sẽ không thể tiếp tục làm bài trong phòng này.")
                .setNegativeButton("Quay lại", null)
                .setPositiveButton("Kết thúc") { _, _ -> closeSession() }
                .show()
        }
        binding.tvRoomPin.setOnClickListener {
            val clipboard = getSystemService(android.content.ClipboardManager::class.java)
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("PIN", roomPin))
            Toast.makeText(this, "Đã sao chép mã PIN", Toast.LENGTH_SHORT).show()
        }
        binding.btnExportExcel.setOnClickListener { exportResultsExcel() }

        if (historyReadOnly) {
            currentStatus = "FINISHED"
            binding.cardLobbySettings.visibility = View.GONE
            binding.btnCloseSession.visibility = View.GONE
            binding.tvParticipantCount.text = "Lịch sử phòng thi • $roomPin"
            loadAnalytics()
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(pollRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(pollRunnable)
    }

    private fun generateQrWithLanIp() {
        RetrofitClient.getApi(this).health().enqueue(object : Callback<HealthResponse> {
            override fun onResponse(call: Call<HealthResponse>, response: Response<HealthResponse>) {
                if (isDestroyed || isFinishing) return
                val lanIp = response.body()?.lanIp
                val serverUrl = if (!lanIp.isNullOrBlank()) {
                    "http://$lanIp:8080"
                } else {
                    ServerConfigManager.getBaseUrl(this@HostSessionActivity).removeSuffix("/")
                }
                renderQr(serverUrl)
            }

            override fun onFailure(call: Call<HealthResponse>, t: Throwable) {
                if (isDestroyed || isFinishing) return
                val fallback = ServerConfigManager.getBaseUrl(this@HostSessionActivity).removeSuffix("/")
                renderQr(fallback)
            }
        })
    }

    private fun renderQr(serverUrl: String) {
        try {
            val payload = Gson().toJson(QrSessionPayload(serverUrl = serverUrl, roomPin = roomPin))
            val bitmap = BarcodeEncoder().encodeBitmap(payload, BarcodeFormat.QR_CODE, 480, 480)
            binding.ivQrCode.setImageBitmap(bitmap)
        } catch (e: Exception) {
            Toast.makeText(this, "Không tạo được QR: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchSessionStatus() {
        RetrofitClient.getApi(this).getSessionStatus(roomPin)
            .enqueue(object : Callback<SessionStatusDTO> {
                override fun onResponse(call: Call<SessionStatusDTO>, response: Response<SessionStatusDTO>) {
                    if (isDestroyed || isFinishing) return
                    val statusDto = response.body() ?: return
                    currentStatus = statusDto.session.status
                    val participants = statusDto.participants
                    val statusLabel = when (currentStatus) {
                        "WAITING" -> "Đang chờ"
                        "PLAYING" -> "Đang thi"
                        "FINISHED" -> "Đã kết thúc"
                        else -> currentStatus
                    }
                    binding.tvParticipantCount.text = "Sĩ số (${participants.size}) • $statusLabel"

                    val mapped = participants.map {
                        val grade = if (it.totalQuestions > 0) {
                            Math.round(((it.score * 10.0) / it.totalQuestions) * 100.0) / 100.0
                        } else 0.0
                        ExamResultDTO(
                            studentName = it.studentName,
                            score = it.score,
                            totalQuestions = it.totalQuestions,
                            gradeScale10 = grade,
                            submittedAt = "",
                            gamePoints = it.gamePoints,
                            maxStreak = it.maxStreak
                        )
                    }
                    val statuses = participants.map { p ->
                        when {
                            currentStatus == "WAITING" -> "Đang chờ"
                            currentStatus == "FINISHED" -> "Đã kết thúc"
                            p.totalQuestions > 0 && p.answeredCount >= p.totalQuestions -> "Đã làm xong"
                            p.answeredCount > 0 -> "Đang làm (${p.answeredCount}/${p.totalQuestions})"
                            else -> "Đang làm"
                        }
                    }
                    adapter.submitList(mapped, statuses)
                }

                override fun onFailure(call: Call<SessionStatusDTO>, t: Throwable) {
                }
            })
    }

    private fun startSession() {
        val req = StartSessionRequest(
            shuffleQuestions = binding.swShuffleQuestions.isChecked,
            shuffleOptions = binding.swShuffleOptions.isChecked,
            showAnswers = binding.swShowAnswers.isChecked
        )
        binding.btnStartSession.isEnabled = false
        RetrofitClient.getApi(this).startSession(roomPin, req)
            .enqueue(object : Callback<SessionDTO> {
                override fun onResponse(call: Call<SessionDTO>, response: Response<SessionDTO>) {
                    if (isDestroyed || isFinishing) return
                    if (response.isSuccessful) {
                        currentStatus = "PLAYING"
                        binding.cardLobbySettings.visibility = View.GONE
                        Toast.makeText(this@HostSessionActivity, "Phòng thi đã bắt đầu!", Toast.LENGTH_SHORT).show()
                        fetchSessionStatus()
                    } else {
                        binding.btnStartSession.isEnabled = true
                        Toast.makeText(this@HostSessionActivity, RetrofitClient.parseError(response), Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onFailure(call: Call<SessionDTO>, t: Throwable) {
                    if (isDestroyed || isFinishing) return
                    binding.btnStartSession.isEnabled = true
                    Toast.makeText(this@HostSessionActivity, "Lỗi bắt đầu phòng", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun closeSession() {
        binding.btnCloseSession.isEnabled = false
        RetrofitClient.getApi(this).closeSession(roomPin).enqueue(object : Callback<Map<String, Boolean>> {
            override fun onResponse(call: Call<Map<String, Boolean>>, response: Response<Map<String, Boolean>>) {
                if (isDestroyed || isFinishing) return
                binding.btnCloseSession.isEnabled = true
                if (!response.isSuccessful) {
                    Toast.makeText(this@HostSessionActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                    return
                }
                currentStatus = "FINISHED"
                binding.cardLobbySettings.visibility = View.GONE
                binding.btnCloseSession.visibility = View.GONE
                loadAnalytics()
            }

            override fun onFailure(call: Call<Map<String, Boolean>>, t: Throwable) {
                if (isDestroyed || isFinishing) return
                binding.btnCloseSession.isEnabled = true
                Toast.makeText(this@HostSessionActivity, "Lỗi kết thúc phòng", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun loadAnalytics() {
        RetrofitClient.getApi(this).getAnalytics(roomPin).enqueue(object : Callback<SessionAnalyticsDTO> {
            override fun onResponse(call: Call<SessionAnalyticsDTO>, response: Response<SessionAnalyticsDTO>) {
                if (isDestroyed || isFinishing) return
                val analytics = response.body()
                if (response.isSuccessful && analytics != null) {
                    binding.cardAnalytics.visibility = View.VISIBLE
                    binding.tvClassAccuracy.text = "Tỷ lệ chính xác chung của lớp: ${analytics.classAccuracyPercent}%"
                    binding.tvToughQuestion.text =
                        "Câu hỏi khó nhất (Sai ${analytics.toughQuestionWrongRate}%):\n${analytics.toughQuestionContent}"
                    adapter.submitList(analytics.leaderboard)
                } else {
                    showAnalyticsRetry(RetrofitClient.parseError(response))
                }
            }

            override fun onFailure(call: Call<SessionAnalyticsDTO>, t: Throwable) {
                if (isDestroyed || isFinishing) return
                showAnalyticsRetry("Không tải được thống kê lớp học")
            }
        })
    }

    private fun showAnalyticsRetry(message: String) {
        if (isFinishing || isDestroyed) return
        Snackbar.make(binding.root, message, Snackbar.LENGTH_INDEFINITE)
            .setAction("Thử lại") { loadAnalytics() }
            .show()
    }

    private fun exportResultsExcel() {
        binding.btnExportExcel.isEnabled = false
        binding.btnExportExcel.text = "Đang xuất Excel…"
        RetrofitClient.getApi(this).exportExcel(roomPin).enqueue(object : Callback<ResponseBody> {
            override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
                if (isDestroyed || isFinishing) return
                binding.btnExportExcel.isEnabled = true
                binding.btnExportExcel.text = "Xuất Excel kết quả (.xlsx)"
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Thread {
                        try {
                            val bytes = body.bytes()
                            val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                            val file = File(dir, "NodeQuiz_KetQua_$roomPin.xlsx")
                            file.writeBytes(bytes)
                            runOnUiThread {
                                if (!isDestroyed && !isFinishing) {
                                    ExcelFileHelper.showSavedFileDialog(
                                        this@HostSessionActivity,
                                        "Đã xuất báo cáo Excel",
                                        file
                                    )
                                }
                            }
                        } catch (e: Exception) {
                            runOnUiThread {
                                if (!isDestroyed && !isFinishing) {
                                    Toast.makeText(this@HostSessionActivity, "Lỗi lưu file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }.start()
                } else {
                    Toast.makeText(this@HostSessionActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
                if (isDestroyed || isFinishing) return
                binding.btnExportExcel.isEnabled = true
                binding.btnExportExcel.text = "Xuất Excel kết quả (.xlsx)"
                Toast.makeText(this@HostSessionActivity, "Lỗi xuất Excel: ${t.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        })
    }
}
