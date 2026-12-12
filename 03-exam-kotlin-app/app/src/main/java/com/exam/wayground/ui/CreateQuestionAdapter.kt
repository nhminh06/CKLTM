package com.exam.wayground.ui

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.CheckBox
import androidx.recyclerview.widget.RecyclerView
import com.exam.wayground.data.model.QuestionDTO
import com.exam.wayground.databinding.ItemCreateQuestionBinding

class CreateQuestionAdapter(
    private val onModified: () -> Unit = {},
    private val onRequestDelete: (position: Int, hasContent: Boolean) -> Unit = { _, _ -> }
) : RecyclerView.Adapter<CreateQuestionAdapter.QuestionFormVH>() {

    data class QuestionDraft(
        var content: String = "",
        var optA: String = "",
        var optB: String = "",
        var optC: String = "",
        var optD: String = "",
        var correctIndices: MutableSet<Int> = mutableSetOf(0),
        var timeLimitSeconds: Int = 30,
        var explanation: String = ""
    ) {
        fun hasAnyContent(): Boolean =
            content.isNotBlank() || optA.isNotBlank() || optB.isNotBlank() ||
                optC.isNotBlank() || optD.isNotBlank() || explanation.isNotBlank()
    }

    sealed class ValidationResult {
        data class Valid(val questions: List<QuestionDTO>) : ValidationResult()
        data class Invalid(val questionIndex: Int, val message: String) : ValidationResult()
    }

    private val drafts = mutableListOf<QuestionDraft>()

    fun addEmptyQuestion(markDirty: Boolean = true) {
        drafts.add(QuestionDraft())
        notifyItemInserted(drafts.size - 1)
        if (markDirty) onModified()
    }

    fun removeQuestionAt(position: Int): Boolean {
        if (drafts.size <= 1 || position !in drafts.indices) return false
        drafts.removeAt(position)
        notifyItemRemoved(position)
        notifyItemRangeChanged(position, drafts.size - position)
        onModified()
        return true
    }

    fun setQuestions(questions: List<QuestionDTO>) {
        drafts.clear()
        for (q in questions) {
            val cSet = (q.correctIndices ?: listOf(q.correctIndex ?: 0)).toMutableSet()
            if (cSet.isEmpty()) cSet.add(0)
            drafts.add(
                QuestionDraft(
                    content = q.content,
                    optA = q.options.getOrElse(0) { "" },
                    optB = q.options.getOrElse(1) { "" },
                    optC = q.options.getOrElse(2) { "" },
                    optD = q.options.getOrElse(3) { "" },
                    correctIndices = cSet,
                    timeLimitSeconds = q.timeLimitSeconds.coerceAtLeast(5),
                    explanation = q.explanation.orEmpty()
                )
            )
        }
        notifyDataSetChanged()
    }

    fun validateAndBuild(): ValidationResult {
        if (drafts.isEmpty()) {
            return ValidationResult.Invalid(0, "Bộ đề cần có ít nhất 1 câu hỏi")
        }
        val result = mutableListOf<QuestionDTO>()
        for ((index, d) in drafts.withIndex()) {
            val num = index + 1
            if (d.content.trim().isEmpty()) {
                return ValidationResult.Invalid(index, "Câu $num: chưa nhập nội dung câu hỏi")
            }
            if (d.optA.trim().isEmpty()) {
                return ValidationResult.Invalid(index, "Câu $num: chưa nhập đáp án A")
            }
            if (d.optB.trim().isEmpty()) {
                return ValidationResult.Invalid(index, "Câu $num: chưa nhập đáp án B")
            }
            if (d.optC.trim().isEmpty()) {
                return ValidationResult.Invalid(index, "Câu $num: chưa nhập đáp án C")
            }
            if (d.optD.trim().isEmpty()) {
                return ValidationResult.Invalid(index, "Câu $num: chưa nhập đáp án D")
            }
            if (d.correctIndices.isEmpty()) {
                return ValidationResult.Invalid(index, "Câu $num: chưa chọn đáp án đúng")
            }
            val sortedCorrect = d.correctIndices.sorted()
            val qType = if (sortedCorrect.size > 1) "MULTIPLE" else "SINGLE"
            result.add(
                QuestionDTO(
                    id = 0,
                    content = d.content.trim(),
                    options = listOf(d.optA.trim(), d.optB.trim(), d.optC.trim(), d.optD.trim()),
                    correctIndex = sortedCorrect.first(),
                    questionType = qType,
                    correctIndices = sortedCorrect,
                    timeLimitSeconds = d.timeLimitSeconds.coerceIn(5, 300),
                    explanation = d.explanation.trim()
                )
            )
        }
        return ValidationResult.Valid(result)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QuestionFormVH {
        val binding = ItemCreateQuestionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return QuestionFormVH(binding)
    }

    override fun onBindViewHolder(holder: QuestionFormVH, position: Int) {
        holder.bind(drafts[position], position)
    }

    override fun getItemCount(): Int = drafts.size

    inner class QuestionFormVH(private val binding: ItemCreateQuestionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val checkBoxes: List<CheckBox> = listOf(binding.cbA, binding.cbB, binding.cbC, binding.cbD)
        private var currentWatchers = mutableListOf<Pair<android.widget.EditText, TextWatcher>>()

        fun bind(draft: QuestionDraft, position: Int) {
            currentWatchers.forEach { (et, watcher) -> et.removeTextChangedListener(watcher) }
            currentWatchers.clear()

            binding.tvQuestionIndex.text = "Câu ${position + 1}"
            binding.etQContent.setText(draft.content)
            binding.etOptA.setText(draft.optA)
            binding.etOptB.setText(draft.optB)
            binding.etOptC.setText(draft.optC)
            binding.etOptD.setText(draft.optD)
            binding.etTimeSec.setText(draft.timeLimitSeconds.toString())
            binding.etExplanation.setText(draft.explanation)

            binding.btnDeleteQuestion.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION && pos in drafts.indices) {
                    onRequestDelete(pos, drafts[pos].hasAnyContent())
                }
            }

            checkBoxes.forEachIndexed { idx, cb ->
                cb.setOnCheckedChangeListener(null)
                cb.isChecked = draft.correctIndices.contains(idx)
                cb.setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        draft.correctIndices.add(idx)
                        onModified()
                    } else if (draft.correctIndices.size > 1) {
                        draft.correctIndices.remove(idx)
                        onModified()
                    } else {
                        cb.isChecked = true
                    }
                }
            }

            attachWatcher(binding.etQContent) { draft.content = it }
            attachWatcher(binding.etOptA) { draft.optA = it }
            attachWatcher(binding.etOptB) { draft.optB = it }
            attachWatcher(binding.etOptC) { draft.optC = it }
            attachWatcher(binding.etOptD) { draft.optD = it }
            attachWatcher(binding.etTimeSec) { draft.timeLimitSeconds = it.toIntOrNull() ?: 30 }
            attachWatcher(binding.etExplanation) { draft.explanation = it }
        }

        private fun attachWatcher(et: android.widget.EditText, onChange: (String) -> Unit) {
            val watcher = object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    onChange(s?.toString() ?: "")
                    onModified()
                }
                override fun afterTextChanged(s: Editable?) {}
            }
            et.addTextChangedListener(watcher)
            currentWatchers.add(et to watcher)
        }
    }
}
