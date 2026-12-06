package com.gymshark.ui.home.training.finish

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.gymshark.R
import com.gymshark.databinding.FragmentFinishBinding
import com.gymshark.ui.home.training.TrainingViewModel
import com.gymshark.ui.home.training.TrainingStatViewModel
import com.gymshark.ui.home.training.WorkoutSaveState
import com.gymshark.utils.BaseFragment
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.activityViewModel

class FinishFragment : BaseFragment<FragmentFinishBinding>(FragmentFinishBinding::inflate) {

    private val finishVm: FinishViewModel by activityViewModel()
    private val trainingVm: TrainingViewModel by activityViewModel()
    private val statVm: TrainingStatViewModel by activityViewModel()
    private val pulseVm: com.gymshark.ui.home.pulse.PulseViewModel by activityViewModel()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        playIntro()

        binding.btnBack.setOnClickListener {
            it.pressPulse()
            findNavController().navigateUp()
        }

        binding.btnBad.setOnClickListener { selectMood(Mood.BAD, it) }
        binding.btnNeutral.setOnClickListener { selectMood(Mood.NEUTRAL, it) }
        binding.btnGood.setOnClickListener { selectMood(Mood.GOOD, it) }
        binding.btnAmazing.setOnClickListener { selectMood(Mood.AMAZING, it) }
        binding.btnContinue.setOnClickListener {
            it.pressPulse()
            findNavController().navigate(R.id.pulseFragment)
        }
        binding.btnSaveWorkout.setOnClickListener {
            saveWorkout(trainingVm, statVm, finishVm, pulseVm)
        }
        observeWorkoutSave(trainingVm, statVm) { state ->
            val saving = state == WorkoutSaveState.Saving
            binding.btnSaveWorkout.isEnabled = !saving
            binding.btnSaveWorkout.setText(if (saving) R.string.finish_saving else R.string.finish_save_workout)
            binding.btnContinue.isEnabled = !saving
            binding.btnBack.isEnabled = !saving
            listOf(binding.btnBad, binding.btnNeutral, binding.btnGood, binding.btnAmazing).forEach { it.isEnabled = !saving }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                finishVm.mood.collect { mood ->
                    renderMood(mood)
                }
            }
        }
    }

    private fun selectMood(mood: Mood, view: View) {
        view.pressPulse()
        finishVm.selectMood(mood)
    }

    private fun renderMood(selected: Mood) = with(binding) {
        val buttons = mapOf(
            Mood.BAD to btnBad,
            Mood.NEUTRAL to btnNeutral,
            Mood.GOOD to btnGood,
            Mood.AMAZING to btnAmazing
        )
        buttons.forEach { (mood, button) ->
            button.applyMoodState(mood == selected)
        }
        tvSelectedMood.text = getString(R.string.finish_selected_mood, selected.label)
    }

    private val Mood.label: String
        get() = when (this) {
            Mood.BAD -> getString(R.string.finish_mood_hard)
            Mood.NEUTRAL -> getString(R.string.finish_mood_steady)
            Mood.GOOD -> getString(R.string.finish_mood_strong)
            Mood.AMAZING -> getString(R.string.finish_mood_peak)
        }

    private fun MaterialButton.applyMoodState(selected: Boolean) {
        val context = requireContext()
        val surface = ContextCompat.getColor(context, R.color.repaw_surface)
        val selectedColor = ContextCompat.getColor(context, R.color.repaw_primary)
        val stroke = ContextCompat.getColor(context, R.color.repaw_outline)
        val actionText = ContextCompat.getColor(context, R.color.repaw_primary)
        val selectedText = ContextCompat.getColor(context, R.color.repaw_on_primary)

        isChecked = selected
        isSelected = selected
        androidx.core.view.ViewCompat.setStateDescription(this, getString(if (selected) R.string.finish_selected else R.string.finish_not_selected))
        backgroundTintList = ColorStateList.valueOf(if (selected) selectedColor else surface)
        strokeColor = ColorStateList.valueOf(if (selected) selectedColor else stroke)
        setTextColor(if (selected) selectedText else actionText)
        animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(160L)
            .start()
    }

    private fun playIntro() = with(binding) {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return@with
        listOf(btnBack, tvKicker, tvTitle, tvSubtitle, moodGrid, cardNext, btnSaveWorkout, btnContinue)
            .forEachIndexed { index, target ->
                target.alpha = 0f
                target.translationY = 24f
                target.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(index * 55L)
                    .setDuration(260L)
                    .start()
            }
    }

    private fun View.pressPulse() {
        animate().scaleX(0.97f).scaleY(0.97f).setDuration(80L).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
        }.start()
    }
}
