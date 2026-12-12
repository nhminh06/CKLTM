package com.exam.wayground.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.exam.wayground.data.model.TeacherSessionHistoryDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityTeacherSessionHistoryBinding
import com.exam.wayground.utils.SessionManager
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class TeacherSessionHistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTeacherSessionHistoryBinding
    private lateinit var adapter: TeacherSessionHistoryAdapter
    private var teacherId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTeacherSessionHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val user = SessionManager.getUser(this)
        if (user == null || !user.role.equals("TEACHER", ignoreCase = true)) {
            Toast.makeText(this, "Chỉ giáo viên mới xem được lịch sử phòng thi", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        teacherId = user.id

        binding.btnBackTeacherHistory.setOnClickListener { finish() }
        adapter = TeacherSessionHistoryAdapter { session ->
            startActivity(Intent(this, HostSessionActivity::class.java).apply {
                putExtra(HostSessionActivity.EXTRA_ROOM_PIN, session.roomPin)
                putExtra(HostSessionActivity.EXTRA_QUIZ_TITLE, session.quizTitle)
                putExtra(HostSessionActivity.EXTRA_HISTORY_READ_ONLY, true)
            })
        }
        binding.rvTeacherHistory.layoutManager = LinearLayoutManager(this)
        binding.rvTeacherHistory.adapter = adapter
        binding.swipeTeacherHistory.setOnRefreshListener { loadHistory() }
        loadHistory()
    }

    private fun loadHistory() {
        binding.pbTeacherHistory.visibility = if (binding.swipeTeacherHistory.isRefreshing) View.GONE else View.VISIBLE
        binding.tvTeacherHistoryEmpty.visibility = View.GONE
        RetrofitClient.getApi(this).getTeacherSessionHistory(teacherId)
            .enqueue(object : Callback<List<TeacherSessionHistoryDTO>> {
                override fun onResponse(
                    call: Call<List<TeacherSessionHistoryDTO>>,
                    response: Response<List<TeacherSessionHistoryDTO>>
                ) {
                    if (isFinishing || isDestroyed) return
                    binding.pbTeacherHistory.visibility = View.GONE
                    binding.swipeTeacherHistory.isRefreshing = false
                    if (response.isSuccessful) {
                        val sessions = response.body().orEmpty()
                        adapter.submitList(sessions)
                        binding.tvTeacherHistoryEmpty.visibility = if (sessions.isEmpty()) View.VISIBLE else View.GONE
                    } else {
                        showRetry(RetrofitClient.parseError(response))
                    }
                }

                override fun onFailure(call: Call<List<TeacherSessionHistoryDTO>>, t: Throwable) {
                    if (isFinishing || isDestroyed) return
                    binding.pbTeacherHistory.visibility = View.GONE
                    binding.swipeTeacherHistory.isRefreshing = false
                    showRetry("Không tải được lịch sử phòng thi")
                }
            })
    }

    private fun showRetry(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_INDEFINITE)
            .setAction("Thử lại") { loadHistory() }
            .show()
    }
}
