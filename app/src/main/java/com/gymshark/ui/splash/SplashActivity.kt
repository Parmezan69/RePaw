package com.gymshark.ui.splash

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import com.gymshark.R
import com.gymshark.databinding.ActivitySplashBinding
import com.gymshark.domain.models.ExerciseJson
import com.gymshark.ui.auth.AuthActivity
import com.gymshark.utils.BaseActivity
import com.gymshark.utils.Constants
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.InputStreamReader

class SplashActivity : BaseActivity<ActivitySplashBinding>(ActivitySplashBinding::inflate) {

    private val splashViewModel: SplashViewModel by viewModel()
    private var launchTime = 0L
    private var routingJob: Job? = null
    private var routed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showLauncherIcon()
        binding.root.doOnPreDraw {
            launchTime = SystemClock.elapsedRealtime()
            playEntranceAnimation()
            if (splashViewModel.saveExercise.value == true) checkTime()
        }
        observe()
        readAndInsertExercise()
    }

    private fun showLauncherIcon() {
        val launcher = packageManager.getLaunchIntentForPackage(packageName)?.component
        val icon = try {
            launcher?.let { packageManager.getActivityIcon(it) }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        binding.logo.setImageDrawable(icon ?: applicationInfo.loadIcon(packageManager))
    }

    private fun routeNext() {


        if (routed || isFinishing || isDestroyed) return
        routed = true

        startActivity(
            Intent(this, AuthActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
            )
        )
        finish()
    }

    private fun checkTime() {
        if (launchTime == 0L || routingJob != null) return
        routingJob = lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val elapsed = SystemClock.elapsedRealtime() - launchTime
                delay((Constants.SPLASH_DELAY_MS - elapsed).coerceAtLeast(0L))
                routeNext()
            }
        }
    }

    private fun readAndInsertExercise() {
        lifecycleScope.launch {
            val exercises = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                InputStreamReader(resources.openRawResource(R.raw.exercises)).use { reader ->
                    Gson().fromJson(reader, ExerciseJson::class.java)
                }
            }
            splashViewModel.saveAllExercise(exercises)
        }
    }

    private fun observe() {
        with(splashViewModel) {
            saveExercise.observe(this@SplashActivity) {
                if (it) {
                    checkTime()
                }
            }
        }
    }

    private fun playEntranceAnimation() = with(binding) {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return@with
        splashCard.alpha = 0f
        splashCard.translationY = 14.dp
        splashCard.scaleX = 0.97f
        splashCard.scaleY = 0.97f
        markContainer.alpha = 0f
        markContainer.scaleX = 0.9f
        markContainer.scaleY = 0.9f
        statusChip.alpha = 0f

        splashCard.animate()
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(260L)
            .start()

        markContainer.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setStartDelay(80L)
            .setDuration(220L)
            .start()

        statusChip.animate()
            .alpha(1f)
            .setStartDelay(140L)
            .setDuration(180L)
            .start()
    }

    private val Int.dp: Float
        get() = this * resources.displayMetrics.density

}
