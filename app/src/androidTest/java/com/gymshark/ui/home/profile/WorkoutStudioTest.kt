package com.gymshark.ui.home.profile

import android.content.Intent
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.R
import com.gymshark.ui.home.HomeActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutStudioTest {
    @Test fun removeCardAutosavesOnlyTheSelectedDaysGroupAndSurvivesReopening() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val avd = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("getprop ro.boot.qemu.avd_name")).bufferedReader().use { it.readText().trim() }
        check(avd == "Repaw_API35_Audit") { "Requires isolated rhythm fixture" }
        val intent = Intent(instrumentation.targetContext, HomeActivity::class.java).putExtra(
            "android-support-nav:controller:deepLinkIds", intArrayOf(R.id.home_graph, R.id.trainingPlanEditorFragment))
        ActivityScenario.launch<HomeActivity>(intent).use { scenario ->
            fun awaitReady(predicate: (HomeActivity) -> Boolean) {
                var ready = false
                repeat(160) {
                    if (!ready) {
                        scenario.onActivity { ready = predicate(it) }
                        if (!ready) Thread.sleep(50)
                    }
                }
                assertTrue(ready)
            }
            fun HomeActivity.vm() = ViewModelProvider(this)[TrainingSetsViewModel::class.java]
            awaitReady { it.vm().displayedSlots.value.size == 3 }
            var removed = ""
            var slotId = 0L
            var otherDays = emptyMap<Long, List<String>>()
            scenario.onActivity { activity ->
                val slots = activity.vm().displayedSlots.value
                slotId = slots.first().id
                removed = slots.first().types.first()
                otherDays = slots.drop(1).associate { it.id to it.types }
                val container = activity.findViewById<ViewGroup>(R.id.assignedTypesContainer)
                val row = container.getChildAt(0) as ViewGroup
                row.getChildAt(0).performClick()
            }
            awaitReady { it.vm().saveState.value == PlanSaveState.Saved &&
                removed !in it.vm().displayedSlots.value.first { slot -> slot.id == slotId }.types }
            scenario.recreate()
            awaitReady { it.vm().displayedSlots.value.size == 3 && it.findViewById<View>(R.id.assignedTypesContainer) != null }
            scenario.onActivity { activity ->
                val actual = activity.vm().displayedSlots.value
                assertFalse(removed in actual.first { it.id == slotId }.types)
                assertEquals(otherDays, actual.filter { it.id != slotId }.associate { it.id to it.types })
            }
        }
    }
}
