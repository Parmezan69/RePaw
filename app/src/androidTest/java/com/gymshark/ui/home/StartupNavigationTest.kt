package com.gymshark.ui.home

import android.content.Context
import android.view.MotionEvent
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.R
import com.gymshark.ui.auth.AuthActivity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartupNavigationTest {
    @Test fun splashUsesTheCurrentLauncherIconIncludingPetAliases() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val controller = com.gymshark.ui.home.profile.PetLauncherIconController(context)
        val aliases = context.packageManager.getPackageInfo(context.packageName,
            android.content.pm.PackageManager.GET_ACTIVITIES or android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS)
            .activities.orEmpty().filter { it.name.startsWith("${context.packageName}.launcher.") }
            .associate { android.content.ComponentName(context.packageName, it.name) to
                context.packageManager.getComponentEnabledSetting(android.content.ComponentName(context.packageName, it.name)) }
        fun render(drawable: android.graphics.drawable.Drawable): android.graphics.Bitmap {
            val copy = drawable.constantState!!.newDrawable(context.resources).mutate()
            return android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.ARGB_8888).also {
                copy.setBounds(0, 0, 128, 128)
                copy.draw(android.graphics.Canvas(it))
            }
        }
        try {
            for ((pet, icon) in listOf(null to R.mipmap.ic_launcher,
                com.gymshark.ui.home.profile.AnimalCompanionCatalog.byId("fox") to R.mipmap.ic_launcher_pet_fox)) {
                controller.sync(pet)
                ActivityScenario.launch(com.gymshark.ui.splash.SplashActivity::class.java).use { scenario ->
                    fun checkIcon(activity: com.gymshark.ui.splash.SplashActivity) {
                        val actual = render(activity.findViewById<android.widget.ImageView>(R.id.logo).drawable)
                        val expected = render(context.getDrawable(icon)!!)
                        org.junit.Assert.assertTrue("Splash icon did not match ${pet?.id ?: "default"}", expected.sameAs(actual))
                        actual.recycle(); expected.recycle()
                    }
                    scenario.onActivity(::checkIcon)
                    scenario.recreate()
                    scenario.onActivity(::checkIcon)
                    Thread.sleep(500)
                    scenario.onActivity { activity ->
                        val view = activity.window.decorView
                        val bitmap = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
                        view.draw(android.graphics.Canvas(bitmap))
                        java.io.File(activity.getExternalFilesDir(null), "splash-${pet?.id ?: "default"}.png")
                            .outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                        bitmap.recycle()
                    }
                }
            }
        } finally {
            aliases.forEach { (alias, state) -> context.packageManager.setComponentEnabledSetting(
                alias, state, android.content.pm.PackageManager.DONT_KILL_APP) }
        }
    }

    @Test fun splashRemainsVisibleForTwoSecondsAfterRecreation() {
        val monitor = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
        val finished = java.util.concurrent.CountDownLatch(1)
        val firstFrames = java.util.IdentityHashMap<android.app.Activity, Long>()
        var visibleDuration = 0L
        var created = 0
        val callback = androidx.test.runner.lifecycle.ActivityLifecycleCallback { activity, stage ->
            if (activity is com.gymshark.ui.splash.SplashActivity) {
                if (stage == androidx.test.runner.lifecycle.Stage.CREATED) {
                    created++
                    val observer = activity.window.decorView.viewTreeObserver
                    observer.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                        override fun onPreDraw(): Boolean {
                            activity.window.decorView.viewTreeObserver.removeOnPreDrawListener(this)
                            firstFrames[activity] = android.os.SystemClock.elapsedRealtime()
                            return true
                        }
                    })
                } else if (stage == androidx.test.runner.lifecycle.Stage.DESTROYED && !activity.isChangingConfigurations) {
                    firstFrames[activity]?.let { visibleDuration = android.os.SystemClock.elapsedRealtime() - it }
                    finished.countDown()
                }
            }
        }
        monitor.addLifecycleCallback(callback)
        try {
            ActivityScenario.launch(com.gymshark.ui.splash.SplashActivity::class.java).use { scenario ->
                scenario.recreate()
                org.junit.Assert.assertTrue("Splash did not route", finished.await(15, java.util.concurrent.TimeUnit.SECONDS))
                org.junit.Assert.assertTrue("No recreated splash was observed", created >= 2)
                // Timestamped at the first frame, independent of time spent inside ActivityScenario.
                org.junit.Assert.assertTrue("Splash was visible for only $visibleDuration ms", visibleDuration >= 1990)
            }
        } finally {
            monitor.removeLifecycleCallback(callback)
        }
    }

    @Test fun homeTabReturnsAfterProgrammaticProfileAndSavedTabStack() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.hideCoachMarkTour()
                val controller = (activity.supportFragmentManager
                    .findFragmentById(R.id.nav_host) as NavHostFragment).navController
                val nav = activity.findViewById<android.view.View>(R.id.morphingBottomNav)
                fun tap(index: Int) {
                    val time = android.os.SystemClock.uptimeMillis()
                    val x = nav.width * (index + 0.5f) / 4f
                    for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                        MotionEvent.obtain(time, time, action, x, nav.height / 2f, 0).let {
                            nav.dispatchTouchEvent(it)
                            it.recycle()
                        }
                    }
                }
                controller.navigate(R.id.action_navHome_to_navProfile)
                tap(1) // Save a stack containing the programmatically opened profile.
                tap(0)
                assertEquals(R.id.navHome, controller.currentDestination?.id)
                controller.navigate(R.id.action_navHome_to_navProfile)
                tap(0)
                assertEquals(R.id.navHome, controller.currentDestination?.id)
            }
        }
    }

    @Test fun completedIntroductionOpensLoginAndSurvivesRecreation() {
        org.junit.Assume.assumeTrue("Login routing requires a signed-out test device",
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("onboarding", Context.MODE_PRIVATE)
        val existed = prefs.contains("completed")
        val previous = prefs.getBoolean("completed", false)
        try {
            prefs.edit().putBoolean("completed", true).commit()
            ActivityScenario.launch<AuthActivity>(AuthActivity.intentLogin(context)).use { scenario ->
                fun assertLogin() = scenario.onActivity {
                    val controller = (it.supportFragmentManager
                        .findFragmentById(R.id.authNavHost) as NavHostFragment).navController
                    assertEquals(R.id.loginFragment, controller.currentDestination?.id)
                }
                assertLogin()
                scenario.recreate()
                assertLogin()
            }
        } finally {
            prefs.edit().apply {
                if (existed) putBoolean("completed", previous) else remove("completed")
            }.commit()
        }
    }
}
