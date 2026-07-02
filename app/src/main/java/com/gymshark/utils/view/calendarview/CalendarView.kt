package com.gymshark.utils.view.calendarview

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import com.gymshark.R
import com.gymshark.databinding.ViewCalendarBinding
import com.gymshark.domain.models.DaySlot
import com.gymshark.domain.models.Train
import com.gymshark.domain.models.TrainingCalendarDay
import com.gymshark.utils.view.calendarview.adapter.DaysAdapter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

class CalendarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val binding = ViewCalendarBinding.inflate(LayoutInflater.from(context), this)

    private var trainingSlots: List<DaySlot> = emptyList()
    private var trains: List<Train> = emptyList()
    private var plannedDays: Set<DayOfWeek> = emptySet()
    private var selectedDate: LocalDate? = null
    private var visibleWeekStart: LocalDate = weekStartFor(LocalDate.now())

    private var isWeekAnimating = false
    private var lastAutoSelectKey: String? = null
    private var pendingAutoSelectToday = false
    private var pendingWeekRefresh = false

    private val adapter = DaysAdapter(
        typesProvider = ::typesForDate,
        hasWorkoutProvider = ::hasScheduledWorkout,
        onClick = { day, types ->
            handleDayClick(day, types)
        },
        onTrainingDropped = { sourceDate, targetDate ->
            onTrainingDropped?.invoke(sourceDate, targetDate)
        }
    )

    var onDayClick: ((LocalDate, Train?, List<String>) -> Unit)? = null
    var onTrainingDropped: ((sourceDate: LocalDate, targetDate: LocalDate) -> Unit)? = null

    private fun handleDayClick(day: TrainingCalendarDay, types: List<String>) {
        selectedDate = day.date
        adapter.updateSelectedDate(day.date)
        onDayClick?.invoke(day.date, day.train, types)
    }

    init {
        orientation = VERTICAL

        binding.daysRecycler.layoutManager =
            LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        binding.daysRecycler.adapter = adapter
        binding.daysRecycler.itemAnimator = null
        binding.daysRecycler.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) {
                updateDayTileMetrics()
            }
        }

        binding.arrowLeft.setOnClickListener {
            if (isWeekAnimating) return@setOnClickListener
            animateArrow(binding.arrowLeft)
            visibleWeekStart = visibleWeekStart.minusWeeks(1)
            lastAutoSelectKey = null
            updateWeek()
        }

        binding.arrowRight.setOnClickListener {
            if (isWeekAnimating) return@setOnClickListener
            animateArrow(binding.arrowRight)
            visibleWeekStart = visibleWeekStart.plusWeeks(1)
            lastAutoSelectKey = null
            updateWeek()
        }

        updateWeek()
        binding.daysRecycler.post { updateDayTileMetrics() }
    }

    fun setTrains(list: List<Train>) {
        if (trains == list) return
        trains = list
        requestAutoSelectToday()
        requestWeekRefresh()
    }

    fun setTrainingDays(days: Set<DayOfWeek>) {
        if (plannedDays == days) return
        plannedDays = days
        adapter.updatePlannedDays(days)
        requestAutoSelectToday()
        requestWeekRefresh()
    }

    fun setTrainingSlots(slots: List<DaySlot>) {
        if (trainingSlots == slots) return
        trainingSlots = slots
        adapter.refreshStyles()
        requestAutoSelectToday()
        requestWeekRefresh()
    }

    private fun requestAutoSelectToday() {
        pendingAutoSelectToday = true
    }

    private fun requestWeekRefresh() {
        if (pendingWeekRefresh) return
        pendingWeekRefresh = true

        post {
            pendingWeekRefresh = false
            updateWeek()
        }
    }

    private fun updateWeek() {
        val locale = Locale.getDefault()
        val visibleWeekEnd = visibleWeekStart.plusDays(WEEK_DAYS - 1L)
        binding.monthText.text = formatWeekRange(visibleWeekStart, visibleWeekEnd, locale)
        binding.yearText.text = if (visibleWeekStart.year == visibleWeekEnd.year) {
            visibleWeekStart.year.toString()
        } else {
            "${visibleWeekStart.year}/${visibleWeekEnd.year}"
        }

        val days = buildWeekDays()
        adapter.updateNextWorkoutDate(computeNextWorkoutDate())
        updateDayTileMetrics()

        isWeekAnimating = true

        binding.daysRecycler.animate().cancel()
        binding.daysRecycler.alpha = 0f

        adapter.submitList(days) {
            binding.daysRecycler.post {
                val layoutManager = binding.daysRecycler.layoutManager as LinearLayoutManager
                layoutManager.scrollToPositionWithOffset(0, 0)

                binding.daysRecycler.animate().cancel()
                binding.daysRecycler.alpha = 1f
                isWeekAnimating = false
                maybeAutoSelectToday()
            }
        }
    }

    private fun updateDayTileMetrics() {
        val availableWidth = binding.daysRecycler.width -
            binding.daysRecycler.paddingStart -
            binding.daysRecycler.paddingEnd

        if (availableWidth <= 0) return

        val gap = resources.getDimensionPixelSize(R.dimen.calendar_day_gap)
        val tileWidth = (availableWidth - gap * (WEEK_DAYS - 1)) / WEEK_DAYS
        adapter.updateTileMetrics(tileWidth.coerceAtLeast(1), gap)
    }

    private fun animateArrow(view: android.view.View) {
        view.setBackgroundResource(R.drawable.bg_calendar_arrow_button_active)
        view.animate()
            .scaleX(0.92f)
            .scaleY(0.92f)
            .setDuration(90L)
            .withEndAction {
                view.setBackgroundResource(R.drawable.bg_calendar_arrow_button)
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(110L)
                    .start()
            }
            .start()
    }

    private fun buildWeekDays(): List<TrainingCalendarDay> {
        return List(WEEK_DAYS) { index ->
            val date = visibleWeekStart.plusDays(index.toLong())
            val train = trains.firstOrNull { it.localDate == date }
            TrainingCalendarDay(date = date, train = train)
        }
    }

    private fun maybeAutoSelectToday() {
        if (!pendingAutoSelectToday) return

        val today = LocalDate.now()

        if (today.isBefore(visibleWeekStart) || today.isAfter(visibleWeekStart.plusDays(WEEK_DAYS - 1L))) {
            pendingAutoSelectToday = false
            return
        }

        val types = typesForDate(today)

        val key = buildString {
            append(today)
            append("|")
            append(types.joinToString(","))
            append("|slots=")
            append(trainingSlots.size)
            append("|planned=")
            append(plannedDays.size)
            append("|trains=")
            append(trains.size)
        }

        if (lastAutoSelectKey == key) {
            pendingAutoSelectToday = false
            return
        }

        lastAutoSelectKey = key
        pendingAutoSelectToday = false

        animateTodayCell(today) {
            onDayClick?.invoke(today, trains.firstOrNull { it.localDate == today }, types)
        }
    }

    private fun animateTodayCell(today: LocalDate, onEnd: (() -> Unit)? = null) {
        val position = ChronoUnit.DAYS.between(visibleWeekStart, today).toInt()
        if (position !in 0 until WEEK_DAYS) {
            onEnd?.invoke()
            return
        }

        binding.daysRecycler.post {
            if (isWeekAnimating) return@post

            val viewHolder =
                binding.daysRecycler.findViewHolderForAdapterPosition(position) ?: run {
                    onEnd?.invoke()
                    return@post
                }

            val itemView = viewHolder.itemView
            itemView.animate().cancel()
            itemView.clearAnimation()
            itemView.scaleX = 1f
            itemView.scaleY = 1f

            itemView.animate()
                .scaleX(1.04f)
                .scaleY(1.04f)
                .setDuration(120L)
                .withEndAction {
                    itemView.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(120L)
                        .withEndAction {
                            selectedDate = today
                            adapter.updateSelectedDate(today)
                            onEnd?.invoke()
                        }
                        .start()
                }
                .start()
        }
    }

    private fun hasScheduledWorkout(date: LocalDate): Boolean {
        if (!plannedDays.contains(date.dayOfWeek)) return false
        return scheduledTypesForDate(date).isNotEmpty()
    }

    private fun typesForDate(date: LocalDate): List<String> {
        if (!plannedDays.contains(date.dayOfWeek)) return emptyList()

        val today = LocalDate.now()
        val firstPlannedDate = today.with(TemporalAdjusters.nextOrSame(date.dayOfWeek))

        if (date.isBefore(firstPlannedDate)) return emptyList()

        return scheduledTypesForDate(date)
    }

    private fun scheduledTypesForDate(date: LocalDate): List<String> {
        val dayOfWeek = date.dayOfWeek

        val slotsForDay = trainingSlots
            .filter { it.day == dayOfWeek }
            .sortedBy { it.id }

        if (slotsForDay.isEmpty()) return emptyList()

        val today = LocalDate.now()
        val firstPlannedDate = today.with(TemporalAdjusters.nextOrSame(dayOfWeek))

        val weeksBetween = ChronoUnit.WEEKS.between(firstPlannedDate, date)
        val index = Math.floorMod(weeksBetween.toInt(), slotsForDay.size)

        return slotsForDay[index].types
    }

    private fun computeNextWorkoutDate(): LocalDate? {
        return (1..NEXT_WORKOUT_LOOKAHEAD_DAYS)
            .asSequence()
            .map { LocalDate.now().plusDays(it.toLong()) }
            .firstOrNull { typesForDate(it).isNotEmpty() }
    }

    private fun formatWeekRange(
        start: LocalDate,
        end: LocalDate,
        locale: Locale
    ): String {
        val startMonth = start.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
            .replaceFirstChar { it.titlecase(locale) }
        val endMonth = end.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
            .replaceFirstChar { it.titlecase(locale) }

        return if (start.month == end.month) {
            "$startMonth ${start.dayOfMonth}-${end.dayOfMonth}"
        } else {
            "$startMonth ${start.dayOfMonth}-$endMonth ${end.dayOfMonth}"
        }
    }

    private companion object {
        const val WEEK_DAYS = 7
        const val NEXT_WORKOUT_LOOKAHEAD_DAYS = 56

        fun weekStartFor(date: LocalDate): LocalDate {
            return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
    }
}
