package com.gymshark.ui.home.onboarding

import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.gymshark.R

enum class FirstUserTourStep(
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    @StringRes val nextLabelRes: Int = R.string.tour_next
) {
    HomeProfileTab(
        titleRes = R.string.tour_home_profile_title,
        bodyRes = R.string.tour_home_profile_body
    ),
    ProfileWeekCard(
        titleRes = R.string.tour_profile_week_title,
        bodyRes = R.string.tour_profile_week_body
    ),
    SettingsDayGrid(
        titleRes = R.string.tour_settings_days_title,
        bodyRes = R.string.tour_settings_days_body
    ),
    SettingsSaveDays(
        titleRes = R.string.tour_settings_save_title,
        bodyRes = R.string.tour_settings_save_body
    ),
    ProfileSplitCard(
        titleRes = R.string.tour_profile_split_title,
        bodyRes = R.string.tour_profile_split_body
    ),
    PlanDaysList(
        titleRes = R.string.tour_plan_days_title,
        bodyRes = R.string.tour_plan_days_body
    ),
    PlanPresets(
        titleRes = R.string.tour_plan_presets_title,
        bodyRes = R.string.tour_plan_presets_body
    ),
    PlanMuscles(
        titleRes = R.string.tour_plan_muscles_title,
        bodyRes = R.string.tour_plan_muscles_body
    ),
    HomeCalendar(
        titleRes = R.string.tour_home_calendar_title,
        bodyRes = R.string.tour_home_calendar_body
    ),
    HomeCalendarDrag(
        titleRes = R.string.tour_home_drag_title,
        bodyRes = R.string.tour_home_drag_body
    ),
    HomeExerciseDetails(
        titleRes = R.string.tour_home_details_title,
        bodyRes = R.string.tour_home_details_body
    ),
    HomeExerciseGestures(
        titleRes = R.string.tour_home_gestures_title,
        bodyRes = R.string.tour_home_gestures_body
    ),
    HomeStartWorkout(
        titleRes = R.string.tour_home_start_title,
        bodyRes = R.string.tour_home_start_body,
        nextLabelRes = R.string.tour_finish
    );

    val index: Int get() = ordinal

    companion object {
        val total: Int = entries.size
        fun fromIndex(index: Int): FirstUserTourStep =
            entries[index.coerceIn(0, entries.lastIndex)]
    }
}

class FirstUserTourStore(
    private val prefs: SharedPreferences
) {
    fun isCompleted(): Boolean = prefs.getBoolean(KEY_COMPLETED, false)

    fun currentStep(): FirstUserTourStep =
        FirstUserTourStep.fromIndex(prefs.getInt(KEY_STEP, 0))

    fun setStep(step: FirstUserTourStep) {
        prefs.edit { putInt(KEY_STEP, step.index) }
    }

    fun next() {
        val nextIndex = (currentStep().index + 1).coerceAtMost(FirstUserTourStep.total - 1)
        prefs.edit { putInt(KEY_STEP, nextIndex) }
    }

    fun previous() {
        val previousIndex = (currentStep().index - 1).coerceAtLeast(0)
        prefs.edit { putInt(KEY_STEP, previousIndex) }
    }

    fun complete() {
        prefs.edit {
            putBoolean(KEY_COMPLETED, true)
            putInt(KEY_STEP, FirstUserTourStep.total - 1)
        }
    }

    fun shouldRun(hasTrainingDays: Boolean, hasMuscleGroups: Boolean): Boolean {
        if (isCompleted()) return false
        return !hasTrainingDays || !hasMuscleGroups || currentStep().index >= FirstUserTourStep.HomeCalendar.index
    }

    fun normalizeForState(hasTrainingDays: Boolean, hasMuscleGroups: Boolean) {
        if (isCompleted()) return
        val step = currentStep()
        when {
            !hasTrainingDays && step.index > FirstUserTourStep.SettingsSaveDays.index ->
                setStep(FirstUserTourStep.HomeProfileTab)
            hasTrainingDays && !hasMuscleGroups &&
                step.index < FirstUserTourStep.ProfileSplitCard.index ->
                setStep(FirstUserTourStep.ProfileSplitCard)
            hasTrainingDays && hasMuscleGroups &&
                step.index < FirstUserTourStep.HomeCalendar.index ->
                setStep(FirstUserTourStep.HomeCalendar)
        }
    }

    private companion object {
        const val KEY_STEP = "first_user_tour_step"
        const val KEY_COMPLETED = "first_user_tour_completed"
    }
}
