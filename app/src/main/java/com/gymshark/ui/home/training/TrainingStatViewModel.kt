package com.gymshark.ui.home.training

import android.app.Application
import android.content.Intent
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gymshark.service.timer.TrainingTimerService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TrainingStatViewModel(app: Application) : AndroidViewModel(app) {

    companion object {
        private const val DEFAULT_WARMUP_SECONDS = 5 * 60L
    }

    val elapsedSeconds = TrainingTimerService.elapsedSeconds
    val isRunning = TrainingTimerService.isRunning
    private val _startTime = MutableStateFlow<Long?>(null)
    val startTime = _startTime.asStateFlow()

    private val _warmupDurationSeconds = MutableStateFlow(DEFAULT_WARMUP_SECONDS)
    val warmupDurationSeconds = _warmupDurationSeconds.asStateFlow()
    private val _warmupRemainingSeconds = MutableStateFlow(DEFAULT_WARMUP_SECONDS)
    val warmupRemainingSeconds = _warmupRemainingSeconds.asStateFlow()
    private val _isWarmupRunning = MutableStateFlow(false)
    val isWarmupRunning = _isWarmupRunning.asStateFlow()
    private val _isWarmupCompleted = MutableStateFlow(false)
    val isWarmupCompleted = _isWarmupCompleted.asStateFlow()
    private var warmupJob: Job? = null

    fun start() {
        if (_startTime.value == null) {
            _startTime.value = System.currentTimeMillis()
        }
        send("START")
    }
    fun pause() = send("PAUSE")
    fun stop() = send("STOP")

    fun setWarmupDuration(seconds: Long) {
        if (_isWarmupRunning.value) return
        val sanitized = seconds.coerceAtLeast(60L)
        _warmupDurationSeconds.value = sanitized
        _warmupRemainingSeconds.value = sanitized
        _isWarmupCompleted.value = false
    }

    fun startWarmup() {
        if (_isWarmupRunning.value || _isWarmupCompleted.value) return
        if (_warmupRemainingSeconds.value <= 0L) {
            _warmupRemainingSeconds.value = _warmupDurationSeconds.value
        }

        _isWarmupRunning.value = true
        warmupJob?.cancel()
        warmupJob = viewModelScope.launch {
            while (_isWarmupRunning.value && _warmupRemainingSeconds.value > 0L) {
                delay(1000L)
                val next = (_warmupRemainingSeconds.value - 1L).coerceAtLeast(0L)
                _warmupRemainingSeconds.value = next
                if (next == 0L) {
                    completeWarmup()
                }
            }
        }
    }

    fun pauseWarmup() {
        _isWarmupRunning.value = false
        warmupJob?.cancel()
    }

    fun resetWarmup() {
        pauseWarmup()
        _warmupRemainingSeconds.value = _warmupDurationSeconds.value
        _isWarmupCompleted.value = false
    }

    fun completeWarmup() {
        warmupJob?.cancel()
        _isWarmupRunning.value = false
        _warmupRemainingSeconds.value = 0L
        _isWarmupCompleted.value = true
    }

    private fun send(action: String) {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, TrainingTimerService::class.java).apply {
            this.action = action
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(intent)
        } else {
            ctx.startService(intent)
        }
    }
    fun stopAndReset(): Pair<Long?, Long> {
        val st = _startTime.value
        val durationSec = elapsedSeconds.value

        stop()
        _startTime.value = null
        TrainingTimerService.elapsedSeconds.value = 0L
        TrainingTimerService.isRunning.value = false

        return st to durationSec
    }

    override fun onCleared() {
        warmupJob?.cancel()
        super.onCleared()
    }
}
