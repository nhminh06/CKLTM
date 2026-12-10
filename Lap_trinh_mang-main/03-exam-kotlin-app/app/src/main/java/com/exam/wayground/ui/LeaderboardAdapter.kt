package com.exam.wayground.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.databinding.ItemLeaderboardBinding
import java.util.Locale

class LeaderboardAdapter : RecyclerView.Adapter<LeaderboardAdapter.LeaderVH>() {

    private val items = mutableListOf<ExamResultDTO>()

    fun submitList(list: List<ExamResultDTO>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LeaderVH {
        val binding = ItemLeaderboardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return LeaderVH(binding)
    }

    override fun onBindViewHolder(holder: LeaderVH, position: Int) {
        holder.bind(items[position], position + 1)
    }

    override fun getItemCount(): Int = items.size

    class LeaderVH(private val binding: ItemLeaderboardBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ExamResultDTO, rank: Int) {
            binding.tvRank.text = "#$rank"
            binding.tvStudentName.text = item.studentName
            binding.tvScore.text = String.format(
                Locale.US,
                "%.2f điểm (%d/%d)",
                item.gradeScale10,
                item.score,
                item.totalQuestions
            )
        }
    }
}
