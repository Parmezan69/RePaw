package com.gymshark.ui.home.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.view.ViewCompat
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import android.os.Bundle
import com.gymshark.R
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.gymshark.data.db.entity.ExercisesEntity
import com.gymshark.databinding.ItemExerciseCardBinding
import com.gymshark.databinding.ItemExerciseHeaderBinding

class RecommendedExercisesAdapter(
    private val onExerciseClick: (ExercisesEntity) -> Unit,
    private val onRemoveExercise: (Int) -> Unit,
    private val onMoveExercise: (Int, Int) -> Unit
) : ListAdapter<ExerciseListItem, RecyclerView.ViewHolder>(DIFF) {

    companion object {

        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_EXERCISE = 1
        private const val PAYLOAD_COMPLETED = "payload_completed"

        private val DIFF = object : DiffUtil.ItemCallback<ExerciseListItem>() {

            override fun areItemsTheSame(
                oldItem: ExerciseListItem,
                newItem: ExerciseListItem
            ): Boolean {
                return when {
                    oldItem is ExerciseListItem.Header && newItem is ExerciseListItem.Header ->
                        oldItem.title == newItem.title

                    oldItem is ExerciseListItem.ExerciseRow && newItem is ExerciseListItem.ExerciseRow ->
                        oldItem.exercise.id == newItem.exercise.id

                    else -> false
                }
            }

            override fun areContentsTheSame(
                oldItem: ExerciseListItem,
                newItem: ExerciseListItem
            ): Boolean = oldItem == newItem

            override fun getChangePayload(
                oldItem: ExerciseListItem,
                newItem: ExerciseListItem
            ): Any? = null
        }
    }

    /**
     * Реальная логика "completed": сюда HomeFragment отдаёт set exerciseId из trainsFlow.
     */
    private var completedIds: Set<Int> = emptySet()

    fun setCompletedIds(ids: Set<Int>) {
        if (ids == completedIds) return
        completedIds = ids

        // Обновляем только строки упражнений (без notifyDataSetChanged).
        // Да, это O(n), но n у тебя небольшой, и обновление точечное.
        for (i in 0 until itemCount) {
            if (getItem(i) is ExerciseListItem.ExerciseRow) {
                notifyItemChanged(i, PAYLOAD_COMPLETED)
            }
        }
    }

    fun firstExercisePosition(): Int =
        currentList.indexOfFirst { it is ExerciseListItem.ExerciseRow }

    /**
     * Нужен для drag start/end из ItemTouchHelper.
     */
    fun getExerciseVH(holder: RecyclerView.ViewHolder): ExerciseVH? = holder as? ExerciseVH

    override fun getItemViewType(position: Int): Int =
        when (getItem(position)) {
            is ExerciseListItem.Header -> VIEW_TYPE_HEADER
            is ExerciseListItem.ExerciseRow -> VIEW_TYPE_EXERCISE
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_HEADER -> HeaderVH(ItemExerciseHeaderBinding.inflate(inflater, parent, false))
            else -> ExerciseVH(ItemExerciseCardBinding.inflate(inflater, parent, false), onExerciseClick)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is ExerciseListItem.Header -> (holder as HeaderVH).bind(item)
            is ExerciseListItem.ExerciseRow -> (holder as ExerciseVH).bind(item.exercise, isCompleted(item.exercise))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_COMPLETED) && holder is ExerciseVH) {
            val item = getItem(position) as? ExerciseListItem.ExerciseRow ?: return
            holder.bindCompletedOnly(isCompleted(item.exercise))
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    private fun isCompleted(exercise: ExercisesEntity): Boolean = completedIds.contains(exercise.id)

    private class HeaderVH(
        private val binding: ItemExerciseHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ExerciseListItem.Header) {
            binding.tvHeader.text = item.title
            ViewCompat.setAccessibilityHeading(binding.tvHeader, true)
        }
    }

    inner class ExerciseVH(
        private val binding: ItemExerciseCardBinding,
        private val onExerciseClick: (ExercisesEntity) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var boundExercise: ExercisesEntity? = null

        init {
            // Click
            binding.card.setOnClickListener {
                boundExercise?.let(onExerciseClick)
            }

            ViewCompat.setScreenReaderFocusable(binding.card, true)
            ViewCompat.setAccessibilityDelegate(binding.card, object : AccessibilityDelegateCompat() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    val position = bindingAdapterPosition
                    if (position == RecyclerView.NO_POSITION) return
                    info.addAction(AccessibilityNodeInfoCompat.AccessibilityActionCompat(
                        R.id.home_redesign_remove, host.context.getString(R.string.home_redesign_action_remove)
                    ))
                    if (currentList.take(position).any { it is ExerciseListItem.ExerciseRow }) {
                        info.addAction(AccessibilityNodeInfoCompat.AccessibilityActionCompat(
                            R.id.home_redesign_move_up, host.context.getString(R.string.home_redesign_action_move_up)
                        ))
                    }
                    if (currentList.drop(position + 1).any { it is ExerciseListItem.ExerciseRow }) {
                        info.addAction(AccessibilityNodeInfoCompat.AccessibilityActionCompat(
                            R.id.home_redesign_move_down, host.context.getString(R.string.home_redesign_action_move_down)
                        ))
                    }
                }
                override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
                    val exercise = boundExercise
                    if (exercise != null && bindingAdapterPosition != RecyclerView.NO_POSITION) {
                        when (action) {
                            R.id.home_redesign_remove -> { onRemoveExercise(exercise.id); return true }
                            R.id.home_redesign_move_up -> { onMoveExercise(exercise.id, -1); return true }
                            R.id.home_redesign_move_down -> { onMoveExercise(exercise.id, 1); return true }
                        }
                    }
                    return super.performAccessibilityAction(host, action, args)
                }
            })
        }

        fun bind(exercise: ExercisesEntity, completed: Boolean) = with(binding) {
            boundExercise = exercise

            tvTitle.text = exercise.name
            tvMeta.text = buildMeta(exercise)

            completedBar.isVisible = completed
            tvCompleted.isVisible = completed

            // drag icon baseline
            ivDrag.alpha = 0.5f

            // reset transformations (важно при recycle)
            card.scaleX = 1f
            card.scaleY = 1f
            card.cardElevation = 0f
        }

        fun bindCompletedOnly(completed: Boolean) {
            binding.completedBar.isVisible = completed
            binding.tvCompleted.isVisible = completed
        }

        private fun buildMeta(exercise: ExercisesEntity): String =
            binding.root.context.getString(R.string.home_redesign_exercise_meta, exercise.difficulty)

        fun onDragStart() {
            binding.card.cardElevation = 4 * binding.root.resources.displayMetrics.density
            binding.ivDrag.alpha = 1f
        }

        fun onDragEnd() {
            binding.card.cardElevation = 0f
        }


    }

}
