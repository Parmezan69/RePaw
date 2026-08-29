package com.gymshark.ui.home.profile

import android.content.SharedPreferences
import android.os.Bundle
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.util.TypedValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.gymshark.R
import com.gymshark.databinding.FragmentTrainingPlanEditorBinding
import com.gymshark.domain.models.DaySlot
import com.gymshark.domain.models.MuscleRegion
import com.gymshark.ui.home.HomeActivity
import com.gymshark.ui.home.onboarding.FirstUserTourStep
import com.gymshark.ui.home.onboarding.FirstUserTourStore
import com.gymshark.utils.BaseFragment
import com.gymshark.utils.view.hapticTick
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

class TrainingPlanEditorFragment :
    BaseFragment<FragmentTrainingPlanEditorBinding>(FragmentTrainingPlanEditorBinding::inflate) {

    private val planVm: TrainingSetsViewModel by activityViewModel()
    private val appPrefs: SharedPreferences by inject()
    private val firstUserTour by lazy { FirstUserTourStore(appPrefs) }
    private val locale: Locale get() = Locale.getDefault()
    private lateinit var daysAdapter: PlanDayAdapter
    private var currentDays: List<DayOfWeek> = emptyList()
    private var currentSlots: List<DaySlot> = emptyList()
    private var activeDay: DayOfWeek? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupLists()
        setupActions()
        observeState()
        planVm.resetDraft()
    }

    private fun setupLists() = with(binding) {
        daysAdapter = PlanDayAdapter { day ->
            activeDay = day
            renderEditor()
        }
        daysList.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        daysList.adapter = daysAdapter
    }

    private fun setupActions() = with(binding) {
        btnBack.setOnClickListener {
            planVm.commitChanges()
            findNavController().navigateUp()
        }
        btnChooseDays.setOnClickListener { openTrainingDaysSettings() }
        btnClearDay.setOnClickListener {
            activeSlot()?.let { slot -> planVm.clearSlot(slot.id) }
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    planVm.baseDays.collectLatest { days ->
                        currentDays = days
                        if (activeDay !in days) {
                            activeDay = days.firstOrNull()
                        }
                        renderMode()
                        renderEditor()
                        planVm.syncWithBase()
                        maybeShowFirstUserTour()
                    }
                }

                launch {
                    planVm.displayedSlots.collectLatest { slots ->
                        currentSlots = slots
                        if (activeDay == null) {
                            activeDay = slots.firstOrNull()?.day
                        }
                        renderEditor()
                        maybeShowFirstUserTour()
                    }
                }
                launch {
                    planVm.saveState.collectLatest { state ->
                        renderSaveState(state)
                    }
                }
            }
        }
    }

    private fun toggleType(type: String) {
        val slot = activeSlot() ?: return
        val canonicalType = type.canonicalMuscleType()
        val currentTypes = slot.types
            .filter { it.isNotBlank() }
            .map { it.canonicalMuscleType() }
            .distinct()
        val updated = if (canonicalType in currentTypes) {
            currentTypes.filterNot { it == canonicalType }
        } else {
            currentTypes + canonicalType
        }
        planVm.setSlotTypes(slot.id, updated)
    }

    private fun applyPreset(preset: MusclePreset) {
        val slot = activeSlot() ?: return
        val presetTypes = preset.regions.map { it.storageName }
        val currentTypes = slot.types
            .filter { it.isNotBlank() }
            .map { it.canonicalMuscleType() }
            .distinct()
        val updated = if (presetTypes.all { it in currentTypes }) {
            currentTypes.filterNot { it in presetTypes }
        } else {
            (currentTypes + presetTypes).distinct()
        }
        planVm.setSlotTypes(slot.id, updated)
    }

    private fun renderMode() = with(binding) {
        val hasDays = currentDays.isNotEmpty()
        emptyState.visibility = if (hasDays) View.GONE else View.VISIBLE
        editorContent.visibility = if (hasDays) View.VISIBLE else View.GONE
    }

    private fun renderEditor() {
        renderDays()
        renderActiveDay()
        renderMuscles()
    }

    private fun renderDays() {
        daysAdapter.submitList(
            currentDays.map { day ->
                val slot = currentSlots.firstOrNull { it.day == day }
                PlanDayChip(
                    day = day,
                    selected = day == activeDay,
                    assignedCount = slot?.types.orEmpty().count { it.isNotBlank() }
                )
            }
        )
    }

    private fun renderActiveDay() = with(binding) {
        val day = activeDay
        val slot = activeSlot()
        val assignedTypes = slot?.types.orEmpty().filter { it.isNotBlank() }.distinct()

        tvActiveDay.text = day?.getDisplayName(TextStyle.FULL, locale) ?: "Training day"
        tvActiveSummary.text = when (assignedTypes.size) {
            0 -> "No focus selected"
            1 -> MuscleRegion.displayNameFor(assignedTypes.first())
            else -> assignedTypes.joinToString { MuscleRegion.displayNameFor(it) }
        }
        btnClearDay.alpha = if (assignedTypes.isEmpty()) 0.45f else 1f
        renderAssignedTypes(assignedTypes = assignedTypes)
    }

    private fun renderAssignedTypes(assignedTypes: List<String>) {
        renderTypeChips(
            container = binding.assignedTypesContainer,
            types = assignedTypes,
            emptyText = "Choose muscle groups below."
        )
    }

    private fun renderTypeChips(
        container: LinearLayout,
        types: List<String>,
        emptyText: String
    ) = with(container) {
        removeAllViews()

        if (types.isEmpty()) {
            addView(
                TextView(requireContext()).apply {
                    text = emptyText
                    setTextColor(ContextCompat.getColor(context, R.color.textSecondary))
                    textSize = 13f
                    gravity = android.view.Gravity.CENTER_VERTICAL
                },
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            return
        }

        types.forEach { type ->
            addView(
                TextView(requireContext()).apply {
                    text = "${MuscleRegion.displayNameFor(type)}  x"
                    setTextColor(ContextCompat.getColor(context, R.color.textPrimary))
                    textSize = 12f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    gravity = android.view.Gravity.CENTER
                    background = ContextCompat.getDrawable(context, R.drawable.bg_slot_muscle_chip)
                    setPadding(12.dp(), 0, 12.dp(), 0)
                    setOnClickListener { toggleType(type) }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    34.dp()
                ).apply {
                    marginEnd = 8.dp()
                }
            )
        }
    }

    private fun renderMuscles() {
        val selectedTypes = activeSlot()?.types.orEmpty().mappedMuscleStorageNames().toSet()
        renderPresets(selectedTypes)
        renderMuscleGroups(selectedTypes)
    }

    private fun renderPresets(selectedTypes: Set<String>) = with(binding.presetContainer) {
        removeAllViews()
        musclePresets.forEach { preset ->
            val presetTypes = preset.regions.map { it.storageName }
            val selected = presetTypes.all { it in selectedTypes }
            addView(
                TextView(requireContext()).apply {
                    text = preset.title
                    isSelected = selected
                    gravity = Gravity.CENTER
                    textSize = 12f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(
                        ContextCompat.getColor(
                            context,
                            if (selected) R.color.trainingAction else R.color.textPrimary
                        )
                    )
                    background = ContextCompat.getDrawable(context, R.drawable.bg_muscle_focus_preset)
                    setPadding(16.dp(), 0, 16.dp(), 0)
                    setOnClickListener {
                        applyPreset(preset)
                        it.hapticTick()
                    }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    36.dp()
                ).apply {
                    marginEnd = 8.dp()
                }
            )
        }
    }

    private fun renderMuscleGroups(selectedTypes: Set<String>) = with(binding.muscleGroupsContainer) {
        removeAllViews()
        muscleGroups.forEachIndexed { index, group ->
            addView(
                TextView(requireContext()).apply {
                    text = group.title
                    setTextColor(ContextCompat.getColor(context, R.color.textSecondary))
                    textSize = 11f
                    letterSpacing = 0.08f
                    setTypeface(typeface, Typeface.BOLD)
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = if (index == 0) 0 else 12.dp()
                    bottomMargin = 6.dp()
                }
            )

            group.regions.forEach { region ->
                addView(createMuscleRow(region, region.storageName in selectedTypes))
            }
        }
    }

    private fun createMuscleRow(region: MuscleRegion, selected: Boolean): View {
        val context = requireContext()
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isSelected = selected
            background = ContextCompat.getDrawable(context, R.drawable.bg_muscle_focus_row)
            isClickable = true
            isFocusable = true
            foreground = selectableForeground()
            setPadding(14.dp(), 0, 12.dp(), 0)
            setOnClickListener {
                toggleType(region.storageName)
                it.hapticTick()
            }

            addView(
                TextView(context).apply {
                    text = region.displayName
                    textSize = 15f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(
                        ContextCompat.getColor(
                            context,
                            if (selected) R.color.textPrimary else R.color.textPrimary
                        )
                    )
                    gravity = Gravity.CENTER_VERTICAL
                },
                LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    1f
                )
            )

            addView(
                TextView(context).apply {
                    text = if (selected) "Selected" else "Add"
                    isSelected = selected
                    gravity = Gravity.CENTER
                    textSize = 11f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(
                        ContextCompat.getColor(
                            context,
                            if (selected) R.color.trainingOnAction else R.color.textSecondary
                        )
                    )
                    background = ContextCompat.getDrawable(context, R.drawable.bg_muscle_focus_state)
                },
                LinearLayout.LayoutParams(
                    76.dp(),
                    28.dp()
                )
            )
        }.also { row ->
            row.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                54.dp()
            ).apply {
                bottomMargin = 7.dp()
            }
        }
    }

    private fun renderSaveState(state: PlanSaveState) = with(binding.tvSaveState) {
        text = when (state) {
            PlanSaveState.Idle -> "Ready"
            PlanSaveState.Saving -> "Saving..."
            PlanSaveState.Saved -> "Saved"
        }
        setTextColor(
            ContextCompat.getColor(
                requireContext(),
                when (state) {
                    PlanSaveState.Idle -> R.color.textSecondary
                    PlanSaveState.Saving -> R.color.trainingWarmup
                    PlanSaveState.Saved -> R.color.trainingStatus
                }
            )
        )
    }

    private fun activeSlot(): DaySlot? =
        currentSlots.firstOrNull { it.day == activeDay }

    private fun openTrainingDaysSettings() {
        val options = NavOptions.Builder()
            .setPopUpTo(R.id.profileSettingsFragment, true)
            .build()
        findNavController().navigate(
            R.id.profileSettingsFragment,
            Bundle().apply {
                putString(
                    ProfileSettingsFragment.ARG_INITIAL_SECTION,
                    ProfileSettingsFragment.SECTION_DAYS
                )
            },
            options
        )
    }

    private fun maybeShowFirstUserTour() {
        val hasDays = currentDays.isNotEmpty()
        val hasMuscleGroups = currentSlots.any { it.types.isNotEmpty() }
        firstUserTour.normalizeForState(hasDays, hasMuscleGroups)
        if (!firstUserTour.shouldRun(hasDays, hasMuscleGroups)) {
            (activity as? HomeActivity)?.hideCoachMarkTour()
            return
        }

        binding.root.post {
            if (_binding == null) return@post
            renderPlanTourStep(firstUserTour.currentStep())
        }
    }

    private fun renderPlanTourStep(step: FirstUserTourStep) {
        val homeActivity = activity as? HomeActivity ?: return
        val target = when (step) {
            FirstUserTourStep.PlanDaysList -> binding.daysList
            FirstUserTourStep.PlanPresets -> binding.presetScroller
            FirstUserTourStep.PlanMuscles -> binding.muscleGroupsContainer
            else -> return
        }

        homeActivity.showCoachMarkTourStep(
            target = target,
            step = step,
            previousEnabled = step.index > 0,
            onPrevious = {
                firstUserTour.previous()
                routeForCurrentTourStep()
            },
            onNext = {
                when (step) {
                    FirstUserTourStep.PlanPresets -> {
                        firstUserTour.next()
                        maybeShowFirstUserTour()
                    }
                    FirstUserTourStep.PlanMuscles -> {
                        ensureDefaultMuscleFocus()
                        planVm.commitChanges()
                        firstUserTour.next()
                        routeForCurrentTourStep()
                    }
                    else -> {
                        firstUserTour.next()
                        maybeShowFirstUserTour()
                    }
                }
            },
            onSkip = {
                firstUserTour.complete()
                homeActivity.hideCoachMarkTour()
            }
        )
    }

    private fun ensureDefaultMuscleFocus() {
        val slot = activeSlot() ?: return
        if (slot.types.isNotEmpty()) return
        applyPreset(musclePresets.first())
    }

    private fun routeForCurrentTourStep() {
        when (firstUserTour.currentStep()) {
            FirstUserTourStep.ProfileSplitCard -> findNavController().navigateUp()
            FirstUserTourStep.HomeCalendar -> findNavController().navigate(R.id.navHome)
            else -> maybeShowFirstUserTour()
        }
    }

    override fun onDestroyView() {
        binding.daysList.adapter = null
        super.onDestroyView()
    }

    private fun Int.dp(): Int =
        (this * resources.displayMetrics.density).toInt()

    private fun selectableForeground() =
        TypedValue().let { value ->
            requireContext().theme.resolveAttribute(android.R.attr.selectableItemBackground, value, true)
            ContextCompat.getDrawable(requireContext(), value.resourceId)
        }

    private fun List<String>.mappedMuscleStorageNames(): List<String> =
        mapNotNull { MuscleRegion.fromStorageName(it)?.storageName }.distinct()

    private fun String.canonicalMuscleType(): String =
        MuscleRegion.fromStorageName(this)?.storageName ?: this

    private data class MuscleGroupSection(
        val title: String,
        val regions: List<MuscleRegion>
    )

    private data class MusclePreset(
        val title: String,
        val regions: List<MuscleRegion>
    )

    private companion object {
        val muscleGroups = listOf(
            MuscleGroupSection(
                title = "UPPER BODY",
                regions = listOf(MuscleRegion.CHEST, MuscleRegion.BACK, MuscleRegion.SHOULDERS)
            ),
            MuscleGroupSection(
                title = "ARMS",
                regions = listOf(MuscleRegion.BICEPS, MuscleRegion.TRICEPS, MuscleRegion.FOREARMS)
            ),
            MuscleGroupSection(
                title = "CORE",
                regions = listOf(MuscleRegion.ABS, MuscleRegion.OBLIQUES)
            ),
            MuscleGroupSection(
                title = "LOWER BODY",
                regions = listOf(
                    MuscleRegion.GLUTES,
                    MuscleRegion.QUADS,
                    MuscleRegion.HAMSTRINGS,
                    MuscleRegion.CALVES
                )
            )
        )

        val musclePresets = listOf(
            MusclePreset(
                title = "Push",
                regions = listOf(MuscleRegion.CHEST, MuscleRegion.SHOULDERS, MuscleRegion.TRICEPS)
            ),
            MusclePreset(
                title = "Pull",
                regions = listOf(MuscleRegion.BACK, MuscleRegion.BICEPS, MuscleRegion.FOREARMS)
            ),
            MusclePreset(
                title = "Legs",
                regions = listOf(
                    MuscleRegion.GLUTES,
                    MuscleRegion.QUADS,
                    MuscleRegion.HAMSTRINGS,
                    MuscleRegion.CALVES
                )
            ),
            MusclePreset(
                title = "Upper",
                regions = listOf(
                    MuscleRegion.CHEST,
                    MuscleRegion.BACK,
                    MuscleRegion.SHOULDERS,
                    MuscleRegion.BICEPS,
                    MuscleRegion.TRICEPS
                )
            ),
            MusclePreset(
                title = "Core",
                regions = listOf(MuscleRegion.ABS, MuscleRegion.OBLIQUES)
            )
        )
    }

}
