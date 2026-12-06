package com.gymshark.ui.home

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.action.ViewActions.swipeUp
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.gymshark.data.db.entity.UserEntity
import com.gymshark.data.user.UserRepository
import com.gymshark.domain.models.Pentagon
import com.gymshark.domain.models.Series
import com.gymshark.ui.home.onboarding.FirstUserTourStep
import com.gymshark.ui.home.onboarding.FirstUserTourStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import com.gymshark.R
import androidx.navigation.fragment.NavHostFragment
import android.widget.ScrollView
import androidx.core.widget.NestedScrollView
import com.gymshark.ui.auth.AuthActivity
import java.io.File
import java.time.LocalDate
import com.gymshark.domain.models.DaySlot
import com.gymshark.domain.models.MuscleRegion
import androidx.lifecycle.ViewModelProvider
import com.gymshark.ui.home.training.TrainingViewModel
import com.gymshark.ui.home.training.ExerciseActionsBottomSheet
import com.gymshark.utils.theme.ThemeModeStore
import com.gymshark.utils.theme.AppThemeMode

/** Destructive fixture; run only on the user-authorized disposable emulator. */
@RunWith(AndroidJUnit4::class)
class FirstUserTourFlowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs: SharedPreferences get() = GlobalContext.get().get()
    private val store get() = FirstUserTourStore(prefs)

    @Before fun seedDisposableProfile() {
        val qemu = ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand("getprop ro.kernel.qemu")
        ).bufferedReader().use { it.readText().trim() }
        check(qemu == "1") { "This fixture must never run on a physical device" }
        check(InstrumentationRegistry.getArguments().getString("disposable") == "true") {
            "Pass -e disposable true only on an authorized disposable emulator"
        }
        InstrumentationRegistry.getArguments().getString("auditTheme")?.let {
            val mode = AppThemeMode.valueOf(it)
            ThemeModeStore.save(instrumentation.targetContext, mode)
            instrumentation.runOnMainSync { ThemeModeStore.apply(mode) }
        }
        prefs.edit().remove("first_user_tour_step").remove("first_user_tour_completed").commit()
        runBlocking {
            val repo = GlobalContext.get().get<UserRepository>()
            repo.upsert(UserEntity("flow-audit", "Audit athlete", 28, true, 75f, 175,
                0, 0, 0, Pentagon(0,0,0,0,0), Series(0,0,0L)))
            repo.setCurrentUserId("flow-audit")
        }
    }

    private fun descendants(view: View): List<View> = listOf(view) +
        if (view is ViewGroup) (0 until view.childCount).flatMap { descendants(view.getChildAt(it)) } else emptyList()

    private fun awaitStep(scenario: ActivityScenario<HomeActivity>, step: FirstUserTourStep) {
        var found = false
        repeat(100) {
            if (!found) {
                scenario.onActivity { activity ->
                    found = descendants(activity.window.decorView).filterIsInstance<TextView>().any {
                        it.isShown && it.text.toString() == "${step.index + 1} / ${FirstUserTourStep.total}"
                    }
                }
                if (!found) Thread.sleep(100)
            }
        }
        assertTrue("Missing tour step $step; stored=${store.currentStep()}", found)
    }

    private fun onResumedHome(block: (HomeActivity) -> Unit) {
        instrumentation.runOnMainSync {
            block(ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<HomeActivity>().single())
        }
    }

    @Suppress("UNUSED_PARAMETER")
    private fun <T : android.app.Activity> snapshot(scenario: ActivityScenario<T>, name: String) {
        var target: File? = null
        // ActivityScenario.onActivity waits for global idleness. A continuous
        // pulse animation need not become idle to capture its composed frame.
        instrumentation.runOnMainSync {
            val activity = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).single()
            val config = activity.resources.configuration
            val folder = File(activity.getExternalFilesDir(null),
                "flow-audit/${config.screenWidthDp}x${config.screenHeightDp}-font${config.fontScale}" +
                    if (ThemeModeStore.current(activity) == AppThemeMode.Light) "-light" else "").apply { mkdirs() }
            target = File(folder, "$name.png")
        }
        // Capture the composed display, including SurfaceView/camera and IME.
        var captured: Bitmap? = null
        repeat(10) {
            if (captured == null) {
                captured = instrumentation.uiAutomation.takeScreenshot()
                if (captured == null) Thread.sleep(200)
            }
        }
        val bitmap = checkNotNull(captured) { "Compositor did not provide a screenshot" }
        target!!.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    @Test fun allThirteenStepsSurviveRecreationAndPreviousThenPersistCompletion() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            for (step in FirstUserTourStep.entries) {
                awaitStep(scenario, step)
                snapshot(scenario, "tour-${step.index + 1}")
                scenario.recreate()
                awaitStep(scenario, step)
                if (step.index > 0) {
                    onView(withText("Previous")).perform(scrollTo(), click())
                    awaitStep(scenario, FirstUserTourStep.entries[step.index - 1])
                    onView(withText("Next")).perform(scrollTo(), click())
                    awaitStep(scenario, step)
                }
                onView(withText(if (step == FirstUserTourStep.HomeStartWorkout) "Finish" else "Next"))
                    .perform(scrollTo(), click())
            }
            assertTrue(store.isCompleted())
            scenario.recreate()
            instrumentation.waitForIdleSync()
            assertTrue(store.isCompleted())
        }
        runBlocking {
            val user = GlobalContext.get().get<UserRepository>().getById("flow-audit")!!
            assertEquals(3, user.trainingSlots.size)
            assertTrue(user.trainingSlots.any { it.types.isNotEmpty() })
        }
    }

    @Test fun skipPersistsAfterRecreation() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            awaitStep(scenario, FirstUserTourStep.HomeProfileTab)
            onView(withText("Skip")).perform(scrollTo(), click())
            assertTrue(store.isCompleted())
            scenario.recreate()
            instrumentation.waitForIdleSync()
            assertTrue(store.isCompleted())
        }
    }

    @Test fun screenInventory() {
        store.complete()
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            val screens = listOf(
                "home" to R.id.navHome, "profile" to R.id.navProfile,
                "settings" to R.id.profileSettingsFragment, "plan" to R.id.trainingPlanEditorFragment,
                "stats" to R.id.navStats, "nutrition" to R.id.prepareMealFragment,
                "prepare" to R.id.prepareFragment, "warmup" to R.id.warmupTimerFragment,
                "training" to R.id.trainingFragment, "finish" to R.id.finishFragment,
                "pulse" to R.id.pulseFragment, "scanner" to R.id.navMeal
            )
            for ((name, id) in screens) {
                onResumedHome { activity ->
                    val nav = (activity.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                    if (nav.currentDestination?.id != id) nav.navigate(id)
                }
                Thread.sleep(900)
                // Pulse has a continuous animation; global queue idleness is
                // not a readiness condition for an otherwise interactive screen.
                snapshot(scenario, "screen-$name")
                onResumedHome { activity ->
                    descendants(activity.window.decorView).firstOrNull {
                        it.isShown && (it is ScrollView || it is NestedScrollView)
                    }?.let {
                        when (it) {
                            is ScrollView -> it.fullScroll(View.FOCUS_DOWN)
                            is NestedScrollView -> it.fullScroll(View.FOCUS_DOWN)
                        }
                    }
                }
                Thread.sleep(400)
                snapshot(scenario, "screen-$name-bottom")
                if (name == "settings") {
                    for ((section, button) in listOf("days" to R.id.tabDays, "weight" to R.id.tabWeight)) {
                        scenario.onActivity { it.findViewById<View>(button).performClick() }
                        Thread.sleep(300)
                        snapshot(scenario, "screen-settings-$section")
                    }
                }
                if (name == "nutrition") {
                    scenario.onActivity { it.findViewById<View>(R.id.btnEditGoals).performClick() }
                    Thread.sleep(300)
                    snapshot(scenario, "nutrition-goals")
                    onView(withId(R.id.nutritionGoalsScroll)).perform(swipeUp(), swipeUp())
                    snapshot(scenario, "nutrition-goals-bottom")
                    onView(withId(R.id.btnCancelGoals)).perform(click())
                    scenario.onActivity { it.findViewById<View>(R.id.btnAddManual).performClick() }
                    Thread.sleep(300)
                    snapshot(scenario, "nutrition-manual")
                    scenario.recreate()
                    Thread.sleep(300)
                    snapshot(scenario, "nutrition-manual-recreated")
                }
            }
        }
    }

    @Test fun introductionAndAuthScreens() {
        instrumentation.targetContext.getSharedPreferences("onboarding", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("completed", false).commit()
        ActivityScenario.launch(AuthActivity::class.java).use { scenario ->
            repeat(3) { page ->
                Thread.sleep(400)
                snapshot(scenario, "intro-${page + 1}")
                scenario.onActivity { it.findViewById<View>(R.id.btnOnboardingPrimary).performClick() }
            }
            Thread.sleep(500)
            snapshot(scenario, "auth-login")
            scenario.onActivity { it.findViewById<View>(R.id.btnLogin).performClick() }
            snapshot(scenario, "auth-login-validation")
            scenario.onActivity { activity ->
                val field = activity.findViewById<View>(R.id.etEmail)
                field.requestFocus()
                (activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                    .showSoftInput(field, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            }
            Thread.sleep(500)
            snapshot(scenario, "auth-login-keyboard")
            androidx.test.espresso.Espresso.closeSoftKeyboard()
            scenario.onActivity {
                it.findViewById<View>(R.id.tvToRegister).performClick()
            }
            Thread.sleep(400)
            snapshot(scenario, "auth-register")
            scenario.recreate()
            snapshot(scenario, "auth-register-recreated")
        }
    }

    @Test fun populatedPlanAndWorkout() {
        store.complete()
        runBlocking {
            val repo = GlobalContext.get().get<UserRepository>()
            val today = LocalDate.now().dayOfWeek
            repo.setTrainingSlots("flow-audit", (0L..2L).map { offset ->
                val day = today.plus(offset)
                DaySlot(day.value.toLong(), day, listOf(MuscleRegion.CHEST.storageName))
            })
        }
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            Thread.sleep(1500)
            snapshot(scenario, "populated-home")
            scenario.onActivity { activity ->
                val nav = (activity.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                nav.navigate(R.id.trainingPlanEditorFragment)
            }
            Thread.sleep(2500)
            snapshot(scenario, "populated-plan")
            scenario.onActivity { it.findViewById<View>(R.id.atlasCredits).performClick() }
            Thread.sleep(300)
            snapshot(scenario, "atlas-credits")
            onView(withId(android.R.id.button1)).perform(click())
            scenario.recreate()
            Thread.sleep(700)
            scenario.onActivity { activity ->
                val nav = (activity.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                nav.navigate(R.id.navHome)
            }
            Thread.sleep(700)
            scenario.onActivity { activity ->
                (activity.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment)
                    .navController.navigate(R.id.prepareFragment)
            }
            Thread.sleep(400)
            snapshot(scenario, "populated-prepare")
            onView(withId(R.id.btnStartWorkout)).perform(scrollTo(), click())
            Thread.sleep(700)
            snapshot(scenario, "populated-training")
            scenario.onActivity { activity ->
                val vm = ViewModelProvider(activity)[TrainingViewModel::class.java]
                assertTrue("Expected catalog exercises in a scheduled chest workout", vm.draft.value.exercises.isNotEmpty())
                val host = activity.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
                ExerciseActionsBottomSheet.newInstance(vm.draft.value.exercises.first().exerciseId)
                    .showNow(host.childFragmentManager.primaryNavigationFragment!!.childFragmentManager, "audit-exercise")
            }
            Thread.sleep(500)
            snapshot(scenario, "populated-exercise-sheet")
            scenario.recreate()
            Thread.sleep(500)
            snapshot(scenario, "populated-exercise-sheet-recreated")
            onView(withId(R.id.btnInfo)).perform(click())
            Thread.sleep(400)
            snapshot(scenario, "exercise-guide")
            scenario.recreate()
            Thread.sleep(400)
            snapshot(scenario, "exercise-guide-recreated")
            // Dispatch real system Back events across the two restored dialog
            // windows; Espresso's default root matcher can select the unfocused
            // activity while the upper dialog is dismissing.
            repeat(2) {
                instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                Thread.sleep(500)
            }
            onView(withId(R.id.btnStop)).perform(click())
            Thread.sleep(400)
            onView(withId(R.id.btnGood)).perform(scrollTo(), click())
            snapshot(scenario, "populated-finish")
        }
    }
}
