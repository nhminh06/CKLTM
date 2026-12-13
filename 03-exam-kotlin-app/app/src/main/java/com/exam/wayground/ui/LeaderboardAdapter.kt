package com.exam.wayground.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.exam.wayground.data.model.ExamResultDTO
import com.exam.wayground.databinding.ItemLeaderboardBinding
import java.util.Locale

class LeaderboardAdapter : RecyclerView.Adapter<LeaderboardAdapter.LeaderVH>() {

    private val items = mutableListOf<ExamResultDTO>()
    private val statusLabels = mutableListOf<String?>()
    private var hideScore: Boolean = false

    fun submitList(
        list: List<ExamResultDTO>,
        statuses: List<String?> = emptyList(),
        hideScore: Boolean = false
    ) {
        items.clear()
        items.addAll(list)
        statusLabels.clear()
        statusLabels.addAll(statuses)
        this.hideScore = hideScore
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LeaderVH {
        val binding = ItemLeaderboardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return LeaderVH(binding)
    }

    override fun onBindViewHolder(holder: LeaderVH, position: Int) {
        val status = statusLabels.getOrNull(position)
        holder.bind(items[position], position + 1, status, hideScore)
    }

    override fun getItemCount(): Int = items.size

    class LeaderVH(private val binding: ItemLeaderboardBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ExamResultDTO, rank: Int, statusLabel: String?, hideScore: Boolean) {
            binding.tvRank.text = if (hideScore) {
                "#$rank"
            } else {
                when (rank) {
                    1 -> "🥇"
                    2 -> "🥈"
                    3 -> "🥉"
                    else -> "#$rank"
                }
            }
            binding.tvStudentName.text = item.studentName
            if (!statusLabel.isNullOrBlank()) {
                binding.tvStudentStatus.visibility = View.VISIBLE
                binding.tvStudentStatus.text = statusLabel
            } else {
                binding.tvStudentStatus.visibility = View.GONE
                binding.tvStudentStatus.text = ""
            }
            if (hideScore) {
                binding.tvScore.text = "Sẵn sàng"
            } else {
                val grade10 = if (item.totalQuestions > 0) item.score * 10.0 / item.totalQuestions else item.gradeScale10
                val streakPart = if (item.maxStreak >= 2) " • 🔥${item.maxStreak}" else ""
                binding.tvScore.text = String.format(
                    Locale.US,
                    "%.2f/10 (%d/%d)%s",
                    grade10,
                    item.score,
                    item.totalQuestions,
                    streakPart
                )
            }
        }
    }
}
