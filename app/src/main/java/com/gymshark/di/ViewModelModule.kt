package com.gymshark.di

import androidx.lifecycle.SavedStateHandle
import com.gymshark.ui.auth.AuthViewModel
import com.gymshark.ui.home.HomeViewModel
import com.gymshark.ui.home.meal.MealViewModel
import com.gymshark.ui.home.profile.PetLauncherIconController
import com.gymshark.ui.home.profile.ProfileViewModel
import com.gymshark.ui.home.profile.TrainingSetsViewModel
import com.gymshark.ui.home.pulse.PulseViewModel
import com.gymshark.ui.home.stats.viewmodel.StatsViewModel
import com.gymshark.ui.home.training.TrainingStatViewModel
import com.gymshark.ui.home.training.TrainingViewModel
import com.gymshark.ui.home.training.finish.FinishViewModel
import com.gymshark.ui.splash.SplashViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.androidx.viewmodel.dsl.viewModelOf
import org.koin.dsl.module

val viewModelModule = module {
    single { PetLauncherIconController(androidContext()) }

    //viewModel { AuthViewModel(get(), get()) }
    viewModelOf(::AuthViewModel)
    viewModel { HomeViewModel(get()) }

    viewModel { ProfileViewModel(get(), get(), get()) }

    viewModel { SplashViewModel(get(), get()) }

    viewModel {
        TrainingViewModel(
            trainingRepository = get(),
            userRepository = get(),
            exerciseRepository = get(),
            prefs = get()
        )
    }

    viewModel {
        TrainingSetsViewModel(
            get(),
            get(),
            get()
        )
    }

    viewModel { (handle: SavedStateHandle) ->
        TrainingSetsViewModel(
            userRepository = get(),
            savedStateHandle = handle,
            catalog = get()
        )
    }

    viewModel { TrainingStatViewModel(get()) }

    viewModel { FinishViewModel(get()) }

    viewModel { PulseViewModel(get()) }

    viewModel { StatsViewModel(get()) }

    viewModel { MealViewModel(get(), get()) }
}
