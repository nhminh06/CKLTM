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
import com.exam.wayground.utils.ServerConfigManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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
    }

    private lateinit var binding: ActivityHostSessionBinding
    private lateinit var adapter: LeaderboardAdapter
    private var roomPin: String = ""
    private var currentStatus: String = "WAITING"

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

        binding.tvHostQuizTitle.text = quizTitle
        binding.tvRoomPin.text = roomPin

        adapter = LeaderboardAdapter()
        binding.rvLeaderboard.layoutManager = LinearLayoutManager(this)
        binding.rvLeaderboard.adapter = adapter

        generateQrWithLanIp()

        binding.btnStartSession.setOnClickListener { startSession() }
        binding.btnCloseSession.setOnClickListener { closeSession() }
        binding.btnExportExcel.setOnClickListener { exportResultsExcel() }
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
                val lanIp = response.body()?.lanIp
                val serverUrl = if (!lanIp.isNullOrBlank()) {
                    "http://$lanIp:8080"
                } else {
                    ServerConfigManager.getBaseUrl(this@HostSessionActivity).removeSuffix("/")
                }
                renderQr(serverUrl)
            }

            override fun onFailure(call: Call<HealthResponse>, t: Throwable) {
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
                    val statusDto = response.body() ?: return
                    currentStatus = statusDto.session.status
                    val participants = statusDto.participants
                    binding.tvParticipantCount.text = "Sĩ số (${participants.size}) • Trạng thái: $currentStatus"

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
                    adapter.submitList(mapped)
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
                    binding.btnStartSession.isEnabled = true
                    Toast.makeText(this@HostSessionActivity, "Lỗi bắt đầu phòng", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun closeSession() {
        RetrofitClient.getApi(this).closeSession(roomPin).enqueue(object : Callback<Map<String, Boolean>> {
            override fun onResponse(call: Call<Map<String, Boolean>>, response: Response<Map<String, Boolean>>) {
                currentStatus = "FINISHED"
                binding.cardLobbySettings.visibility = View.GONE
                binding.btnCloseSession.visibility = View.GONE
                loadAnalytics()
            }

            override fun onFailure(call: Call<Map<String, Boolean>>, t: Throwable) {
                Toast.makeText(this@HostSessionActivity, "Lỗi kết thúc phòng", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun loadAnalytics() {
        RetrofitClient.getApi(this).getAnalytics(roomPin).enqueue(object : Callback<SessionAnalyticsDTO> {
            override fun onResponse(call: Call<SessionAnalyticsDTO>, response: Response<SessionAnalyticsDTO>) {
                val analytics = response.body() ?: return
                binding.cardAnalytics.visibility = View.VISIBLE
                binding.tvClassAccuracy.text = "Tỷ lệ chính xác chung của lớp: ${analytics.classAccuracyPercent}%"
                binding.tvToughQuestion.text =
                    "Câu hỏi khó nhất (Sai ${analytics.toughQuestionWrongRate}%):\n${analytics.toughQuestionContent}"
                adapter.submitList(analytics.leaderboard)
            }

            override fun onFailure(call: Call<SessionAnalyticsDTO>, t: Throwable) {
            }
        })
    }

    private fun exportResultsExcel() {
        RetrofitClient.getApi(this).exportExcel(roomPin).enqueue(object : Callback<ResponseBody> {
            override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                    val file = File(dir, "NodeQuiz_KetQua_$roomPin.xlsx")
                    file.writeBytes(body.bytes())
                    MaterialAlertDialogBuilder(this@HostSessionActivity)
                        .setTitle("Đã xuất báo cáo Excel")
                        .setMessage("File kết quả đã được lưu tại:\n${file.absolutePath}")
                        .setPositiveButton("OK", null)
                        .show()
                } else {
                    Toast.makeText(this@HostSessionActivity, "Không xuất được file Excel", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
                Toast.makeText(this@HostSessionActivity, "Lỗi xuất Excel: ${t.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        })
    }
}
