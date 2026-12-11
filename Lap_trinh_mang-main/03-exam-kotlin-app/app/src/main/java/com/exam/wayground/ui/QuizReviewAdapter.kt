package com.exam.wayground.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.exam.wayground.R
import com.exam.wayground.data.model.QuestionReviewDTO
import com.exam.wayground.databinding.ItemReviewQuestionBinding

class QuizReviewAdapter : RecyclerView.Adapter<QuizReviewAdapter.ReviewVH>() {

    private val items = mutableListOf<QuestionReviewDTO>()
    private val labels = listOf("A", "B", "C", "D")

    fun submitList(list: List<QuestionReviewDTO>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReviewVH {
        val binding = ItemReviewQuestionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ReviewVH(binding)
    }

    override fun onBindViewHolder(holder: ReviewVH, position: Int) {
        holder.bind(items[position], position)
    }

    override fun getItemCount(): Int = items.size

    inner class ReviewVH(private val binding: ItemReviewQuestionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: QuestionReviewDTO, position: Int) {
            val ctx = binding.root.context
            binding.tvReviewIndex.text = "Câu ${position + 1}"
            

            val successColor = ContextCompat.getColor(ctx, R.color.status_success)
            val errorColor = ContextCompat.getColor(ctx, R.color.status_error)

            if (item.correct) {
                binding.tvReviewBadge.text = "✓ ĐÚNG"
                binding.tvReviewBadge.setTextColor(successColor)
            } else {
                binding.tvReviewBadge.text = "✗ SAI"
                binding.tvReviewBadge.setTextColor(errorColor)
            }

            val order = optionOrder(item.questionId, com.exam.wayground.utils.SessionManager.getUser(ctx)?.id ?: 0)
            binding.tvReviewContent.text = item.content + "\n" + order.mapIndexed { index, original ->
                "${labels[index]}. ${item.options[original]}"
            }.joinToString("\n")
            val chosenText = if (item.chosenIndex != null && item.chosenIndex in item.options.indices) {
                "${labels.getOrElse(order.indexOf(item.chosenIndex)) { "?" }}. ${item.options[item.chosenIndex]}"
            } else {
                "(Không chọn đáp án)"
            }
            binding.tvReviewChosen.text = "Bạn chọn: $chosenText"
            binding.tvReviewChosen.setTextColor(if (item.correct) successColor else errorColor)

            val correctText = if (item.correctIndex in item.options.indices) {
                "${labels.getOrElse(order.indexOf(item.correctIndex)) { "?" }}. ${item.options[item.correctIndex]}"
            } else {
                ""
            }
            binding.tvReviewCorrect.text = "Đáp án đúng: $correctText"
        }
    }
}

