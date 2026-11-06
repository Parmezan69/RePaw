package com.gymshark.ui.home.meal

import android.content.Intent
import android.os.ParcelFileDescriptor
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.R
import com.gymshark.ui.home.HomeActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NutritionChartTest {
    @Test fun savedCaloriesRemainIndependentOfMacroEnergyAndUpdateAfterAddingFood() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val avd = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("getprop ro.boot.qemu.avd_name")).bufferedReader().use { it.readText().trim() }
        check(avd == "Repaw_API35_Audit") { "Never insert preview meals into a real account" }
        val intent = Intent(instrumentation.targetContext,HomeActivity::class.java).putExtra(
            "android-support-nav:controller:deepLinkIds",intArrayOf(R.id.home_graph,R.id.prepareMealFragment))
        ActivityScenario.launch<HomeActivity>(intent).use { scenario ->
            var before = 0
            instrumentation.waitForIdleSync()
            Thread.sleep(1200)
            scenario.onActivity { activity ->
                before = activity.findViewById<TextView>(R.id.tvCaloriesSummary).text.toString().filter(Char::isDigit).toInt()
                activity.findViewById<View>(R.id.btnAddManual).performClick()
                fun set(id: Int, value: String) = activity.findViewById<EditText>(id).setText(value)
                set(R.id.actMealType,"Snack")
                set(R.id.actProductName,"DEMO synthetic food with a deliberately long product name for chart update testing")
                set(R.id.etCalories,"123")
                set(R.id.etProtein,"10")
                set(R.id.etFat,"5")
                set(R.id.etCarbs,"20") // calculated energy 165, actual kcal deliberately 123
                activity.findViewById<View>(R.id.btnSaveMeal).performClick()
            }
            var updated = false
            repeat(160) {
                if (!updated) {
                    scenario.onActivity { updated = it.findViewById<TextView>(R.id.tvCaloriesSummary).text.toString().filter(Char::isDigit).toInt() == before+123 }
                    if (!updated) Thread.sleep(50)
                }
            }
            assertTrue("Center uses saved calories, not recomputed macro energy",updated)
            scenario.onActivity {
                it.findViewById<View>(R.id.tvProtein).performClick()
                assertTrue(it.findViewById<View>(R.id.tvProtein).isSelected)
            }
            scenario.recreate()
            instrumentation.waitForIdleSync()
        }
    }
}
