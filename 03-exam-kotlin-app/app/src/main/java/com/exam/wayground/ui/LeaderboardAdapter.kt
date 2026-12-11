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
            binding.tvRank.text = when (rank) {
                1 -> "🥇"
                2 -> "🥈"
                3 -> "🥉"
                else -> "#$rank"
            }
            binding.tvStudentName.text = item.studentName
            val streakPart = if (item.maxStreak >= 2) " • 🔥${item.maxStreak}" else ""
            binding.tvScore.text = String.format(
                Locale.US,
                "%d đ (%d/%d)%s",
                item.gamePoints,
                item.score,
                item.totalQuestions,
                streakPart
            )
        }
    }
}
