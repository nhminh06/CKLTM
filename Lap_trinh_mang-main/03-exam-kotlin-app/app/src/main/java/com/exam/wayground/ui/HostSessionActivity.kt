package com.exam.wayground.ui

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.data.model.HealthResponse
import com.exam.wayground.data.model.ParticipantDTO
import com.exam.wayground.data.model.QrSessionPayload
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityHostSessionBinding
import com.exam.wayground.utils.ServerConfigManager
import com.google.gson.Gson
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class HostSessionActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROOM_PIN = "extra_room_pin"
        const val EXTRA_QUIZ_TITLE = "extra_quiz_title"
    }

    private lateinit var binding: ActivityHostSessionBinding
    private lateinit var adapter: LeaderboardAdapter
    private var roomPin: String = ""

    private val exportExcelLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: Uri? ->
        if (uri != null) {
            downloadAndSaveExcel(uri)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() {
            fetchLeaderboard()
            fetchParticipants()
            handler.postDelayed(this, 3000)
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

        binding.btnExportExcel.setOnClickListener {
            exportExcelLauncher.launch("BangDiem_${roomPin}.xlsx")
        }
        binding.btnCopyPin.setOnClickListener {
            getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(android.content.ClipData.newPlainText("PIN", roomPin))
        }
        binding.btnCloseSession.setOnClickListener {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setMessage("Kết thúc phòng $roomPin? Học sinh sẽ không thể nộp thêm bài.")
                .setNegativeButton("Quay lại", null)
                .setPositiveButton("Kết thúc") { _, _ -> closeSession() }.show()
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
            val bitmap = BarcodeEncoder().encodeBitmap(payload, BarcodeFormat.QR_CODE, 520, 520)
            binding.ivQrCode.setImageBitmap(bitmap)
        } catch (e: Exception) {
            Toast.makeText(this, "Không tạo được QR: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchLeaderboard() {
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

    private fun fetchParticipants() {
        RetrofitClient.getApi(this).getParticipants(roomPin)
            .enqueue(object : Callback<List<ParticipantDTO>> {
                override fun onResponse(call: Call<List<ParticipantDTO>>, response: Response<List<ParticipantDTO>>) {
                    if (response.isSuccessful) {
                        val list = response.body().orEmpty()
                        val inProgress = list.filter { it.status == "IN_PROGRESS" }
                        val submitted = list.filter { it.status == "SUBMITTED" }
                        binding.tvParticipantSummary.text =
                            "Thí sinh trong phòng: ${inProgress.size} đang thi • ${submitted.size} đã nộp"

                        if (list.isEmpty()) {
                            binding.tvParticipantsList.text = "Chưa có học sinh nào vào phòng"
                        } else {
                            val summary = list.joinToString("\n") { p ->
                                "${p.studentName} · ${if (p.status == "SUBMITTED") "Đã nộp" else "Đang thi"}"
                            }
                            binding.tvParticipantsList.text = summary
                        }
                    }
                }

                override fun onFailure(call: Call<List<ParticipantDTO>>, t: Throwable) {
                }
            })
    }

    private fun downloadAndSaveExcel(targetUri: Uri) {
        binding.btnExportExcel.isEnabled = false
        RetrofitClient.getApi(this).exportLeaderboard(roomPin)
            .enqueue(object : Callback<ResponseBody> {
                override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
                    val body = response.body()
                    if (response.isSuccessful && body != null) {
                        Thread {
                            try {
                                body.use { resBody ->
                                    contentResolver.openOutputStream(targetUri)?.use { out ->
                                        resBody.byteStream().copyTo(out)
                                    }
                                }
                                runOnUiThread {
                                    binding.btnExportExcel.isEnabled = true
                                    Toast.makeText(this@HostSessionActivity, "Đã xuất bảng điểm Excel thành công!", Toast.LENGTH_LONG).show()
                                }
                            } catch (e: Exception) {
                                runOnUiThread {
                                    binding.btnExportExcel.isEnabled = true
                                    Toast.makeText(this@HostSessionActivity, "Lỗi lưu file: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }.start()
                    } else {
                        binding.btnExportExcel.isEnabled = true
                        Toast.makeText(this@HostSessionActivity, RetrofitClient.parseError(response), Toast.LENGTH_LONG).show()
                    }
                }

                override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
                    binding.btnExportExcel.isEnabled = true
                    Toast.makeText(this@HostSessionActivity, "Lỗi xuất Excel: ${t.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            })
    }

    private fun closeSession() {
        binding.btnCloseSession.isEnabled = false
        RetrofitClient.getApi(this).closeSession(roomPin).enqueue(object : Callback<Map<String, Boolean>> {
            override fun onResponse(call: Call<Map<String, Boolean>>, response: Response<Map<String, Boolean>>) {
                binding.btnCloseSession.isEnabled = true
                if (!response.isSuccessful || response.body()?.get("closed") != true) {
                    Toast.makeText(this@HostSessionActivity, "Chưa đóng được phòng. Vui lòng thử lại.", Toast.LENGTH_LONG).show()
                    return
                }
                Toast.makeText(this@HostSessionActivity, "Đã kết thúc phòng thi $roomPin", Toast.LENGTH_SHORT).show()
                finish()
            }

            override fun onFailure(call: Call<Map<String, Boolean>>, t: Throwable) {
                binding.btnCloseSession.isEnabled = true
                Toast.makeText(this@HostSessionActivity, "Mất kết nối. Vui lòng thử đóng phòng lại.", Toast.LENGTH_LONG).show()
            }
        })
    }
}
