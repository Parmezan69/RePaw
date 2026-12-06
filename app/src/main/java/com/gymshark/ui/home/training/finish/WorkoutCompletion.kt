package com.gymshark.ui.home.training.finish

import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.gymshark.R
import com.gymshark.ui.home.pulse.PulseViewModel
import com.gymshark.ui.home.training.TrainingStatViewModel
import com.gymshark.ui.home.training.TrainingViewModel
import com.gymshark.ui.home.training.WorkoutSaveState
import kotlinx.coroutines.launch

/** Both completion routes share persistence, duplicate protection, and success navigation. */
internal fun Fragment.saveWorkout(
    training: TrainingViewModel,
    timer: TrainingStatViewModel,
    review: FinishViewModel,
    pulse: PulseViewModel? = null
) {
    training.finishTraining(
        title = getString(R.string.finish_workout_title),
        finishTime = System.currentTimeMillis(),
        durationSec = timer.elapsedSeconds.value,
        mood = review.mood.value.name.lowercase(),
        minBpm = pulse?.minBpm?.value,
        maxBpm = pulse?.maxBpm?.value,
        avgBpm = pulse?.avgBpm?.value
    )
}

internal fun Fragment.observeWorkoutSave(
    training: TrainingViewModel,
    timer: TrainingStatViewModel,
    render: (WorkoutSaveState) -> Unit
) {
    val destination = findNavController().currentDestination?.id
    val backBlocker = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = Unit
    }
    requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backBlocker)
    viewLifecycleOwner.lifecycleScope.launch {
        viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            training.saveState.collect { state ->
                backBlocker.isEnabled = state == WorkoutSaveState.Saving
                render(state)
                when (state) {
                    is WorkoutSaveState.Saved -> {
                        val nav = findNavController()
                        if (nav.currentDestination?.id == destination) {
                            timer.stopAndReset()
                            nav.navigate(R.id.navStats, null, NavOptions.Builder()
                                .setPopUpTo(R.id.home_graph, false)
                                .setLaunchSingleTop(true)
                                .build())
                        }
                    }
                    WorkoutSaveState.Failed -> Snackbar.make(requireView(), R.string.finish_save_error, Snackbar.LENGTH_LONG).show()
                    else -> Unit
                }
            }
        }
    }
}
