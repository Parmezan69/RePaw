package com.gymshark.ui.home.profile

import android.os.Bundle
import android.content.SharedPreferences
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.gymshark.R
import com.gymshark.databinding.FragmentProfileSettingsBinding
import com.gymshark.ui.home.HomeActivity
import com.gymshark.ui.home.onboarding.FirstUserTourStep
import com.gymshark.ui.home.onboarding.FirstUserTourStore
import com.gymshark.utils.BaseFragment
import com.gymshark.utils.view.hapticConfirm
import com.gymshark.utils.view.hapticTick
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import java.time.DayOfWeek
import java.util.Locale
import com.gymshark.ui.home.profile.weight.WeightValue
import com.gymshark.ui.home.profile.weight.WeightHoldController
import androidx.core.view.isVisible
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class ProfileSettingsFragment :
    BaseFragment<FragmentProfileSettingsBinding>(FragmentProfileSettingsBinding::inflate) {

    private val vm: ProfileViewModel by activityViewModel()
    private val appPrefs: SharedPreferences by inject()
    private val firstUserTour by lazy { FirstUserTourStore(appPrefs) }
    private val locale: Locale get() = Locale.getDefault()

    private var targetSection = SECTION_PERSONAL
    private var activeSection = SECTION_PERSONAL
    private var bindingState = false
    private var personalDirty = false
    private var daysDirty = false
    private var weightDirty = false
    private var isMale = true
    private val selectedDays = mutableSetOf<DayOfWeek>()
    private var currentWeightTenths = WeightValue.DEFAULT
    private var savedWeightTenths: Int? = null
    private var weightInputOpen = false
    private val weightHolds = mutableListOf<WeightHoldController>()
    private var daysConfirmation: androidx.appcompat.app.AlertDialog? = null
    private var updatingWeightInput = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        targetSection = savedInstanceState?.getString("redesign_active_section") ?: arguments?.getString(ARG_INITIAL_SECTION) ?: SECTION_PERSONAL
        currentWeightTenths = savedInstanceState?.getInt("weight_draft_tenths", WeightValue.DEFAULT) ?: WeightValue.DEFAULT
        weightDirty = savedInstanceState?.getBoolean("weight_draft_dirty") ?: false
        weightInputOpen = savedInstanceState?.getBoolean("weight_input_open") ?: false
        daysDirty = savedInstanceState?.getBoolean("days_draft_dirty") ?: false
        savedInstanceState?.getIntArray("days_draft")?.filter { it in 1..7 }?.mapTo(selectedDays, DayOfWeek::of)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (targetSection == SECTION_PLAN) {
            findNavController().navigate(R.id.action_profileSettingsFragment_to_trainingPlanEditorFragment)
            return
        }

        setupActions()
        renderSelectedDays()
        setupWeightEditor()
        observeWeightSaveState()
        observeProfileState()
    }

    private fun setupActions() = with(binding) {
        btnBack.setOnClickListener { findNavController().navigateUp() }
        tabPersonal.setOnClickListener { selectSection(SECTION_PERSONAL) }
        tabDays.setOnClickListener { selectSection(SECTION_DAYS) }
        tabWeight.setOnClickListener { selectSection(SECTION_WEIGHT) }
        selectSection(targetSection)

        btnFemale.setOnClickListener {
            personalDirty = true
            isMale = false
            renderGender()
            it.hapticTick()
        }
        btnMale.setOnClickListener {
            personalDirty = true
            isMale = true
            renderGender()
            it.hapticTick()
        }

        listOf(etName, etAge, etHeight).forEach { field ->
            field.addTextChangedListener(simpleWatcher {
                if (!bindingState) personalDirty = true
            })
        }

        dayViews().forEach { (day, tile) ->
            tile.setOnClickListener {
                daysDirty = true
                if (day in selectedDays) selectedDays.remove(day) else selectedDays.add(day)
                renderSelectedDays()
                it.hapticTick()
            }
        }
        btnDaysPresetThree.setOnClickListener {
            applyDaysPreset(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
            it.hapticTick()
        }
        btnDaysPresetFour.setOnClickListener {
            applyDaysPreset(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY))
            it.hapticTick()
        }
        btnDaysPresetWeekdays.setOnClickListener {
            applyDaysPreset(
                setOf(
                    DayOfWeek.MONDAY,
                    DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY
                )
            )
            it.hapticTick()
        }

        btnSavePersonal.setOnClickListener { savePersonal() }
        btnSaveDays.setOnClickListener { saveDays() }
        btnSaveWeight.setOnClickListener { saveWeight() }
    }

    private fun setupWeightEditor() = with(binding) {
        // EditText does not support framework auto-size. Fit the full legal range,
        // including 200.0, inside the physical display at large system font sizes.
        val displayPaint = android.graphics.Paint(etWeight.paint)
        etWeight.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val desired = android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP, 44f, etWeight.resources.displayMetrics
            )
            displayPaint.textSize = desired
            val available = etWeight.width - etWeight.compoundPaddingStart - etWeight.compoundPaddingEnd
            if (available > 0) {
                val fitted = minOf(desired, desired * available / displayPaint.measureText("200.0"))
                if (kotlin.math.abs(etWeight.textSize - fitted) > .5f) {
                    etWeight.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, fitted)
                }
            }
        }
        setWeight(currentWeightTenths, updateInput = true)
        weightLayout.isVisible = true
        btnApplyWeight.isVisible = weightInputOpen
        etWeight.isFocusableInTouchMode = weightInputOpen
        etWeight.isFocusable = weightInputOpen
        etWeight.isCursorVisible = weightInputOpen
        fun editDisplay() {
            weightHolds.forEach { it.stop() }
            weightInputOpen = true
            btnApplyWeight.isVisible = true
            etWeight.isFocusableInTouchMode = true
            etWeight.isCursorVisible = true
            etWeight.contentDescription = null
            etWeight.requestFocus()
            etWeight.selectAll()
            etWeight.post {
                if (_binding != null) ViewCompat.getWindowInsetsController(etWeight)?.show(WindowInsetsCompat.Type.ime())
            }
        }
        tvWeightValue.setOnClickListener { editDisplay() }
        etWeight.setOnClickListener { if (!weightInputOpen) editDisplay() }
        etWeight.addTextChangedListener(simpleWatcher {
            if (updatingWeightInput) return@simpleWatcher
            val value = WeightValue.parse(etWeight.text?.toString().orEmpty())
            // A partial number (e.g. "7" while typing "70") is not an error yet.
            // Validate on Done/Save and remove the supporting-text row once valid.
            if (value != null) {
                weightLayout.error = null
                weightLayout.isErrorEnabled = false
            }
            if (value != null && value != currentWeightTenths) {
                markWeightDirty()
                setWeight(value, updateInput = false)
            }
            updateWeightButtons()
        })
        fun applyInput() {
            val value = WeightValue.parse(etWeight.text?.toString().orEmpty())
            if (value == null) { weightLayout.error = getString(R.string.weight_scale_error); return }
            if (value != currentWeightTenths) markWeightDirty()
            setWeight(value, updateInput = true)
            closeWeightInput()
        }
        btnApplyWeight.setOnClickListener { applyInput() }
        etWeight.setOnEditorActionListener { _, action, _ ->
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) { applyInput(); true } else false
        }
        listOf(weightPlatform to 1, btnWeightPlus to 1, btnWeightMinus to -1).forEach { (control, direction) ->
            weightHolds += WeightHoldController(control, viewLifecycleOwner.lifecycleScope) {
                if (vm.weightSaveState.value != WeightSaveState.Saving) {
                    val next = WeightValue.step(currentWeightTenths, direction)
                    if (next != currentWeightTenths) {
                        if (weightInputOpen) closeWeightInput()
                        if (next / 10 != currentWeightTenths / 10) control.hapticTick()
                        markWeightDirty()
                        setWeight(next, updateInput = true)
                    }
                }
            }
        }
        btnCancelWeight.setOnClickListener {
            weightHolds.forEach { it.stop() }
            weightDirty = false
            vm.resetWeightSaveState()
            setWeight(savedWeightTenths ?: WeightValue.DEFAULT, updateInput = true)
            closeWeightInput()
        }
    }

    private fun closeWeightInput() = with(binding) {
        weightInputOpen = false
        etWeight.clearFocus()
        ViewCompat.getWindowInsetsController(root)?.hide(WindowInsetsCompat.Type.ime())
        etWeight.isFocusable = false
        etWeight.isFocusableInTouchMode = false
        etWeight.isCursorVisible = false
        etWeight.contentDescription = getString(R.string.weight_scale_edit, WeightValue.format(currentWeightTenths, locale))
        btnApplyWeight.isVisible = false
    }

    private fun markWeightDirty() {
        weightDirty = true
        vm.resetWeightSaveState()
    }

    private fun observeWeightSaveState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.weightSaveState.collectLatest { state ->
                    if (state == WeightSaveState.Saved) {
                        val confirm = weightDirty
                        weightDirty = false
                        savedWeightTenths = currentWeightTenths
                        renderWeightDisplay()
                        if (confirm) binding.btnSaveWeight.hapticConfirm()
                    }
                    binding.tvWeightSaveStatus.setText(when (state) {
                        WeightSaveState.Saving -> R.string.weight_scale_saving
                        WeightSaveState.Saved -> R.string.weight_scale_success
                        WeightSaveState.Failed -> R.string.weight_scale_retry
                        WeightSaveState.Idle -> R.string.weight_scale_manual_hint
                    })
                    updateWeightButtons()
                }
            }
        }
    }

    private fun updateWeightButtons() = with(binding) {
        val saving = vm.weightSaveState.value == WeightSaveState.Saving || vm.profileState.value.user == null
        listOf(weightPlatform, btnWeightPlus, btnWeightMinus, tvWeightValue, etWeight, btnApplyWeight, btnCancelWeight).forEach { it.isEnabled = !saving }
        btnSaveWeight.isEnabled = !saving && weightDirty && WeightValue.parse(etWeight.text?.toString().orEmpty()) != null
    }

    private fun observeProfileState() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.profileState.collectLatest { state ->
                    renderState(state)
                    maybeShowFirstUserTour()
                }
            }
        }
    }

    private fun renderState(state: ProfileState) = with(binding) {
        tvPersonalPreview.text = ProfilePreviewFormatter.personalDetails(state.user)
        tvDaysPreview.text = ProfilePreviewFormatter.trainingDays(state.selectedDays, locale)

        if (!personalDirty) {
            bindingState = true
            etName.setText(state.user?.name.orEmpty())
            etAge.setText(state.user?.age?.takeIf { it > 0 }?.toString().orEmpty())
            etHeight.setText(state.user?.height?.takeIf { it > 0 }?.toString().orEmpty())
            isMale = state.user?.sex ?: true
            renderGender()
            bindingState = false
        }

        if (!daysDirty) {
            selectedDays.clear()
            selectedDays += state.selectedDays
            renderSelectedDays()
        }

        savedWeightTenths = state.user?.weight?.takeIf { it > 0f }?.let(WeightValue::fromModel)
        if (!weightDirty) setWeight(savedWeightTenths ?: WeightValue.DEFAULT, updateInput = true)
        else renderWeightDisplay()
    }

    private fun savePersonal() = with(binding) {
        ageLayout.error = null
        heightLayout.error = null

        val ageText = etAge.text?.toString().orEmpty().trim()
        val heightText = etHeight.text?.toString().orEmpty().trim()
        val age = ageText.toIntOrNull() ?: 0
        val height = heightText.toIntOrNull() ?: 0

        var valid = true
        if (ageText.isNotEmpty() && age !in 1..120) {
            ageLayout.error = "Use 1-120"
            valid = false
        }
        if (heightText.isNotEmpty() && height !in 80..250) {
            heightLayout.error = "Use 80-250 cm"
            valid = false
        }
        if (!valid) return

        vm.savePersonalDetails(
            name = etName.text?.toString().orEmpty().trim(),
            age = age,
            sex = isMale,
            height = height
        )
        personalDirty = false
        btnSavePersonal.hapticConfirm()
    }

    private fun saveDays(onSaved: (() -> Unit)? = null) {
        val pending = selectedDays.toSet()
        val affected = vm.profileState.value.trainingSlots.filter { it.day !in pending && it.types.isNotEmpty() }.sortedBy { it.day.value }
        fun commit() {
            if (_binding == null) return
            viewLifecycleOwner.lifecycleScope.launch {
                vm.saveTrainingDays(pending).join()
                if (_binding == null) return@launch
                daysDirty = false
                binding.btnSaveDays.hapticConfirm()
                onSaved?.invoke()
            }
        }
        if (affected.isEmpty()) { commit(); return }
        if (daysConfirmation?.isShowing == true) return
        val details = affected.joinToString("\n") { slot ->
            slot.day.getDisplayName(java.time.format.TextStyle.FULL, locale) + " — " +
                slot.types.joinToString { com.gymshark.domain.models.MuscleRegion.displayNameFor(it) }
        }
        daysConfirmation = com.google.android.material.dialog.MaterialAlertDialogBuilder(
            androidx.appcompat.view.ContextThemeWrapper(requireContext(),R.style.ThemeOverlay_Repaw_Redesign)
        ).setTitle(R.string.rhythm_remove_title)
            .setMessage(getString(R.string.rhythm_remove_message,details))
            .setNegativeButton(R.string.rhythm_keep_editing,null)
            .setPositiveButton(R.string.rhythm_remove_confirm) { _, _ -> commit() }
            .show()
    }

    private fun applyDaysPreset(days: Set<DayOfWeek>) {
        daysDirty = true
        selectedDays.clear()
        selectedDays += days
        renderSelectedDays()
    }

    private fun saveWeight() = with(binding) {
        val entered = WeightValue.parse(etWeight.text?.toString().orEmpty())
        if (entered == null) {
            weightLayout.isVisible = true
            weightLayout.error = getString(R.string.weight_scale_error)
            return
        }
        currentWeightTenths = entered
        weightHolds.forEach { it.stop() }
        closeWeightInput()
        // Float is used only at the existing model boundary, never for repeated steps.
        vm.saveWeight(entered / 10f)
        updateWeightButtons()
    }

    private fun renderGender() = with(binding) {
        renderSegment(btnFemale, selected = !isMale)
        renderSegment(btnMale, selected = isMale)
    }

    private fun renderSegment(view: TextView, selected: Boolean) {
        view.isSelected = selected
        androidx.core.view.ViewCompat.setStateDescription(view, if (selected) "Selected" else "Not selected")
        view.background = ContextCompat.getDrawable(
            view.context,
            if (selected) R.drawable.repaw_redesign_step_complete else R.drawable.repaw_redesign_step
        )
        view.setTextColor(
            ContextCompat.getColor(
                view.context,
                if (selected) R.color.repaw_primary else R.color.repaw_text_secondary
            )
        )
    }

    private fun renderDayTile(tile: TextView, selected: Boolean) {
        val changed = tile.isSelected != selected
        tile.isSelected = selected
        val day = dayViews().entries.first { it.value === tile }.key
        val today = day == java.time.LocalDate.now().dayOfWeek
        tile.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = (if (resources.configuration.fontScale > 1.3f) 16f else 100f) * resources.displayMetrics.density
            setColor(ContextCompat.getColor(requireContext(),if(selected) R.color.repaw_primary else R.color.repaw_surface_soft))
            if(today) setStroke((2*resources.displayMetrics.density).toInt(),ContextCompat.getColor(requireContext(),if(selected) R.color.repaw_on_primary else R.color.repaw_primary))
        }
        tile.setTextColor(ContextCompat.getColor(requireContext(),if(selected) R.color.repaw_on_primary else R.color.repaw_text_secondary))
        tile.contentDescription = day.getDisplayName(java.time.format.TextStyle.FULL,locale)
        ViewCompat.setStateDescription(tile,getString(if(selected) R.string.rhythm_training else R.string.rhythm_rest) + if(today) ", " + getString(R.string.rhythm_today) else "")
        tile.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View,info: android.view.accessibility.AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host,info)
                info.className = android.widget.ToggleButton::class.java.name
                info.isCheckable = true
                info.isChecked = selected
            }
        }
        if (changed && tile.isLaidOut && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            tile.animate().cancel()
            tile.scaleX = .96f; tile.scaleY = .96f
            tile.animate().scaleX(1f).scaleY(1f).setDuration(160L).start()
        }
    }

    private fun renderSelectedDays() = with(binding) {
        dayViews().forEach { (day, tile) -> renderDayTile(tile, day in selectedDays) }
        tvDaysPreview.text = ProfilePreviewFormatter.trainingDays(selectedDays, locale)
        rhythmSummary.text = getString(if(resources.configuration.fontScale > 1.3f) R.string.rhythm_summary_compact else R.string.rhythm_summary,selectedDays.size,7-selectedDays.size)
        trainingRhythm.invalidate()
    }

    private fun setWeight(value: Int, updateInput: Boolean) = with(binding) {
        currentWeightTenths = value.coerceIn(WeightValue.MIN, WeightValue.MAX)
        if (updateInput) {
            val text = WeightValue.format(currentWeightTenths, locale)
            if (etWeight.text?.toString() != text) {
                updatingWeightInput = true
                etWeight.setText(text)
                etWeight.setSelection(etWeight.text?.length ?: 0)
                updatingWeightInput = false
            }
            weightLayout.error = null
            weightLayout.isErrorEnabled = false
        }
        renderWeightDisplay()
        updateWeightButtons()
    }

    private fun renderWeightDisplay() = with(binding) {
        val text = WeightValue.format(currentWeightTenths, locale)
        tvWeightValue.text = text
        tvWeightValue.contentDescription = getString(R.string.weight_scale_edit, text)
        if (!weightInputOpen) etWeight.contentDescription = getString(R.string.weight_scale_edit, text)
        tvSavedWeight.text = savedWeightTenths?.let { getString(R.string.weight_scale_saved, WeightValue.format(it, locale)) }
            ?: getString(R.string.weight_scale_unsaved)
        tvWeightDelta.text = savedWeightTenths?.let {
            val delta = currentWeightTenths - it
            getString(R.string.weight_scale_delta, (if (delta >= 0) "+" else "") + WeightValue.format(delta, locale))
        }.orEmpty()
    }

    private fun selectSection(section: String) = with(binding) {
        weightHolds.forEach { it.stop() }
        activeSection = section
        personalSection.visibility = if (section == SECTION_PERSONAL) View.VISIBLE else View.GONE
        daysSection.visibility = if (section == SECTION_DAYS) View.VISIBLE else View.GONE
        weightSection.visibility = if (section == SECTION_WEIGHT) View.VISIBLE else View.GONE

        renderTab(tabPersonal, section == SECTION_PERSONAL)
        renderTab(tabDays, section == SECTION_DAYS)
        renderTab(tabWeight, section == SECTION_WEIGHT)

        profileSettingsScroll.post { profileSettingsScroll.smoothScrollTo(0, 0) }
    }

    private fun renderTab(tab: TextView, selected: Boolean) {
        tab.isSelected = selected
        androidx.core.view.ViewCompat.setStateDescription(tab, if (selected) "Selected tab" else "Tab")
        tab.background = ContextCompat.getDrawable(
            tab.context,
            if (selected) R.drawable.repaw_redesign_step_complete else R.drawable.repaw_redesign_step
        )
        tab.setTextColor(
            ContextCompat.getColor(
                tab.context,
                if (selected) R.color.repaw_primary else R.color.repaw_text_secondary
            )
        )
    }

    private fun dayViews(): Map<DayOfWeek, TextView> = with(binding) {
        mapOf(
            DayOfWeek.MONDAY to chipMon,
            DayOfWeek.TUESDAY to chipTue,
            DayOfWeek.WEDNESDAY to chipWed,
            DayOfWeek.THURSDAY to chipThu,
            DayOfWeek.FRIDAY to chipFri,
            DayOfWeek.SATURDAY to chipSat,
            DayOfWeek.SUNDAY to chipSun
        )
    }

    private fun maybeShowFirstUserTour() {
        // The selected days are a draft, not persisted tour progress.
        if (!firstUserTour.shouldRun()) {
            (activity as? HomeActivity)?.hideCoachMarkTour()
            return
        }

        binding.root.post {
            if (_binding == null) return@post
            renderSettingsTourStep(firstUserTour.currentStep())
        }
    }

    private fun renderSettingsTourStep(step: FirstUserTourStep) {
        val homeActivity = activity as? HomeActivity ?: return
        val target = when (step) {
            FirstUserTourStep.SettingsDayGrid -> binding.btnDaysPresetThree
            FirstUserTourStep.SettingsSaveDays -> binding.btnSaveDays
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
                    FirstUserTourStep.SettingsDayGrid -> {
                        if (selectedDays.isEmpty()) {
                            applyDaysPreset(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
                        }
                        firstUserTour.next()
                        maybeShowFirstUserTour()
                    }
                    FirstUserTourStep.SettingsSaveDays -> {
                        saveDays {
                            firstUserTour.next()
                            routeForCurrentTourStep()
                        }
                    }
                    else -> Unit
                }
            },
            onSkip = {
                firstUserTour.complete()
                homeActivity.hideCoachMarkTour()
            }
        )
    }

    private fun routeForCurrentTourStep() {
        when (firstUserTour.currentStep()) {
            FirstUserTourStep.ProfileWeekCard,
            FirstUserTourStep.ProfileSplitCard -> findNavController().navigateUp()
            else -> maybeShowFirstUserTour()
        }
    }

    private fun simpleWatcher(afterChanged: () -> Unit): TextWatcher =
        object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = afterChanged()
        }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("redesign_active_section", activeSection)
        outState.putInt("weight_draft_tenths", currentWeightTenths)
        outState.putBoolean("weight_draft_dirty", weightDirty)
        outState.putBoolean("weight_input_open", weightInputOpen)
        outState.putBoolean("days_draft_dirty",daysDirty)
        outState.putIntArray("days_draft",selectedDays.map { it.value }.toIntArray())
        super.onSaveInstanceState(outState)
    }

    override fun onPause() {
        weightHolds.forEach { it.stop() }
        super.onPause()
    }

    override fun onDestroyView() {
        daysConfirmation?.dismiss()
        daysConfirmation = null
        weightHolds.forEach { it.detach() }
        weightHolds.clear()
        super.onDestroyView()
    }

    companion object {
        const val ARG_INITIAL_SECTION = "initialSection"
        const val SECTION_PERSONAL = "personal"
        const val SECTION_DAYS = "days"
        const val SECTION_PLAN = "plan"
        const val SECTION_WEIGHT = "weight"
        private const val DEFAULT_WEIGHT = 70f
        private const val MIN_WEIGHT = 35f
        private const val MAX_WEIGHT = 200f
    }
}
