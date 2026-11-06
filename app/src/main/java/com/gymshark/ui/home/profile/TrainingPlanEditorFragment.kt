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

        activeDay = savedInstanceState?.getInt("studio_day")?.takeIf { it in 1..7 }?.let(DayOfWeek::of)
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
        muscleAtlas.onRegionTapped = { region ->
            toggleType(region.storageName)
            muscleAtlas.hapticTick()
        }
        muscleAtlas.onModelReady = { ready ->
            _binding?.let { current ->
                current.atlasStatus.visibility = if (ready) View.GONE else View.VISIBLE
                if (!ready) current.atlasStatus.setText(R.string.atlas_error)
            }
        }
        atlasFront.setOnClickListener { muscleAtlas.face(0f) }
        atlasBack.setOnClickListener { muscleAtlas.face(180f) }
        atlasCredits.setOnClickListener {
            val credits = requireContext().assets.open("models/ATTRIBUTION.txt")
                .bufferedReader().use { reader -> reader.readText() }
            val text = TextView(requireContext()).apply {
                setPadding(24.dp(), 16.dp(), 24.dp(), 16.dp())
                this.text = "Fit Mit With anatomy atlas · CC BY-SA 4.0\n" +
                    "https://github.com/slfresh/fitmitwith-anatomy-atlas\n\n" + credits +
                    "\nRepaw: geometry unchanged; neutral shading and training-group highlights applied at runtime."
                setTextIsSelectable(true)
                android.text.util.Linkify.addLinks(this, android.text.util.Linkify.WEB_URLS)
                movementMethod = android.text.method.LinkMovementMethod.getInstance()
            }
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.atlas_credits)
                .setView(android.widget.ScrollView(requireContext()).apply { addView(text) })
                .setPositiveButton(android.R.string.ok, null).show()
        }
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
            else -> getString(R.string.studio_summary, assignedTypes.size)
        }
        btnClearDay.isEnabled = assignedTypes.isNotEmpty()
        btnClearDay.alpha = if (assignedTypes.isEmpty()) 0.45f else 1f
        muscleAtlas.highlight(assignedTypes.mapNotNull(MuscleRegion::fromStorageName).toSet())
        renderAssignedTypes(assignedTypes = assignedTypes)
    }

    private fun renderAssignedTypes(assignedTypes: List<String>) = with(binding.assignedTypesContainer) {
        removeAllViews()
        val columns = if (resources.configuration.fontScale > 1.3f ||
            resources.configuration.screenWidthDp < 350) 1 else 2
        val entries: List<String?> = assignedTypes + listOf(null)
        entries.chunked(columns).forEach { types ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            types.forEach { type ->
                val label = type?.let(MuscleRegion::displayNameFor) ?: getString(R.string.studio_add)
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    minimumHeight = 48.dp()
                    setPadding(12.dp(), 12.dp(), 12.dp(), 12.dp())
                    background = ContextCompat.getDrawable(context, R.drawable.repaw_redesign_tonal)
                    foreground = selectableForeground()
                    isClickable = true
                    isFocusable = true
                    contentDescription = if (type == null) label else getString(R.string.studio_remove, label)
                    addView(TextView(context).apply {
                        text = if (type == null) label else "$label  −"
                        textSize = 15f
                        gravity = Gravity.CENTER
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(ContextCompat.getColor(context, R.color.repaw_primary))
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }, LinearLayout.LayoutParams(-1, -2))
                    setOnClickListener {
                        if (type != null) toggleType(type) else {
                            binding.planEditorScroll.smoothScrollTo(0, binding.presetScroller.top +
                                (binding.presetScroller.parent as View).top + binding.editorContent.top)
                            binding.presetScroller.requestFocus()
                        }
                        it.hapticTick()
                    }
                }
                row.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    marginEnd = 4.dp()
                    marginStart = 4.dp()
                })
            }
            if (types.size < columns) row.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
            addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8.dp() })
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
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(
                        ContextCompat.getColor(
                            context,
                            if (selected) R.color.repaw_primary else R.color.repaw_text
                        )
                    )
                    background = ContextCompat.getDrawable(context, R.drawable.repaw_redesign_choice)
                    setPadding(16.dp(), 12.dp(), 16.dp(), 12.dp())
                    minimumHeight = 48.dp()
                    isFocusable = true
                    setOnClickListener {
                        applyPreset(preset)
                        it.hapticTick()
                    }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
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
                    setTextColor(ContextCompat.getColor(context, R.color.repaw_text_secondary))
                    textSize = 14f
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
            background = ContextCompat.getDrawable(context, R.drawable.repaw_redesign_choice)
            isClickable = true
            isFocusable = true
            foreground = selectableForeground()
            setPadding(14.dp(), 12.dp(), 12.dp(), 12.dp())
            minimumHeight = 64.dp()
            contentDescription = region.displayName + if (selected) ", selected. Remove" else ", not selected. Add"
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
                            if (selected) R.color.repaw_text else R.color.repaw_text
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
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(
                        ContextCompat.getColor(
                            context,
                            if (selected) R.color.repaw_primary else R.color.repaw_text_secondary
                        )
                    )
                    background = ContextCompat.getDrawable(context, R.drawable.repaw_redesign_choice)
                    setPadding(12.dp(), 8.dp(), 12.dp(), 8.dp())
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }.also { row ->
            row.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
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
                    PlanSaveState.Idle -> R.color.repaw_text_secondary
                    PlanSaveState.Saving -> R.color.repaw_warning
                    PlanSaveState.Saved -> R.color.repaw_success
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

    override fun onSaveInstanceState(outState: Bundle) {
        activeDay?.let { outState.putInt("studio_day", it.value) }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        binding.muscleAtlas.onRegionTapped = null
        binding.muscleAtlas.onModelReady = null
        binding.daysList.adapter = null
        super.onDestroyView()
    }

    override fun onResume() {
        super.onResume()
        _binding?.muscleAtlas?.onResume()
    }

    override fun onPause() {
        _binding?.muscleAtlas?.onPause()
        super.onPause()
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
