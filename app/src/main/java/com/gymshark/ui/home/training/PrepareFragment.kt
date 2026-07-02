package com.gymshark.ui.home.training

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.gymshark.R
import com.gymshark.databinding.FragmentPrepareTrainBinding
import com.gymshark.utils.BaseFragment
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.activityViewModel

class PrepareFragment : BaseFragment<FragmentPrepareTrainBinding>(FragmentPrepareTrainBinding::inflate) {
    private val statVm: TrainingStatViewModel by activityViewModel()
    private val trainingVm: TrainingViewModel by activityViewModel()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        playIntro()

        binding.btnBack.setOnClickListener {
            it.pressPulse()
            findNavController().navigateUp()
        }

        binding.btnMore.setOnClickListener {
            it.pressPulse()
        }

        binding.btnWarmupTimer.setOnClickListener {
            it.pressPulse()
            findNavController().navigate(R.id.action_prepareFragment_to_warmupTimerFragment)
        }

        binding.btnStartWorkout.setOnClickListener {
            it.pressPulse()
            statVm.start()
            findNavController().navigate(R.id.trainingFragment)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    trainingVm.draft.collect { draft ->
                        binding.tvExerciseCount.text = draft.exercises.size.toString()
                        binding.tvSetCount.text = draft.exercises.sumOf { it.sets.size }.toString()
                        binding.tvMinutesCount.text = "55"
                    }
                }
                launch {
                    statVm.isWarmupCompleted.collect { completed ->
                        renderWarmupState(completed)
                    }
                }
            }
        }
    }

    private fun renderWarmupState(completed: Boolean) = with(binding) {
        val primary = ContextCompat.getColor(requireContext(), R.color.textPrimary)
        val secondary = ContextCompat.getColor(requireContext(), R.color.textSecondary)
        val disabled = ContextCompat.getColor(requireContext(), R.color.textDisabled)
        val action = ContextCompat.getColor(requireContext(), R.color.trainingAction)

        if (completed) {
            iconWarmup.setBackgroundResource(R.drawable.bg_prepare_step_done)
            tvWarmupTitle.setTextColor(primary)
            tvWarmupCtaText.text = "Review Warm-up Timer"
            lineFuture.setBackgroundColor(action)

            iconExecute.setBackgroundResource(R.drawable.bg_prepare_step_active)
            ivExecute.alpha = 1f
            tvExecuteTitle.setTextColor(primary)
            tvExecuteSubtitle.setTextColor(secondary)
        } else {
            iconWarmup.setBackgroundResource(R.drawable.bg_prepare_step_active)
            tvWarmupTitle.setTextColor(action)
            tvWarmupCtaText.text = "Launch Warm-up Timer"
            lineFuture.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.trainingOutline))

            iconExecute.setBackgroundResource(R.drawable.bg_prepare_step_disabled)
            ivExecute.alpha = 0.55f
            tvExecuteTitle.setTextColor(disabled)
            tvExecuteSubtitle.setTextColor(disabled)
        }
    }

    private fun playIntro() = with(binding) {
        listOf(
            btnBack,
            btnMore,
            tvTitle,
            tvSubtitle,
            statsRow,
            timeline,
            btnStartWorkout
        )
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
