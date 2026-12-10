package com.exam.wayground.ui

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.exam.wayground.R
import com.exam.wayground.data.model.QuestionDTO
import com.exam.wayground.databinding.ItemCreateQuestionBinding

class CreateQuestionAdapter : RecyclerView.Adapter<CreateQuestionAdapter.QuestionFormVH>() {

    data class QuestionDraft(
        var id: Int = 0,
        var content: String = "",
        var optA: String = "",
        var optB: String = "",
        var optC: String = "",
        var optD: String = "",
        var correctIndex: Int = 0
    )

    private val drafts = mutableListOf<QuestionDraft>()

    fun addEmptyQuestion() {
        drafts.add(QuestionDraft())
        notifyItemInserted(drafts.size - 1)
    }

    fun setQuestions(questions: List<QuestionDTO>) {
        drafts.clear()
        for (q in questions) {
            val opts = q.options
            drafts.add(
                QuestionDraft(
                    id = q.id,
                    content = q.content,
                    optA = opts.getOrElse(0) { "" },
                    optB = opts.getOrElse(1) { "" },
                    optC = opts.getOrElse(2) { "" },
                    optD = opts.getOrElse(3) { "" },
                    correctIndex = q.correctIndex ?: 0
                )
            )
        }
        if (drafts.isEmpty()) {
            drafts.add(QuestionDraft())
        }
        notifyDataSetChanged()
    }

    fun buildQuestionList(): List<QuestionDTO>? {
        if (drafts.isEmpty()) return null
        val result = mutableListOf<QuestionDTO>()
        for (d in drafts) {
            if (d.content.trim().isEmpty() ||
                d.optA.trim().isEmpty() ||
                d.optB.trim().isEmpty() ||
                d.optC.trim().isEmpty() ||
                d.optD.trim().isEmpty()
            ) {
                return null
            }
            result.add(
                QuestionDTO(
                    id = d.id,
                    content = d.content.trim(),
                    options = listOf(d.optA.trim(), d.optB.trim(), d.optC.trim(), d.optD.trim()),
                    correctIndex = d.correctIndex
                )
            )
        }
        return result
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

        private var contentWatcher: TextWatcher? = null
        private var optAWatcher: TextWatcher? = null
        private var optBWatcher: TextWatcher? = null
        private var optCWatcher: TextWatcher? = null
        private var optDWatcher: TextWatcher? = null

        fun bind(draft: QuestionDraft, position: Int) {
            binding.tvQuestionIndex.text = "Câu ${position + 1}"
            binding.btnRemoveQuestion.visibility = if (drafts.size > 1) View.VISIBLE else View.GONE
            binding.btnRemoveQuestion.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION && drafts.size > 1) {
                    drafts.removeAt(pos)
                    notifyDataSetChanged()
                }
            }

            contentWatcher?.let { binding.etQContent.removeTextChangedListener(it) }
            optAWatcher?.let { binding.etOptA.removeTextChangedListener(it) }
            optBWatcher?.let { binding.etOptB.removeTextChangedListener(it) }
            optCWatcher?.let { binding.etOptC.removeTextChangedListener(it) }
            optDWatcher?.let { binding.etOptD.removeTextChangedListener(it) }

            binding.etQContent.setText(draft.content)
            binding.etOptA.setText(draft.optA)
            binding.etOptB.setText(draft.optB)
            binding.etOptC.setText(draft.optC)
            binding.etOptD.setText(draft.optD)

            binding.rgCorrect.setOnCheckedChangeListener(null)
            when (draft.correctIndex) {
                0 -> binding.rbA.isChecked = true
                1 -> binding.rbB.isChecked = true
                2 -> binding.rbC.isChecked = true
                3 -> binding.rbD.isChecked = true
            }
            binding.rgCorrect.setOnCheckedChangeListener { _, checkedId ->
                draft.correctIndex = when (checkedId) {
                    R.id.rbB -> 1
                    R.id.rbC -> 2
                    R.id.rbD -> 3
                    else -> 0
                }
            }

            contentWatcher = simpleWatcher { draft.content = it }
            optAWatcher = simpleWatcher { draft.optA = it }
            optBWatcher = simpleWatcher { draft.optB = it }
            optCWatcher = simpleWatcher { draft.optC = it }
            optDWatcher = simpleWatcher { draft.optD = it }

            binding.etQContent.addTextChangedListener(contentWatcher)
            binding.etOptA.addTextChangedListener(optAWatcher)
            binding.etOptB.addTextChangedListener(optBWatcher)
            binding.etOptC.addTextChangedListener(optCWatcher)
            binding.etOptD.addTextChangedListener(optDWatcher)
        }

        private fun simpleWatcher(onChange: (String) -> Unit) = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                onChange(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        }
    }
}
