package com.gymshark.ui.home.profile

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.gymshark.R
import com.gymshark.databinding.ItemPlanDayChipBinding
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

data class PlanDayChip(
    val day: DayOfWeek,
    val selected: Boolean,
    val assignedCount: Int
)

class PlanDayAdapter(
    private val onDayClick: (DayOfWeek) -> Unit
) : ListAdapter<PlanDayChip, PlanDayAdapter.DayVH>(Diff()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayVH =
        DayVH(ItemPlanDayChipBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: DayVH, position: Int) {
        holder.bind(getItem(position))
    }

    inner class DayVH(private val b: ItemPlanDayChipBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: PlanDayChip) = with(b) {
            val locale = Locale.getDefault()
            val context = root.context
            val isFilled = item.assignedCount > 0
            tvDayName.text = item.day.getDisplayName(TextStyle.SHORT, locale).uppercase(locale)
            tvCount.text = when (item.assignedCount) {
                0 -> "Empty"
                1 -> "1 focus"
                else -> "${item.assignedCount} focuses"
            }
            root.isSelected = item.selected
            androidx.core.view.ViewCompat.setStateDescription(root, if (item.selected) "Selected" else "Not selected")
            root.contentDescription = item.day.getDisplayName(TextStyle.FULL, locale) + ", " + tvCount.text
            tvDayName.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (item.selected) R.color.repaw_primary else R.color.repaw_text
                )
            )
            tvCount.setTextColor(
                ContextCompat.getColor(
                    context,
                    when {
                        item.selected -> R.color.repaw_primary
                        isFilled -> R.color.repaw_success
                        else -> R.color.repaw_text_secondary
                    }
                )
            )
            statusDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(
                    ContextCompat.getColor(
                        context,
                        when {
                            item.selected -> R.color.repaw_primary
                            isFilled -> R.color.repaw_success
                            else -> R.color.repaw_outline
                        }
                    )
                )
            }
            root.setOnClickListener { onDayClick(item.day) }
        }
    }

    class Diff : DiffUtil.ItemCallback<PlanDayChip>() {
        override fun areItemsTheSame(a: PlanDayChip, b: PlanDayChip): Boolean = a.day == b.day
        override fun areContentsTheSame(a: PlanDayChip, b: PlanDayChip): Boolean = a == b
    }
}
