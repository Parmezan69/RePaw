package com.gymshark.ui.home.pulse

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.R
import com.gymshark.data.db.DataBase
import com.gymshark.data.db.entity.ExercisesEntity
import com.gymshark.service.timer.TrainingTimerService
import com.gymshark.ui.home.HomeActivity
import com.gymshark.ui.home.training.TrainingViewModel
import com.gymshark.ui.home.training.WorkoutSaveState
import com.gymshark.ui.home.training.drafts.SetEntry
import com.gymshark.ui.home.training.finish.FinishViewModel
import com.gymshark.ui.home.training.finish.Mood
import com.gymshark.utils.theme.AppThemeMode
import com.gymshark.utils.theme.ThemeModeStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.androidx.viewmodel.ext.android.getViewModel
import java.io.File

/** Run only on an explicitly disposable emulator: -e pulseAudit true. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class OptionalPulseFlowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private lateinit var db: DataBase
    private val fixture = ExercisesEntity(900001, "Pulse flow fixture", "Test", "Test", 1)
    private val savedIds = mutableListOf<Int>()

    @Before fun prepare() {
        check(InstrumentationRegistry.getArguments().getString("pulseAudit") == "true") {
            "Requires an explicitly disposable emulator"
        }
        db = GlobalContext.get().get()
        runBlocking { db.exercisesDao().insert(fixture) }
    }

    @After fun cleanup() {
        if (!::db.isInitialized) return
        // Remove only records belonging to this test fixture.
        db.openHelper.writableDatabase.apply {
            savedIds.forEach { id ->
                execSQL("DELETE FROM TrainingSets WHERE trainingExerciseId IN (SELECT id FROM TrainingExercises WHERE trainingId = ?)", arrayOf(id))
                execSQL("DELETE FROM TrainingExercises WHERE trainingId = ?", arrayOf(id))
                execSQL("DELETE FROM Trainings WHERE id = ?", arrayOf(id))
            }
            execSQL("DELETE FROM ExercisePR WHERE exerciseId = ?", arrayOf(fixture.id))
        }
        runBlocking { db.exercisesDao().delete(fixture) }
    }

    @Test fun saveDirectlyFromReviewWithoutOpeningCameraAndIgnoreDoubleTap() {
        launch(R.id.finishFragment).use { scenario ->
            seed(scenario)
            scenario.onActivity {
                val save = it.findViewById<View>(R.id.btnSaveWorkout)
                save.performClick()
                save.performClick()
            }
            val id = awaitSaved(scenario)
            val row = runBlocking { db.trainingsDao().getById(id) }!!
            assertNull(row.avgBPM)
            assertNull(row.minBPM)
            assertNull(row.maxBPM)
            assertEquals("good", row.mood)
            assertEquals(1, row.setsCount)
            assertEquals(123L, row.fullDuration)
            db.openHelper.readableDatabase.query("SELECT reps, weight FROM TrainingSets WHERE trainingExerciseId IN (SELECT id FROM TrainingExercises WHERE trainingId = $id)").use {
                assertTrue(it.moveToFirst()); assertEquals(8, it.getInt(0)); assertEquals(20f, it.getFloat(1), .01f)
            }
            assertEquals(1, runBlocking { db.trainingsDao().getAll() }.count { it.exerciseId == fixture.id })
            await(scenario) { it.nav().currentDestination?.id == R.id.navStats }
        }
    }

    @Test fun openOptionalScreenAndSaveWithoutAnyReading() {
        launch(R.id.finishFragment).use { scenario ->
            seed(scenario)
            scenario.onActivity { it.findViewById<View>(R.id.btnContinue).performClick() }
            await(scenario) { it.findViewById<View>(R.id.heartView) != null }
            scenario.onActivity {
                assertEquals(R.id.pulseFragment, it.nav().currentDestination?.id)
                assertTrue(it.findViewById<View>(R.id.btnFinish).isEnabled)
                it.findViewById<View>(R.id.btnFinish).performClick()
            }
            assertNull(runBlocking { db.trainingsDao().getById(awaitSaved(scenario)) }!!.avgBPM)
        }
    }

    @Test fun permissionDenialStillAllowsSaving() {
        assertEquals(PackageManager.PERMISSION_DENIED, ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA))
        launch(R.id.pulseFragment).use { scenario ->
            seed(scenario)
            scenario.onActivity { it.findViewById<View>(R.id.btnStart).performClick() }
            var denied = false
            val deadline = SystemClock.uptimeMillis() + 5000
            while (!denied && SystemClock.uptimeMillis() < deadline) {
                val root = instrumentation.uiAutomation.rootInActiveWindow
                val button = listOf("com.android.permissioncontroller", "com.google.android.permissioncontroller")
                    .firstNotNullOfOrNull { root?.findAccessibilityNodeInfosByViewId("$it:id/permission_deny_button")?.firstOrNull() }
                if (button != null) denied = button.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                else {
                    scenario.onActivity { denied = it.findViewById<TextView>(R.id.tvHint)?.text?.toString() == context.getString(R.string.pulse_new_permission_denied) }
                    if (!denied) Thread.sleep(50)
                }
            }
            assertTrue("Permission dialog had a deny action", denied)
            await(scenario) { it.findViewById<TextView>(R.id.tvHint)?.text?.toString() == context.getString(R.string.pulse_new_permission_denied) }
            scenario.onActivity {
                assertTrue(it.findViewById<View>(R.id.btnFinish).isEnabled)
                it.findViewById<View>(R.id.btnFinish).performClick()
            }
            assertNull(runBlocking { db.trainingsDao().getById(awaitSaved(scenario)) }!!.avgBPM)
        }
    }

    @Test fun acceptedReadingsSurviveRecreationAndAreSaved() {
        launch(R.id.pulseFragment).use { scenario ->
            seed(scenario)
            scenario.onActivity { activity ->
                val pulse = activity.getViewModel<PulseViewModel>()
                pulse.addMeasurement(72); pulse.addMeasurement(76)
            }
            scenario.recreate()
            await(scenario) { it.findViewById<TextView>(R.id.tvResult)?.text?.toString() == "74" }
            scenario.onActivity { it.findViewById<View>(R.id.btnFinish).performClick() }
            val row = runBlocking { db.trainingsDao().getById(awaitSaved(scenario)) }!!
            assertEquals(72, row.minBPM); assertEquals(74, row.avgBPM); assertEquals(76, row.maxBPM)
        }
    }

    @Test fun previewThemesAndCheckFixedActions() {
        val previous = ThemeModeStore.current(context)
        try {
            listOf(AppThemeMode.Dark, AppThemeMode.Light).forEach { theme ->
                ThemeModeStore.save(context, theme)
                instrumentation.runOnMainSync { ThemeModeStore.apply(theme) }
                launch(R.id.pulseFragment).use { scenario ->
                    seed(scenario)
                    instrumentation.waitForIdleSync()
                    Thread.sleep(350)
                    scenario.onActivity {
                        listOf(R.id.btnStart, R.id.btnFinish).forEach { id ->
                            val button = it.findViewById<View>(id)
                            val rect = android.graphics.Rect()
                            assertTrue(button.getGlobalVisibleRect(rect))
                            assertEquals("Full action stays visible", button.height, rect.height())
                        }
                    }
                    screenshot("pulse-redesign-${theme.name.lowercase()}-ready")
                    scenario.onActivity {
                        // Explicitly synthetic readings for visual review; the camera is never started.
                        it.getViewModel<PulseViewModel>().addMeasurement(74)
                        it.findViewById<TextView>(R.id.tvKicker).text = "DEMO · SYNTHETIC READING"
                    }
                    instrumentation.waitForIdleSync()
                    screenshot("pulse-redesign-${theme.name.lowercase()}-result")
                }
            }
        } finally {
            ThemeModeStore.save(context, previous)
            instrumentation.runOnMainSync { ThemeModeStore.apply(previous) }
        }
    }

    @Test fun zSavingWhileCameraIsOpeningDoesNotWaitForMeasurement() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.CAMERA)
        launch(R.id.pulseFragment).use { scenario ->
            seed(scenario)
            await(scenario) { it.findViewById<android.view.TextureView>(R.id.textureView2)?.isAvailable == true }
            scenario.onActivity {
                it.findViewById<View>(R.id.btnStart).performClick()
                assertEquals(context.getString(R.string.pulse_cancel_measurement), it.findViewById<TextView>(R.id.btnStart).text)
                assertTrue(it.findViewById<View>(R.id.btnFinish).isEnabled)
                it.findViewById<View>(R.id.btnFinish).performClick()
            }
            assertNull(runBlocking { db.trainingsDao().getById(awaitSaved(scenario)) }!!.avgBPM)
            await(scenario) { it.nav().currentDestination?.id == R.id.navStats }
            Thread.sleep(300) // Let any late camera callback arrive after navigation.
        }
    }

    private fun seed(scenario: ActivityScenario<HomeActivity>) {
        scenario.onActivity {
            val vm = it.training()
            vm.setExercisesFromSuggested(listOf(fixture))
            vm.updateExerciseSets(fixture.id.toLong(), listOf(SetEntry(8, 20f)))
            vm.beginSession()
            it.getViewModel<PulseViewModel>().reset()
            it.getViewModel<FinishViewModel>().selectMood(Mood.GOOD)
            TrainingTimerService.elapsedSeconds.value = 123L
        }
    }

    private fun launch(destination: Int): ActivityScenario<HomeActivity> = ActivityScenario.launch(
        Intent(context, HomeActivity::class.java).putExtra("android-support-nav:controller:deepLinkIds", intArrayOf(R.id.home_graph, destination)))

    private fun awaitSaved(scenario: ActivityScenario<HomeActivity>): Int {
        var id: Int? = null
        await(scenario) {
            id = (it.training().saveState.value as? WorkoutSaveState.Saved)?.trainingId?.toInt()
            id != null
        }
        return id!!.also { savedIds += it }
    }

    private fun await(scenario: ActivityScenario<HomeActivity>, condition: (HomeActivity) -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10000
        while (SystemClock.uptimeMillis() < deadline) {
            var ready = false
            scenario.onActivity { ready = condition(it) }
            if (ready) return
            Thread.sleep(50)
        }
        fail("Expected screen state was not reached")
    }

    private fun screenshot(name: String) {
        val bitmap = instrumentation.uiAutomation.takeScreenshot()!!
        val suffix = InstrumentationRegistry.getArguments().getString("previewSuffix", "")
        File(context.cacheDir, "$name$suffix.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    private fun HomeActivity.training() = getViewModel<TrainingViewModel>()
    private fun HomeActivity.nav() = (supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
}
