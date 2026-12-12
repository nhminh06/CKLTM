package com.exam.wayground.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.exam.wayground.data.model.TeacherSessionHistoryDTO
import com.exam.wayground.databinding.ItemTeacherSessionHistoryBinding

class TeacherSessionHistoryAdapter(
    private val onOpen: (TeacherSessionHistoryDTO) -> Unit
) : RecyclerView.Adapter<TeacherSessionHistoryAdapter.SessionViewHolder>() {

    private val items = mutableListOf<TeacherSessionHistoryDTO>()

    fun submitList(list: List<TeacherSessionHistoryDTO>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SessionViewHolder {
        val binding = ItemTeacherSessionHistoryBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return SessionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SessionViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class SessionViewHolder(
        private val binding: ItemTeacherSessionHistoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: TeacherSessionHistoryDTO) {
            binding.tvTeacherHistoryQuizTitle.text = item.quizTitle
            binding.tvTeacherHistoryPin.text = "Mã phòng ${item.roomPin}"
            binding.tvTeacherHistoryMeta.text =
                "${item.createdAt} • ${item.participantCount} tham gia • ${item.completedCount} đã nộp"
            binding.tvTeacherHistoryStatus.text = when (item.status) {
                "FINISHED" -> "Đã kết thúc"
                "PLAYING" -> "Đang thi"
                else -> "Đang chờ"
            }
            binding.root.setOnClickListener { onOpen(item) }
        }
    }
}
