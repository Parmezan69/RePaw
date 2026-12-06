package com.gymshark.ui.home.pulse

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.gymshark.R
import com.gymshark.databinding.FragmentPulseBinding
import com.gymshark.ui.home.pulse.heartrate.CameraService
import com.gymshark.ui.home.pulse.heartrate.OutputAnalyzer
import com.gymshark.ui.home.training.TrainingStatViewModel
import com.gymshark.ui.home.training.TrainingViewModel
import com.gymshark.ui.home.training.WorkoutSaveState
import com.gymshark.ui.home.training.finish.FinishViewModel
import com.gymshark.ui.home.training.finish.observeWorkoutSave
import com.gymshark.ui.home.training.finish.saveWorkout
import com.gymshark.utils.BaseFragment
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import kotlin.math.roundToInt

class PulseFragment : BaseFragment<FragmentPulseBinding>(FragmentPulseBinding::inflate) {
    private val trainingVm: TrainingViewModel by activityViewModel()
    private val finishVm: FinishViewModel by activityViewModel()
    private val pulseVm: PulseViewModel by activityViewModel()
    private val statVm: TrainingStatViewModel by activityViewModel()
    private var cameraService: CameraService? = null
    private var analyzer: OutputAnalyzer? = null
    private var isMeasuring = false
    private var permissionPending = false
    private var hintResource: Int? = null
    private var progress = 0

    companion object {
        const val MESSAGE_UPDATE_REALTIME = 1
        const val MESSAGE_UPDATE_FINAL = 2
        const val MESSAGE_CAMERA_NOT_AVAILABLE = 3
        const val MESSAGE_PROGRESS = 4
    }

    private val mainHandler = Handler(Looper.getMainLooper()) { message ->
        if (_binding == null || !isMeasuring) return@Handler true
        when (message.what) {
            MESSAGE_UPDATE_REALTIME -> {
                binding.tvSignalWaiting.isVisible = false
            }
            MESSAGE_PROGRESS -> {
                progress = message.obj as? Int ?: 0
                binding.measurementProgress.setProgressCompat(progress, false)
                if (progress > 24) {
                    binding.tvSignalWaiting.isVisible = false
                    binding.graphTextureView.alpha = 1f
                }
            }
            MESSAGE_UPDATE_FINAL -> {
                val reading = (message.obj as? Number)?.toFloat()
                if (reading != null && reading.isFinite() && reading > 40f) {
                    pulseVm.addMeasurement(reading.roundToInt())
                    stopMeasurement()
                } else stopMeasurement(R.string.pulse_new_camera_error)
                render()
            }
            MESSAGE_CAMERA_NOT_AVAILABLE -> {
                stopMeasurement(R.string.pulse_new_camera_error)
                render()
            }
        }
        true
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionPending = false
        if (_binding != null && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
            trainingVm.saveState.value != WorkoutSaveState.Saving && trainingVm.saveState.value !is WorkoutSaveState.Saved) {
            if (granted) startMeasurement() else {
                hintResource = R.string.pulse_new_permission_denied
                render()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ViewCompat.setAccessibilityHeading(binding.tvTitle, true)
        val footerBottom = binding.actionRow.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val navigation = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            binding.actionRow.setPadding(binding.actionRow.paddingLeft, binding.actionRow.paddingTop,
                binding.actionRow.paddingRight, footerBottom + navigation)
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
        binding.cameraFrame.clipToOutline = true
        binding.signalFrame.clipToOutline = true
        cameraService = CameraService(requireActivity(), mainHandler)
        binding.metricMin.tvLabel.setText(R.string.pulse_min)
        binding.metricAvg.tvLabel.setText(R.string.pulse_avg)
        binding.metricMax.tvLabel.setText(R.string.pulse_max)
        // At larger font sizes each reading gets its own full-width row.
        if (resources.configuration.fontScale > 1.3f) {
            binding.metricRow.orientation = android.widget.LinearLayout.VERTICAL
            listOf(binding.metricMin.root, binding.metricAvg.root, binding.metricMax.root).forEach {
                it.layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 }
            }
        }
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnStart.setOnClickListener {
            if (isMeasuring) { stopMeasurement(); render() }
            else startMeasurementWithPermission()
        }
        binding.btnFinish.setOnClickListener {
            stopMeasurement()
            saveWorkout(trainingVm, statVm, finishVm, pulseVm)
            render()
        }
        observeWorkoutSave(trainingVm, statVm) { render() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                pulseVm.avgBpm.collect { render() }
            }
        }
        render()
    }

    private fun startMeasurementWithPermission() {
        if (permissionPending) return
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startMeasurement()
        } else {
            permissionPending = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
            render()
        }
    }

    private fun startMeasurement() {
        if (isMeasuring || _binding == null) return
        val texture = binding.textureView2
        val surface = texture.surfaceTexture
        if (!texture.isAvailable || surface == null) {
            hintResource = R.string.pulse_camera_preparing
            render()
            return
        }
        hintResource = null
        isMeasuring = true
        progress = 0
        analyzer = OutputAnalyzer(requireContext(), binding.graphTextureView, mainHandler)
        render()
        cameraService?.start(surface) {
            if (_binding != null && isMeasuring) analyzer?.measurePulse(texture, cameraService!!)
        }
    }

    private fun stopMeasurement(message: Int? = null) {
        isMeasuring = false
        analyzer?.stop()
        analyzer = null
        cameraService?.stop()
        mainHandler.removeCallbacksAndMessages(null)
        hintResource = message
    }

    private fun render() {
        if (_binding == null) return
        with(binding) {
            val avg = pulseVm.avgBpm.value
            val hasReading = avg != null
            val saving = trainingVm.saveState.value == WorkoutSaveState.Saving
            tvResult.isVisible = hasReading
            tvUnit.isVisible = hasReading
            tvResult.text = avg?.toString() ?: getString(R.string.pulse_empty_value)
            tvResult.contentDescription = avg?.let { getString(R.string.pulse_sample_value, it) }
                ?: getString(R.string.pulse_ready)
            tvStatus.setText(when {
                isMeasuring -> R.string.pulse_status_measuring
                hintResource != null -> R.string.pulse_status_retry
                hasReading -> R.string.pulse_status_captured
                else -> R.string.pulse_status_ready
            })
            tvHint.setText(hintResource ?: when {
                isMeasuring -> R.string.pulse_new_measuring_hint
                hasReading -> R.string.pulse_new_captured_hint
                else -> R.string.pulse_new_ready_hint
            })
            metricRow.isVisible = hasReading
            metricMin.tvValue.text = pulseVm.minBpm.value?.toString() ?: getString(R.string.pulse_empty_value)
            metricAvg.tvValue.text = avg?.toString() ?: getString(R.string.pulse_empty_value)
            metricMax.tvValue.text = pulseVm.maxBpm.value?.toString() ?: getString(R.string.pulse_empty_value)
            measurementProgress.isVisible = isMeasuring
            graphTextureView.alpha = if (progress > 24) 1f else 0f
            measurementProgress.setProgressCompat(progress, false)
            heartView.setMeasuring(isMeasuring)
            btnBack.isEnabled = !saving
            btnStart.isEnabled = !saving && !permissionPending
            btnFinish.isEnabled = !saving
            btnStart.setText(when {
                isMeasuring -> R.string.pulse_cancel_measurement
                hasReading -> R.string.pulse_measure_again
                else -> R.string.pulse_start_reading
            })
            btnFinish.setText(when {
                saving -> R.string.finish_saving
                hasReading -> R.string.pulse_save_with
                else -> R.string.pulse_save_without
            })
            // The next useful action gets visual priority after a successful reading.
            val primary = ContextCompat.getColor(requireContext(), R.color.repaw_primary_button)
            val container = ContextCompat.getColor(requireContext(), R.color.repaw_primary_container)
            val onPrimary = ContextCompat.getColor(requireContext(), R.color.repaw_on_primary)
            val primaryText = ContextCompat.getColor(requireContext(), R.color.repaw_primary)
            btnStart.backgroundTintList = ColorStateList.valueOf(if (hasReading) container else primary)
            btnStart.setTextColor(if (hasReading) primaryText else onPrimary)
            btnStart.iconTint = ColorStateList.valueOf(if (hasReading) primaryText else onPrimary)
            btnFinish.backgroundTintList = ColorStateList.valueOf(if (hasReading) primary else container)
            btnFinish.setTextColor(if (hasReading) onPrimary else primaryText)
        }
    }

    override fun onResume() { super.onResume(); binding.heartView.setMotionEnabled(true) }
    override fun onPause() {
        val interrupted = isMeasuring
        stopMeasurement(if (interrupted) R.string.pulse_new_interrupted else hintResource)
        binding.heartView.setMotionEnabled(false)
        render()
        super.onPause()
    }
    override fun onDestroyView() {
        stopMeasurement()
        cameraService = null
        super.onDestroyView()
    }
}
