package com.gymshark.ui.home.training

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.gymshark.R
import com.gymshark.databinding.ItemExerciseBinding
import com.gymshark.ui.home.training.drafts.ExerciseDraft
import com.gymshark.ui.home.training.drafts.SetEntry
import com.gymshark.ui.home.training.drafts.isPerformed

class ExerciseAdapter(
    private val onClick: (ExerciseDraft) -> Unit
) : ListAdapter<ExerciseDraft, ExerciseAdapter.VH>(DIFF) {

    private var activeExerciseId: Long? = null

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ExerciseDraft>() {
            override fun areItemsTheSame(old: ExerciseDraft, new: ExerciseDraft): Boolean =
                old.exerciseId == new.exerciseId

            override fun areContentsTheSame(old: ExerciseDraft, new: ExerciseDraft): Boolean =
                old == new
        }
    }

    inner class VH(private val b: ItemExerciseBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ExerciseDraft, position: Int) = with(b) {
            tvTitle.text = item.title
            tvTarget.text = formatTarget(item.sets)

            root.setOnClickListener { onClick(item) }
            btnNext.setOnClickListener { onClick(item) }

            val state = when {
                isCompleted(item) -> ExerciseState.Completed
                item.exerciseId == activeExerciseId -> ExerciseState.Active
                else -> ExerciseState.Upcoming
            }

            renderState(item, state)

            root.alpha = 1f
            if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return@with
            root.alpha = 0f
            root.scaleX = 0.98f
            root.scaleY = 0.98f
            root.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay((position.coerceAtMost(6) * 35).toLong())
                .setDuration(180L)
                .start()
        }

        private fun renderState(item: ExerciseDraft, state: ExerciseState) = with(b) {
            val context = root.context
            val card = cardExercise
            tvTitle.paintFlags = tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            tvTitle.setTextColor(context.color(R.color.repaw_text))
            tvTarget.setTextColor(context.color(R.color.repaw_text_secondary))
            btnNext.isVisible = state != ExerciseState.Completed
            vAccent.isVisible = state != ExerciseState.Upcoming
            llCompletedChips.removeAllViews()
            llSetRows.removeAllViews()
            llCompletedChips.isVisible = false
            llSetRows.isVisible = false

            when (state) {
                ExerciseState.Completed -> {
                    card.styleCard(
                        background = R.color.repaw_surface,
                        stroke = R.color.repaw_success,
                        strokeWidth = 1
                    )
                    vAccent.setBackgroundColor(context.color(R.color.repaw_success))
                    tvTitle.paintFlags = tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                    tvTitle.setTextColor(context.color(R.color.repaw_text_secondary))
                    tvTarget.text = formatCompletedSummary(item.sets)
                    tvTarget.setTextColor(context.color(R.color.repaw_success))
                    renderCompletedChips(item.sets)
                }

                ExerciseState.Active -> {
                    card.styleCard(
                        background = R.color.repaw_primary_container,
                        stroke = R.color.repaw_primary,
                        strokeWidth = 1
                    )
                    vAccent.setBackgroundColor(context.color(R.color.repaw_primary))
                    tvTitle.setTextColor(context.color(R.color.repaw_primary))
                    renderSetRows(item)
                }

                ExerciseState.Upcoming -> {
                    card.styleCard(
                        background = R.color.repaw_surface,
                        stroke = R.color.repaw_outline,
                        strokeWidth = 1
                    )
                }
            }
        }

        private fun renderCompletedChips(sets: List<SetEntry>) = with(b.llCompletedChips) {
            isVisible = true
            sets.filter { it.isPerformed() }.forEachIndexed { index, set ->
                addView(TextView(context).apply {
                    text = formatSetChip(set)
                    setTextColor(context.color(R.color.repaw_text_secondary))
                    textSize = 14f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    gravity = android.view.Gravity.CENTER
                    background = ContextCompat.getDrawable(context, R.drawable.repaw_redesign_step)
                    setPadding(12.dp, 8.dp, 12.dp, 8.dp)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        if (index > 0) topMargin = 6.dp
                    }
                })
            }
            isVisible = childCount > 0
        }

        private fun renderSetRows(item: ExerciseDraft) = with(b.llSetRows) {
            isVisible = true
            val activeSetIndex = item.sets.indexOfFirst { !it.isPerformed() }.let { if (it == -1) 0 else it }
            item.sets.forEachIndexed { index, set ->
                addView(createSetRow(item, set, index, index == activeSetIndex))
            }
        }

        private fun createSetRow(
            item: ExerciseDraft,
            set: SetEntry,
            index: Int,
            active: Boolean
        ): LinearLayout {
            val context = b.root.context
            return LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                background = ContextCompat.getDrawable(
                    context,
                    if (active) R.drawable.repaw_redesign_step_complete else R.drawable.repaw_redesign_step
                )
                setPadding(8.dp, 6.dp, 8.dp, 6.dp)
                minimumHeight = 56.dp
                isFocusable = true
                contentDescription = "Set " + (index + 1) + ", " + formatSetChip(set) + ". Edit set"
                setOnClickListener { onClick(item) }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = 6.dp
                }

                addView(TextView(context).apply {
                    text = (index + 1).toString()
                    setTextColor(context.color(R.color.repaw_text_secondary))
                    textSize = 16f
                    gravity = android.view.Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(32.dp, LinearLayout.LayoutParams.WRAP_CONTENT)
                })

                addView(valueCell(formatWeightValue(set), "KG"))
                addView(valueCell(set.reps?.toString() ?: "-", "REPS"))
            }
        }

        private fun valueCell(value: String, label: String): LinearLayout {
            val context = b.root.context
            return LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER
                background = ContextCompat.getDrawable(context, R.drawable.repaw_redesign_panel)
                setPadding(4.dp, 2.dp, 4.dp, 2.dp)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = 6.dp
                }

                addView(TextView(context).apply {
                    text = label
                    setTextColor(context.color(R.color.repaw_primary))
                    textSize = 12f
                    gravity = android.view.Gravity.CENTER
                })
                addView(TextView(context).apply {
                    text = value
                    setTextColor(context.color(R.color.repaw_text))
                    textSize = 16f
                    gravity = android.view.Gravity.CENTER
                })
            }
        }
    }

    override fun onCreateViewHolder(p: ViewGroup, vt: Int) =
        VH(ItemExerciseBinding.inflate(LayoutInflater.from(p.context), p, false))

    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos), pos)

    fun submitExercises(exercises: List<ExerciseDraft>) {
        val newActiveId = exercises.firstOrNull { ex -> ex.sets.any { !it.isPerformed() } }?.exerciseId
        val activeChanged = newActiveId != activeExerciseId
        activeExerciseId = newActiveId
        submitList(exercises) {
            if (activeChanged) notifyDataSetChanged()
        }
    }

    private fun formatTarget(sets: List<SetEntry>): String {
        if (sets.isEmpty()) return "Ready to track"
        val reps = sets.mapNotNull { it.reps }.filter { it > 0 }
        val setLabel = if (sets.size == 1) "Set" else "Sets"
        val repText = when {
            reps.isEmpty() -> "reps open"
            reps.minOrNull() == reps.maxOrNull() -> "${reps.first()} reps"
            else -> "${reps.minOrNull()}-${reps.maxOrNull()} reps"
        }
        return "Target: ${sets.size} $setLabel - $repText"
    }

    private fun formatCompletedSummary(sets: List<SetEntry>): String {
        val done = sets.count { it.isPerformed() }
        return "$done Sets completed"
    }

    private fun formatSetChip(set: SetEntry): String {
        val reps = set.reps?.toString() ?: "-"
        val weight = set.weight ?: return "$reps reps"
        val weightText = if (weight % 1f == 0f) weight.toInt().toString() else "%.1f".format(weight)
        return "${weightText}kg x $reps"
    }

    private fun formatWeightValue(set: SetEntry): String {
        val weight = set.weight ?: return "-"
        return if (weight % 1f == 0f) weight.toInt().toString() else "%.1f".format(weight)
    }

    private fun isCompleted(item: ExerciseDraft): Boolean =
        item.sets.isNotEmpty() && item.sets.all { it.isPerformed() }

    private fun MaterialCardView.styleCard(background: Int, stroke: Int, strokeWidth: Int) {
        val context = context
        setCardBackgroundColor(context.color(background))
        strokeColor = context.color(stroke)
        this.strokeWidth = strokeWidth.dp
    }

    private fun android.content.Context.color(resId: Int): Int =
        ContextCompat.getColor(this, resId)

    private val Int.dp: Int
        get() = (this * android.content.res.Resources.getSystem().displayMetrics.density).toInt()

    private enum class ExerciseState {
        Completed,
        Active,
        Upcoming
    }
}
