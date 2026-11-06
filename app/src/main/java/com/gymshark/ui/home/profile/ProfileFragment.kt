package com.gymshark.ui.home.profile

import android.animation.AnimatorSet
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.gymshark.BuildConfig
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.gymshark.R
import com.gymshark.data.db.entity.UserEntity
import com.gymshark.databinding.FragmentProfileBinding
import com.gymshark.domain.models.DaySlot
import com.gymshark.domain.models.MuscleRegion
import com.gymshark.ui.home.HomeActivity
import com.gymshark.ui.home.onboarding.FirstUserTourStep
import com.gymshark.ui.home.onboarding.FirstUserTourStore
import com.gymshark.utils.BaseFragment
import com.gymshark.utils.theme.AppThemeMode
import com.gymshark.utils.theme.ThemeModeStore
import com.gymshark.utils.theme.ThemeTransitionStore
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

class ProfileFragment : BaseFragment<FragmentProfileBinding>(FragmentProfileBinding::inflate) {

    private val vm: ProfileViewModel by activityViewModel()
    private val appPrefs: SharedPreferences by inject()
    private val firstUserTour by lazy { FirstUserTourStore(appPrefs) }
    private val locale: Locale get() = Locale.getDefault()
    private var currentState = ProfileState()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (resources.configuration.screenWidthDp < 400 && resources.configuration.fontScale > 1.3f) {
            val identity = binding.avatarContainer.parent as LinearLayout
            identity.orientation = LinearLayout.VERTICAL
            identity.getChildAt(1).layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16.dp() }
            val streak = (binding.tvHeroCurrentStreakValue.parent as LinearLayout).parent as LinearLayout
            val metrics = binding.tvMetricHeight.parent as LinearLayout
            listOf(streak, metrics).forEach { row ->
                row.orientation = LinearLayout.VERTICAL
                for (index in 0 until row.childCount) {
                    row.getChildAt(index).layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8.dp() }
                    row.getChildAt(index).setPadding(12.dp(), 12.dp(), 12.dp(), 12.dp())
                }
            }
        }

        renderThemeIcon()
        setupActions()
        observeProfileState()
        if (!ThemeTransitionStore.isTransitionActive) {
            playHeroIntro()
        }
        vm.refreshSeriesState()
    }

    private fun setupActions() = with(binding) {
        avatarContainer.setOnClickListener { openSettings(ProfileSettingsFragment.SECTION_PERSONAL) }
        tvName.setOnClickListener { openSettings(ProfileSettingsFragment.SECTION_PERSONAL) }
        tvProfileSummary.setOnClickListener { openSettings(ProfileSettingsFragment.SECTION_PERSONAL) }

        btnThemeToggle.setOnClickListener { toggleTheme() }
        weekCard.setOnClickListener { openSettings(ProfileSettingsFragment.SECTION_DAYS) }
        splitCard.setOnClickListener { openPlanEditor() }
        tvSplitAction.setOnClickListener { openPlanEditor() }
        tvMetricHeight.setOnClickListener { openSettings(ProfileSettingsFragment.SECTION_PERSONAL) }
        tvMetricAge.setOnClickListener { openSettings(ProfileSettingsFragment.SECTION_PERSONAL) }
        tvMetricWeight.setOnClickListener { openSettings(ProfileSettingsFragment.SECTION_WEIGHT) }
        tvMetricDays.setOnClickListener { openSettings(ProfileSettingsFragment.SECTION_DAYS) }
    }

    private fun observeProfileState() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.profileState.collectLatest { state ->
                    currentState = state
                    renderProfile(state)
                    maybeShowFirstUserTour()
                }
            }
        }
    }

    private fun renderProfile(state: ProfileState) = with(binding) {
        val user = state.user

        tvName.text = user?.name?.takeIf { it.isNotBlank() } ?: "Your profile"
        tvProfileSummary.text = heroSummary(user, state.selectedDays.size)
        ivAvatar.setImageResource(state.hero.companion.drawableRes)
        tvMotivationBubble.text = state.hero.motivationText
        tvHeroCurrentStreakValue.text = (user?.series?.current ?: 0).toString()
        tvHeroBestStreakValue.text = (user?.series?.maxSeries ?: 0).toString()

        renderWeek(state.selectedDays)
        renderSplit(state.trainingSlots, state.selectedDays)
        renderMetrics(user, state.selectedDays.size)
        renderDebugCompanionSelector(state.hero.companion)
    }

    private fun renderDebugCompanionSelector(selectedCompanion: AnimalCompanion) = with(binding) {
        if (!BuildConfig.DEBUG) {
            debugCompanionCard.visibility = View.GONE
            return@with
        }

        debugCompanionCard.visibility = View.VISIBLE
        debugCompanionList.removeAllViews()

        val totalWeight = AnimalCompanionCatalog.animals.sumOf { it.chanceWeight }.coerceAtLeast(1)
        AnimalCompanionCatalog.animals.forEachIndexed { index, companion ->
            debugCompanionList.addView(
                createDebugCompanionRow(
                    companion = companion,
                    chancePercent = companion.chanceWeight * 100f / totalWeight,
                    selected = companion.id == selectedCompanion.id
                ),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = 8.dp()
                }
            )
        }
    }

    private fun createDebugCompanionRow(
        companion: AnimalCompanion,
        chancePercent: Float,
        selected: Boolean
    ): View =
        LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            minimumHeight = 56.dp()
            setPadding(12.dp(), 8.dp(), 12.dp(), 8.dp())
            background = ContextCompat.getDrawable(
                context,
                if (selected) R.drawable.repaw_redesign_step_complete else R.drawable.repaw_redesign_step
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { vm.debugSetCompanion(companion) }

            addView(
                ImageView(context).apply {
                    setImageResource(companion.drawableRes)
                    contentDescription = null
                },
                LinearLayout.LayoutParams(36.dp(), 36.dp())
            )

            addView(
                TextView(context).apply {
                    text = companion.displayName
                    setTextColor(ContextCompat.getColor(context, R.color.repaw_text))
                    textSize = 14f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = 12.dp()
                }
            )

            addView(
                TextView(context).apply {
                    text = "%.0f%%".format(locale, chancePercent)
                    setTextColor(
                        ContextCompat.getColor(
                            context,
                            if (selected) R.color.repaw_primary else R.color.repaw_text_secondary
                        )
                    )
                    textSize = 13f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

    private fun renderWeek(days: Set<DayOfWeek>) = with(binding) {
        weekStrip.removeAllViews()
        val today = LocalDate.now().dayOfWeek
        ProfilePreviewFormatter.weekOrder().forEach { day ->
            val selected = day in days
            val isToday = day == today
            weekStrip.addView(
                TextView(requireContext()).apply {
                    text = day.getDisplayName(TextStyle.SHORT, locale).uppercase(locale)
                    minimumWidth = 48.dp()
                    minimumHeight = 56.dp()
                    setPadding(8.dp(), 12.dp(), 8.dp(), 12.dp())
                    contentDescription = day.getDisplayName(TextStyle.FULL, locale) + if (selected) ", training day" else ", rest day"
                    gravity = android.view.Gravity.CENTER
                    textSize = 14f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(
                        ContextCompat.getColor(
                            context,
                            when {
                                selected -> R.color.repaw_primary
                                isToday -> R.color.repaw_text
                                else -> R.color.repaw_text_secondary
                            }
                        )
                    )
                    background = ContextCompat.getDrawable(
                        context,
                        when {
                            selected -> R.drawable.repaw_redesign_step_complete
                            isToday -> R.drawable.repaw_redesign_tonal
                            else -> R.drawable.repaw_redesign_step
                        }
                    )
                },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = if (day != DayOfWeek.SUNDAY) 8.dp() else 0
                }
            )
        }
        tvNextWorkout.text = nextWorkoutText(days, today)
        tvNextWorkout.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (days.isEmpty()) R.color.repaw_warning else R.color.repaw_text_secondary
            )
        )
    }

    private fun nextWorkoutText(days: Set<DayOfWeek>, today: DayOfWeek): String {
        if (days.isEmpty()) return "Choose training days"
        val ordered = ProfilePreviewFormatter.weekOrder()
        val todayIndex = ordered.indexOf(today).coerceAtLeast(0)
        val next = (0..6)
            .map { ordered[(todayIndex + it) % ordered.size] }
            .first { it in days }
        val label = if (next == today) "Today" else next.getDisplayName(TextStyle.FULL, locale)
        return "Next workout: $label"
    }

    private fun renderSplit(slots: List<DaySlot>, selectedDays: Set<DayOfWeek>) = with(binding) {
        val focus = slots
            .filter { it.day in selectedDays }
            .flatMap { it.types }
            .map { MuscleRegion.displayNameFor(it) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(6)
        val hasSplit = focus.isNotEmpty()
        tvSplitSummary.text = if (hasSplit) focus.joinToString(" - ") else "No split configured"
        tvSplitAction.text = if (hasSplit) "Edit training plan" else "Build training plan"
        tvSplitSummary.setTextColor(
            ContextCompat.getColor(requireContext(), if (hasSplit) R.color.repaw_text else R.color.repaw_text_secondary)
        )
    }

    private fun renderMetrics(user: UserEntity?, daysPerWeek: Int) = with(binding) {
        tvMetricHeight.text = "HEIGHT\n${user?.height?.takeIf { it > 0 }?.let { "$it cm" } ?: "Not set"}"
        tvMetricWeight.text = "WEIGHT\n${formatWeight(user)}"
        tvMetricAge.text = "AGE\n${user?.age?.takeIf { it > 0 }?.let { "$it y.o." } ?: "Not set"}"
        tvMetricDays.text = "DAYS / WK  $daysPerWeek"
    }

    private fun heroSummary(user: UserEntity?, trainingDays: Int): String {
        val parts = buildList {
            user?.height?.takeIf { it > 0 }?.let { add("$it cm") }
            user?.weight?.takeIf { it > 0f }?.let { add(formatWeightValue(it)) }
            if (trainingDays > 0) add("${dayLabel(trainingDays)} training")
        }
        return parts.joinToString(" - ").ifBlank { "Set up your profile" }
    }

    private fun dayLabel(days: Int): String =
        "$days ${if (days == 1) "day" else "days"}"

    private fun formatWeight(user: UserEntity?): String =
        user?.weight?.takeIf { it > 0f }?.let(::formatWeightValue) ?: "Not set"

    private fun formatWeightValue(weight: Float): String {
        val value = if (weight % 1f == 0f) weight.toInt().toString() else "%.1f".format(locale, weight)
        return "$value kg"
    }

    private fun playHeroIntro() = with(binding.profileHeroCard) {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return@with
        alpha = 0f
        translationY = 12f * resources.displayMetrics.density
        animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(260L)
            .setStartDelay(60L)
            .start()
    }

    private fun renderThemeIcon() {
        val mode = ThemeModeStore.current(requireContext())
        binding.btnThemeToggle.contentDescription = if (mode == AppThemeMode.Light) "Switch to dark theme" else "Switch to light theme"
        binding.ivThemeIcon.setImageResource(
            if (mode == AppThemeMode.Light) R.drawable.ic_moon else R.drawable.ic_sun
        )
    }

    private fun toggleTheme() = with(binding.ivThemeIcon) {
        if (ThemeTransitionStore.isTransitionActive || !binding.btnThemeToggle.isEnabled) return@with
        binding.btnThemeToggle.isEnabled = false

        val rotate = ObjectAnimator.ofFloat(
            binding.btnThemeToggle,
            View.ROTATION,
            binding.btnThemeToggle.rotation,
            binding.btnThemeToggle.rotation + 180f
        )
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(this@with, View.ALPHA, 1f, 0f),
                ObjectAnimator.ofFloat(this@with, View.SCALE_X, 1f, 0.85f),
                ObjectAnimator.ofFloat(this@with, View.SCALE_Y, 1f, 0.85f),
                rotate
            )
            duration = 200L
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    val nextMode = ThemeModeStore.current(requireContext()).next
                    setImageResource(if (nextMode == AppThemeMode.Light) R.drawable.ic_moon else R.drawable.ic_sun)
                    AnimatorSet().apply {
                        playTogether(
                            ObjectAnimator.ofFloat(this@with, View.ALPHA, 0f, 1f),
                            ObjectAnimator.ofFloat(this@with, View.SCALE_X, 0.85f, 1f),
                            ObjectAnimator.ofFloat(this@with, View.SCALE_Y, 0.85f, 1f)
                        )
                        duration = 120L
                        addListener(object : AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: Animator) {
                                val homeActivity = activity as? HomeActivity
                                if (homeActivity == null) {
                                    binding.btnThemeToggle.isEnabled = true
                                    return
                                }
                                homeActivity.toggleThemeFrom(binding.btnThemeToggle)
                            }
                        })
                        start()
                    }
                }
            })
            start()
        }
    }

    private fun openSettings(section: String) {
        findNavController().navigate(
            R.id.action_navProfile_to_profileSettingsFragment,
            Bundle().apply { putString(ProfileSettingsFragment.ARG_INITIAL_SECTION, section) }
        )
    }

    private fun openPlanEditor() {
        findNavController().navigate(R.id.action_navProfile_to_trainingPlanEditorFragment)
    }

    private fun maybeShowFirstUserTour() {
        val hasDays = currentState.selectedDays.isNotEmpty()
        val hasMuscleGroups = currentState.trainingSlots.any { it.types.isNotEmpty() }
        firstUserTour.normalizeForState(hasDays, hasMuscleGroups)
        if (!firstUserTour.shouldRun(hasDays, hasMuscleGroups)) {
            (activity as? HomeActivity)?.hideCoachMarkTour()
            return
        }

        binding.root.post {
            if (_binding == null) return@post
            renderProfileTourStep(firstUserTour.currentStep())
        }
    }

    private fun renderProfileTourStep(step: FirstUserTourStep) {
        val homeActivity = activity as? HomeActivity ?: return
        val target = when (step) {
            FirstUserTourStep.ProfileWeekCard -> binding.weekCard
            FirstUserTourStep.ProfileSplitCard -> binding.splitCard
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
                firstUserTour.next()
                routeForCurrentTourStep()
            },
            onSkip = {
                firstUserTour.complete()
                homeActivity.hideCoachMarkTour()
            }
        )
    }

    private fun routeForCurrentTourStep() {
        when (firstUserTour.currentStep()) {
            FirstUserTourStep.HomeProfileTab -> findNavController().navigate(R.id.navHome)
            FirstUserTourStep.SettingsDayGrid,
            FirstUserTourStep.SettingsSaveDays -> openSettings(ProfileSettingsFragment.SECTION_DAYS)
            FirstUserTourStep.PlanDaysList -> openPlanEditor()
            else -> maybeShowFirstUserTour()
        }
    }

    private fun Int.dp(): Int =
        (this * resources.displayMetrics.density).toInt()
}
