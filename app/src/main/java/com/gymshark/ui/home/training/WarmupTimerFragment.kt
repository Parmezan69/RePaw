package com.gymshark.ui.home.training

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.gymshark.R
import com.gymshark.databinding.FragmentWarmupTimerBinding
import com.gymshark.utils.BaseFragment
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.activityViewModel

class WarmupTimerFragment : BaseFragment<FragmentWarmupTimerBinding>(FragmentWarmupTimerBinding::inflate) {

    private val statVm: TrainingStatViewModel by activityViewModel()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener {
            it.pressPulse()
            findNavController().navigateUp()
        }

        binding.btnFive.setOnClickListener {
            it.pressPulse()
            statVm.setWarmupDuration(5 * 60L)
        }
        binding.btnEight.setOnClickListener {
            it.pressPulse()
            statVm.setWarmupDuration(8 * 60L)
        }
        binding.btnTen.setOnClickListener {
            it.pressPulse()
            statVm.setWarmupDuration(10 * 60L)
        }

        binding.btnStartPause.setOnClickListener {
            it.pressPulse()
            if (statVm.isWarmupRunning.value) {
                statVm.pauseWarmup()
            } else {
                statVm.startWarmup()
            }
        }

        binding.btnReset.setOnClickListener {
            it.pressPulse()
            statVm.resetWarmup()
        }

        binding.btnDone.setOnClickListener {
            it.pressPulse()
            statVm.completeWarmup()
            findNavController().navigateUp()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    statVm.warmupRemainingSeconds.collect { seconds ->
                        binding.tvTimer.text = seconds.formatTimer()
                    }
                }
                launch {
                    statVm.isWarmupRunning.collect { running ->
                        binding.btnStartPause.text = if (running) "Pause" else "Start"
                        binding.btnStartPause.setIconResource(
                            if (running) R.drawable.ic_pause else R.drawable.ic_play
                        )
                    }
                }
                launch {
                    statVm.warmupDurationSeconds.collect { duration ->
                        updatePresetState(duration)
                    }
                }
                launch {
                    statVm.isWarmupCompleted.collect { completed ->
                        binding.tvStatus.text = if (completed) {
                            "Warm-up complete. You can begin the main lift."
                        } else {
                            "Move with control. Keep this easy and useful."
                        }
                    }
                }
            }
        }
    }

    private fun updatePresetState(durationSeconds: Long) {
        val selected = R.drawable.bg_warmup_duration_selected
        val normal = R.drawable.bg_warmup_duration_chip

        binding.btnFive.setBackgroundResource(if (durationSeconds == 5 * 60L) selected else normal)
        binding.btnEight.setBackgroundResource(if (durationSeconds == 8 * 60L) selected else normal)
        binding.btnTen.setBackgroundResource(if (durationSeconds == 10 * 60L) selected else normal)

        val selectedText = ContextCompat.getColor(requireContext(), R.color.trainingOnAction)
        val normalText = ContextCompat.getColor(requireContext(), R.color.textSecondary)
        binding.btnFive.setTextColor(if (durationSeconds == 5 * 60L) selectedText else normalText)
        binding.btnEight.setTextColor(if (durationSeconds == 8 * 60L) selectedText else normalText)
        binding.btnTen.setTextColor(if (durationSeconds == 10 * 60L) selectedText else normalText)
    }

    private fun Long.formatTimer(): String {
        val minutes = this / 60L
        val seconds = this % 60L
        return "%02d:%02d".format(minutes, seconds)
    }

    private fun View.pressPulse() {
        animate().scaleX(0.97f).scaleY(0.97f).setDuration(80L).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
        }.start()
    }
}
