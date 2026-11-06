package com.gymshark.ui.home.profile

import android.content.Intent
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.R
import com.gymshark.ui.home.HomeActivity
import com.gymshark.ui.home.profile.weight.WeightValue
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WeightScaleInteractionTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun launch(): ActivityScenario<HomeActivity> {
        val avd = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("getprop ro.boot.qemu.avd_name")).bufferedReader().use { it.readText().trim() }
        check(avd == "Repaw_API35_Audit") { "Weight save test requires the disposable AVD" }
        val scenario = ActivityScenario.launch<HomeActivity>(Intent(instrumentation.targetContext,HomeActivity::class.java).putExtra(
            "android-support-nav:controller:deepLinkIds",intArrayOf(R.id.home_graph,R.id.profileSettingsFragment)))
        scenario.onActivity { it.findViewById<View>(R.id.tabWeight).performClick(); it.hideCoachMarkTour() }
        await(scenario) { activity ->
            val weight = activity.vm().profileState.value.user?.weight
            weight != null && weight > 0f && activity.value() == WeightValue.fromModel(weight)
        }
        return scenario
    }
    private fun HomeActivity.vm() = ViewModelProvider(this)[ProfileViewModel::class.java]
    private fun HomeActivity.value() = WeightValue.parse(findViewById<EditText>(R.id.etWeight).text.toString())!!
    private fun await(scenario: ActivityScenario<HomeActivity>, predicate: (HomeActivity) -> Boolean) {
        var ready = false
        repeat(120) {
            if (!ready) { scenario.onActivity { ready = predicate(it) }; if (!ready) Thread.sleep(50) }
        }
        assertTrue("UI state reached",ready)
    }

    @Test fun exactTenthsAreDraftUntilSaveAndSurviveRecreation() {
        launch().use { scenario ->
            var initial = 0
            scenario.onActivity { activity ->
                initial = WeightValue.fromModel(activity.vm().profileState.value.user!!.weight)
                activity.findViewById<View>(R.id.btnWeightPlus).performClick()
                activity.findViewById<View>(R.id.btnWeightPlus).performClick()
                assertEquals(initial+2,activity.value())
                assertEquals(initial,WeightValue.fromModel(activity.vm().profileState.value.user!!.weight))
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertEquals(initial+2,activity.value())
                activity.findViewById<View>(R.id.btnCancelWeight).performClick()
                assertEquals(initial,activity.value())
                val display = activity.findViewById<EditText>(R.id.etWeight)
                assertTrue(display.isShown)
                val before = IntArray(2).also(display::getLocationOnScreen)
                display.performClick()
                assertTrue(display.hasFocus())
                assertTrue(display.isCursorVisible)
                assertArrayEquals(before, IntArray(2).also(display::getLocationOnScreen))
                assertSame(display, activity.findViewById<View>(R.id.scaleBody).findViewById<EditText>(R.id.etWeight))
                display.setText("81,7")
                activity.findViewById<View>(R.id.btnApplyWeight).performClick()
                assertTrue(display.isShown)
                assertFalse(display.isCursorVisible)
                assertEquals(817,activity.value())
                assertEquals(initial,WeightValue.fromModel(activity.vm().profileState.value.user!!.weight))
                activity.findViewById<View>(R.id.btnSaveWeight).performClick()
            }
            await(scenario) { it.vm().weightSaveState.value == WeightSaveState.Saved }
            scenario.onActivity { assertEquals(81.7f,it.vm().profileState.value.user!!.weight,.001f) }
            scenario.recreate()
            await(scenario) { it.value() == 817 }
        }
    }

    @Test fun cancelAndViewRecreationStopAllRepeatTicks() {
        launch().use { scenario ->
            fun event(action: Int) = scenario.onActivity { activity ->
                val view = activity.findViewById<View>(R.id.weightPlatform)
                val now = SystemClock.uptimeMillis()
                val e = MotionEvent.obtain(now,now,action,view.width/2f,view.height/2f,0)
                view.dispatchTouchEvent(e); e.recycle()
            }
            var initial = 0
            scenario.onActivity { initial = it.value() }
            event(MotionEvent.ACTION_DOWN)
            Thread.sleep(1200)
            event(MotionEvent.ACTION_CANCEL)
            var stopped = 0
            scenario.onActivity { stopped = it.value(); assertTrue(stopped > initial) }
            Thread.sleep(450)
            scenario.onActivity { assertEquals(stopped,it.value()) }
            event(MotionEvent.ACTION_DOWN)
            Thread.sleep(450)
            scenario.recreate()
            scenario.onActivity { stopped = it.value() }
            Thread.sleep(450)
            scenario.onActivity {
                assertEquals(stopped,it.value())
                assertEquals(initial,WeightValue.fromModel(it.vm().profileState.value.user!!.weight))
            }
        }
    }
}
