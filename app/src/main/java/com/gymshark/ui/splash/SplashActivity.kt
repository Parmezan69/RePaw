package com.gymshark.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import com.gymshark.R
import com.gymshark.databinding.ActivitySplashBinding
import com.gymshark.domain.models.ExerciseJson
import com.gymshark.ui.auth.AuthActivity
import com.gymshark.utils.BaseActivity
import com.gymshark.utils.Constants
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.io.InputStreamReader

class SplashActivity : BaseActivity<ActivitySplashBinding>(ActivitySplashBinding::inflate) {

    private val splashViewModel: SplashViewModel by viewModel()
    private var launchTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launchTime = System.currentTimeMillis()
        playEntranceAnimation()
        observe()
        readAndInsertExercise()
    }

    private fun routeNext() {


        if (isFinishing || isDestroyed) return

        startActivity(
            Intent(this, AuthActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
            )
        )
        finish()
    }

    private fun checkTime() {
        val elapsed = System.currentTimeMillis() - launchTime
        val remainingDelay = Constants.SPLASH_DELAY_MS - elapsed
        if (remainingDelay > 0) {
            lifecycleScope.launch {
                delay(remainingDelay)
                routeNext()
            }
        } else {
            routeNext()
        }
    }

    private fun readAndInsertExercise() {
        val inputStream = resources.openRawResource(R.raw.exercises)
        val reader = InputStreamReader(inputStream)

        splashViewModel.saveAllExercise(Gson().fromJson(reader, ExerciseJson::class.java))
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
