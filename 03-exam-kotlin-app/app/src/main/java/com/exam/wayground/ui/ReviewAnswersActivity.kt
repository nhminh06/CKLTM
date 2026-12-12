package com.exam.wayground.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.exam.wayground.R
import com.exam.wayground.data.model.QuestionReviewDTO
import com.exam.wayground.data.network.RetrofitClient
import com.exam.wayground.databinding.ActivityReviewAnswersBinding
import com.exam.wayground.databinding.ItemReviewQuestionBinding
import com.exam.wayground.utils.SessionManager
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class ReviewAnswersActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROOM_PIN = "extra_room_pin"
    }

    private lateinit var binding: ActivityReviewAnswersBinding
    private lateinit var adapter: ReviewAdapter
    private var roomPin: String = ""
    private var studentId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReviewAnswersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBackReview.setOnClickListener { finish() }

        roomPin = intent.getStringExtra(EXTRA_ROOM_PIN).orEmpty()
        studentId = SessionManager.getUser(this)?.id ?: run {
            finish()
            return
        }

        adapter = ReviewAdapter()
        binding.rvReview.layoutManager = LinearLayoutManager(this)
        binding.rvReview.adapter = adapter

        if (roomPin.isBlank()) {
            binding.tvEmptyReview.visibility = View.VISIBLE
            return
        }

        loadReview()
    }

    private fun loadReview() {
        binding.pbReviewLoading.visibility = View.VISIBLE
        binding.tvEmptyReview.visibility = View.GONE
        RetrofitClient.getApi(this).getStudentReview(roomPin, studentId)
            .enqueue(object : Callback<List<QuestionReviewDTO>> {
                override fun onResponse(call: Call<List<QuestionReviewDTO>>, response: Response<List<QuestionReviewDTO>>) {
                    if (isDestroyed || isFinishing) return
                    binding.pbReviewLoading.visibility = View.GONE
                    if (response.isSuccessful) {
                        val items = response.body().orEmpty()
                        adapter.submitList(items)
                        binding.tvEmptyReview.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                    } else {
                        showRetry(RetrofitClient.parseError(response))
                    }
                }

                override fun onFailure(call: Call<List<QuestionReviewDTO>>, t: Throwable) {
                    if (isDestroyed || isFinishing) return
                    binding.pbReviewLoading.visibility = View.GONE
                    showRetry("Lỗi tải chi tiết bài làm")
                }
            })
    }

    private fun showRetry(message: String) {
        if (isFinishing || isDestroyed) return
        Snackbar.make(binding.root, message, Snackbar.LENGTH_INDEFINITE)
            .setAction("Thử lại") { loadReview() }
            .show()
    }

    class ReviewAdapter : RecyclerView.Adapter<ReviewAdapter.ReviewVH>() {
        private val items = mutableListOf<QuestionReviewDTO>()

        fun submitList(list: List<QuestionReviewDTO>) {
            items.clear()
            items.addAll(list)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReviewVH {
            val b = ItemReviewQuestionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ReviewVH(b)
        }

        override fun onBindViewHolder(holder: ReviewVH, position: Int) {
            holder.bind(items[position], position)
        }

        override fun getItemCount(): Int = items.size

        class ReviewVH(private val b: ItemReviewQuestionBinding) : RecyclerView.ViewHolder(b.root) {
            private val labels = listOf("A", "B", "C", "D")

            fun bind(item: QuestionReviewDTO, pos: Int) {
                val ctx = b.root.context
                b.tvReviewStatus.text = "Câu ${pos + 1} • ${if (item.correct) "✓ Chính xác" else "✕ Chưa đúng"}"
                b.tvReviewStatus.setTextColor(
                    ContextCompat.getColor(ctx, if (item.correct) R.color.status_success else R.color.status_error)
                )
                if (!item.answered) {
                    b.tvReviewStatus.text = "Câu ${pos + 1} • Chưa lưu câu trả lời"
                    b.tvReviewStatus.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                }
                b.tvReviewContent.text = item.content

                val chosenText = if (item.selectedIndices.isEmpty()) {
                    "Bạn chưa chọn"
                } else {
                    item.selectedIndices.joinToString(", ") { idx ->
                        "${labels.getOrElse(idx) { "?" }}. ${item.options.getOrElse(idx) { "" }}"
                    }
                }
                val correctText = item.correctIndices.joinToString(", ") { idx ->
                    "${labels.getOrElse(idx) { "?" }}. ${item.options.getOrElse(idx) { "" }}"
                }

                b.tvReviewChosen.text = "Bạn chọn: $chosenText"
                if (!item.answered) {
                    b.tvReviewChosen.text = "Không có dữ liệu câu trả lời từ lần thi này"
                }
                b.tvReviewCorrect.text = "Đáp án đúng: $correctText"
                if (!item.explanation.isNullOrBlank()) {
                    b.tvReviewExplanation.visibility = View.VISIBLE
                    b.tvReviewExplanation.text = "Giải thích: ${item.explanation}"
                } else {
                    b.tvReviewExplanation.visibility = View.GONE
                    b.tvReviewExplanation.text = ""
                }
            }
        }
    }
}
