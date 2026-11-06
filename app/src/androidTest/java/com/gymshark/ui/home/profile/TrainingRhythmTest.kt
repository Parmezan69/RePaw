package com.gymshark.ui.home.profile

import android.content.Intent
import android.os.ParcelFileDescriptor
import android.view.View
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.R
import com.gymshark.ui.home.HomeActivity
import org.hamcrest.Matchers.containsString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek

@RunWith(AndroidJUnit4::class)
class TrainingRhythmTest {
    @Test fun destructiveDayChangeRequiresConfirmationAndPreservesOtherDays() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val avd=ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("getprop ro.boot.qemu.avd_name")).bufferedReader().use { it.readText().trim() }
        check(avd=="Repaw_API35_Audit") { "Requires the disposable rhythm fixture" }
        val intent=Intent(instrumentation.targetContext,HomeActivity::class.java).putExtra("android-support-nav:controller:deepLinkIds",intArrayOf(R.id.home_graph,R.id.profileSettingsFragment))
        ActivityScenario.launch<HomeActivity>(intent).use { scenario ->
            var ready=false
            repeat(120) {
                if(!ready) {
                    scenario.onActivity { ready=ViewModelProvider(it)[ProfileViewModel::class.java].profileState.value.trainingSlots.size==3 }
                    if(!ready) Thread.sleep(50)
                }
            }
            assertTrue(ready)
            var original: Map<DayOfWeek,List<String>> = emptyMap()
            scenario.onActivity { activity ->
                val vm=ViewModelProvider(activity)[ProfileViewModel::class.java]
                original=vm.profileState.value.trainingSlots.associate { it.day to it.types }
                activity.findViewById<View>(R.id.tabDays).performClick()
                activity.hideCoachMarkTour()
                activity.findViewById<View>(R.id.chipMon).performClick()
                assertTrue(DayOfWeek.MONDAY in vm.profileState.value.selectedDays)
            }
            scenario.recreate()
            scenario.onActivity {
                assertFalse(it.findViewById<View>(R.id.chipMon).isSelected)
                it.findViewById<View>(R.id.btnSaveDays).performClick()
            }
            onView(withId(android.R.id.message)).check(matches(withText(containsString("Monday"))))
            onView(withId(android.R.id.message)).check(matches(withText(containsString("Chest"))))
            onView(withId(android.R.id.button2)).perform(click())
            scenario.onActivity {
                assertEquals(original,ViewModelProvider(it)[ProfileViewModel::class.java].profileState.value.trainingSlots.associate { slot -> slot.day to slot.types })
                it.findViewById<View>(R.id.btnSaveDays).performClick()
            }
            onView(withId(android.R.id.button1)).perform(click())
            var saved=false
            repeat(120) {
                if(!saved) {
                    scenario.onActivity { saved=DayOfWeek.MONDAY !in ViewModelProvider(it)[ProfileViewModel::class.java].profileState.value.selectedDays }
                    if(!saved) Thread.sleep(50)
                }
            }
            assertTrue(saved)
            scenario.onActivity {
                val actual=ViewModelProvider(it)[ProfileViewModel::class.java].profileState.value.trainingSlots.associate { slot -> slot.day to slot.types }
                assertEquals(original.filterKeys { day -> day != DayOfWeek.MONDAY },actual)
            }
        }
    }
}
