package com.exam.wayground.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.databinding.ItemHistoryBinding
import java.util.Locale

class HistoryAdapter(
    private val onItemClick: (ExamResultDTO) -> Unit = {}
) : RecyclerView.Adapter<HistoryAdapter.HistoryVH>() {

    private val items = mutableListOf<ExamResultDTO>()

    fun submitList(list: List<ExamResultDTO>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryVH {
        val binding = ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HistoryVH(binding)
    }

    override fun onBindViewHolder(holder: HistoryVH, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class HistoryVH(private val binding: ItemHistoryBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ExamResultDTO) {
            binding.tvHistoryQuizTitle.text = item.studentName
            binding.tvHistoryGrade.text = String.format(Locale.US, "%.2f", item.gradeScale10)
            binding.tvHistoryMeta.text = "Đúng ${item.score}/${item.totalQuestions} câu • ${item.submittedAt} (Chạm để xem lại)"
            binding.root.setOnClickListener { onItemClick(item) }
        }
    }
}
