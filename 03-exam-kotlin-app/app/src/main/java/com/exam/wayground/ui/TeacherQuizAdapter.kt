package com.exam.wayground.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.recyclerview.widget.RecyclerView
import com.exam.wayground.R
import com.exam.wayground.data.model.QuizDTO
import com.exam.wayground.databinding.ItemTeacherQuizBinding

class TeacherQuizAdapter(
    private val onOpenSession: (QuizDTO) -> Unit,
    private val onEditQuiz: (QuizDTO) -> Unit,
    private val onDuplicateQuiz: (QuizDTO) -> Unit,
    private val onDeleteQuiz: (QuizDTO) -> Unit
) : RecyclerView.Adapter<TeacherQuizAdapter.QuizVH>() {

    private val items = mutableListOf<QuizDTO>()

    fun submitList(list: List<QuizDTO>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QuizVH {
        val binding = ItemTeacherQuizBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return QuizVH(binding)
    }

    override fun onBindViewHolder(holder: QuizVH, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class QuizVH(private val binding: ItemTeacherQuizBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(quiz: QuizDTO) {
            binding.tvQuizTitle.text = quiz.title
            binding.tvQuizMeta.text = "${quiz.questionCount} câu hỏi • ${quiz.timeLimitMinutes} phút"
            binding.btnOpenRoom.setOnClickListener { onOpenSession(quiz) }
            binding.btnEditQuiz.setOnClickListener { onEditQuiz(quiz) }
            binding.btnDuplicateQuiz.setOnClickListener { onDuplicateQuiz(quiz) }
            binding.btnDeleteQuiz.setOnClickListener { onDeleteQuiz(quiz) }
            binding.btnQuizMenu.setOnClickListener { anchor ->
                PopupMenu(anchor.context, anchor).apply {
                    menuInflater.inflate(R.menu.menu_teacher_quiz_actions, menu)
                    setOnMenuItemClickListener { item ->
                        when (item.itemId) {
                            R.id.action_open_room -> {
                                onOpenSession(quiz)
                                true
                            }
                            R.id.action_edit_quiz -> {
                                onEditQuiz(quiz)
                                true
                            }
                            R.id.action_duplicate_quiz -> {
                                onDuplicateQuiz(quiz)
                                true
                            }
                            R.id.action_delete_quiz -> {
                                onDeleteQuiz(quiz)
                                true
                            }
                            else -> false
                        }
                    }
                }.show()
            }
        }
    }
}
