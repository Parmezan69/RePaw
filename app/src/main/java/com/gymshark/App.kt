package com.gymshark

import android.app.Application
import com.gymshark.di.appModule
import com.gymshark.di.databaseModule
import com.gymshark.di.exercisesModule
import com.gymshark.di.firebaseModule
import com.gymshark.di.networkModule
import com.gymshark.di.prefsModule
import com.gymshark.di.repositoryModule
import com.gymshark.di.viewModelModule
import com.gymshark.ui.home.profile.PetLauncherIconController
import com.gymshark.ui.home.profile.ProfileCompanionStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin


class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val koinApplication = startKoin {
            androidContext(this@App)
            modules(
                firebaseModule, repositoryModule, viewModelModule, databaseModule, appModule,
                exercisesModule, networkModule, prefsModule
            )
        }

        val koin = koinApplication.koin
        val companionStore = ProfileCompanionStore(koin.get())
        koin.get<PetLauncherIconController>().sync(companionStore.assignedCompanion())
    }
}
