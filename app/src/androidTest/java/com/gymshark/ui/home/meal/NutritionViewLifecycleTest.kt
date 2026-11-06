package com.gymshark.ui.home.meal

import android.content.Intent
import android.view.View
import androidx.core.view.isVisible
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.R
import com.gymshark.ui.home.HomeActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Run on an isolated emulator. Does not create or save meals or profile data. */
@RunWith(AndroidJUnit4::class)
class NutritionViewLifecycleTest {

    @Test
    fun closedFormSurvivesRecreationWhileScannerIsOnTop() {
        checkScannerReturn(formOpen = false, recreateActivity = true)
    }

    @Test
    fun openFormSurvivesRecreationWhileScannerIsOnTop() {
        checkScannerReturn(formOpen = true, recreateActivity = true)
    }

    @Test
    fun openFormSurvivesScannerReturnWithoutActivityRecreation() {
        checkScannerReturn(formOpen = true, recreateActivity = false)
    }

    @Test
    fun closingFormKeepsClosedStateWhenAnimationIsInterruptedByScanner() {
        checkScannerReturn(formOpen = false, recreateActivity = true, interruptClosing = true)
    }

    private fun checkScannerReturn(
        formOpen: Boolean,
        recreateActivity: Boolean,
        interruptClosing: Boolean = false
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, HomeActivity::class.java).putExtra(
            "android-support-nav:controller:deepLinkIds",
            intArrayOf(R.id.home_graph, R.id.prepareMealFragment)
        )
        ActivityScenario.launch<HomeActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val host = activity.host()
                assertEquals(R.id.prepareMealFragment, host.navController.currentDestination?.id)
                val nutrition = host.childFragmentManager.primaryNavigationFragment!!
                val addMeal = nutrition.requireView().findViewById<View>(R.id.btnAddManual)
                if (formOpen || interruptClosing) addMeal.performClick()
                if (interruptClosing) addMeal.performClick()
                host.navController.navigate(R.id.navMeal)
                host.childFragmentManager.executePendingTransactions()
            }

            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity { activity ->
                val host = activity.host()
                assertEquals(R.id.navMeal, host.navController.currentDestination?.id)
                // The previous destination remains in the back stack without its View.
                assertTrue(host.childFragmentManager.fragments.none {
                    it is PrepareMealFragment && it.view != null
                })
            }

            if (recreateActivity) scenario.recreate()

            scenario.onActivity { activity ->
                val host = activity.host()
                assertEquals(R.id.navMeal, host.navController.currentDestination?.id)
                assertTrue(host.navController.popBackStack())
                host.childFragmentManager.executePendingTransactions()
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity { activity ->
                val host = activity.host()
                assertEquals(R.id.prepareMealFragment, host.navController.currentDestination?.id)
                val nutrition = host.childFragmentManager.primaryNavigationFragment!!
                assertEquals(formOpen, nutrition.requireView().findViewById<View>(R.id.addMealCard).isVisible)
            }
        }
    }

    private fun HomeActivity.host(): NavHostFragment =
        supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
}
