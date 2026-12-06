package com.gymshark.ui.home.training

import android.os.Bundle
import android.animation.ValueAnimator
import android.widget.PopupMenu
import androidx.core.view.ViewCompat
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
    private val pulseVm: com.gymshark.ui.home.pulse.PulseViewModel by activityViewModel()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (resources.configuration.screenWidthDp < 400 && resources.configuration.fontScale > 1.3f) {
            binding.statsRow.orientation = android.widget.LinearLayout.VERTICAL
            for (index in 0 until binding.statsRow.childCount) {
                binding.statsRow.getChildAt(index).layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (8 * resources.displayMetrics.density).toInt() }
            }
        }

        listOf(binding.tvTitle, binding.tvPlanTitle, binding.tvWarmupTitle, binding.tvExecuteTitle).forEach {
            ViewCompat.setAccessibilityHeading(it, true)
        }
        playIntro()

        binding.btnBack.setOnClickListener {
            it.pressPulse()
            findNavController().navigateUp()
        }

        binding.btnMore.setOnClickListener { anchor ->
            PopupMenu(requireContext(), anchor).apply {
                menu.add(R.string.redesign_warmup_open).setOnMenuItemClickListener {
                    binding.btnWarmupTimer.performClick()
                    true
                }
                menu.add(R.string.redesign_back_to_plan).setOnMenuItemClickListener {
                    binding.btnBack.performClick()
                    true
                }
                show()
            }
        }

        binding.btnWarmupTimer.setOnClickListener {
            it.pressPulse()
            findNavController().navigate(R.id.action_prepareFragment_to_warmupTimerFragment)
        }

        binding.btnStartWorkout.setOnClickListener {
            it.pressPulse()
            trainingVm.beginSession()
            pulseVm.reset()
            statVm.start()
            findNavController().navigate(R.id.trainingFragment)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    trainingVm.draft.collect { draft ->
                        binding.tvExerciseCount.text = draft.exercises.size.toString()
                        binding.tvSetCount.text = draft.exercises.sumOf { it.sets.size }.toString()
                        binding.tvMinutesCount.setText(R.string.redesign_live)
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
        val primary = ContextCompat.getColor(requireContext(), R.color.repaw_text)
        val secondary = ContextCompat.getColor(requireContext(), R.color.repaw_text_secondary)
        val action = ContextCompat.getColor(requireContext(), R.color.repaw_primary)

        if (completed) {
            iconWarmup.setBackgroundResource(R.drawable.repaw_redesign_step_complete)
            tvWarmupTitle.setTextColor(primary)
            tvWarmupCtaText.setText(R.string.redesign_warmup_review)
            lineFuture.setBackgroundColor(action)

            iconExecute.setBackgroundResource(R.drawable.repaw_redesign_step_complete)
            ivExecute.alpha = 1f
            tvExecuteTitle.setTextColor(primary)
            tvExecuteSubtitle.setTextColor(secondary)
        } else {
            iconWarmup.setBackgroundResource(R.drawable.repaw_redesign_step_complete)
            tvWarmupTitle.setTextColor(action)
            tvWarmupCtaText.setText(R.string.redesign_warmup_open)
            lineFuture.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.repaw_outline))

            iconExecute.setBackgroundResource(R.drawable.repaw_redesign_step)
            ivExecute.alpha = 1f
            tvExecuteTitle.setTextColor(primary)
            tvExecuteSubtitle.setTextColor(secondary)
        }
    }

    private fun playIntro() = with(binding) {
        if (!ValueAnimator.areAnimatorsEnabled()) return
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
