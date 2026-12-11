package com.exam.wayground.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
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
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class ReviewAnswersActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROOM_PIN = "extra_room_pin"
    }

    private lateinit var binding: ActivityReviewAnswersBinding
    private lateinit var adapter: ReviewAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReviewAnswersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val roomPin = intent.getStringExtra(EXTRA_ROOM_PIN).orEmpty()
        val studentId = SessionManager.getUser(this)?.id ?: return

        adapter = ReviewAdapter()
        binding.rvReview.layoutManager = LinearLayoutManager(this)
        binding.rvReview.adapter = adapter

        RetrofitClient.getApi(this).getStudentReview(roomPin, studentId)
            .enqueue(object : Callback<List<QuestionReviewDTO>> {
                override fun onResponse(call: Call<List<QuestionReviewDTO>>, response: Response<List<QuestionReviewDTO>>) {
                    if (response.isSuccessful) {
                        adapter.submitList(response.body().orEmpty())
                    } else {
                        Toast.makeText(this@ReviewAnswersActivity, RetrofitClient.parseError(response), Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onFailure(call: Call<List<QuestionReviewDTO>>, t: Throwable) {
                    Toast.makeText(this@ReviewAnswersActivity, "Lỗi tải chi tiết bài làm", Toast.LENGTH_SHORT).show()
                }
            })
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
                b.tvReviewStatus.text = "Câu ${pos + 1} • ${if (item.correct) "Chính xác" else "Chưa đúng"}"
                b.tvReviewStatus.setTextColor(
                    ContextCompat.getColor(ctx, if (item.correct) R.color.status_success else R.color.status_error)
                )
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
                b.tvReviewCorrect.text = "Đáp án đúng: $correctText"
                b.tvReviewExplanation.text =
                    if (!item.explanation.isNullOrBlank()) "Giải thích: ${item.explanation}" else ""
            }
        }
    }
}
