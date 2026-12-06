package com.gymshark.ui.home.pulse.heartrate

import android.content.Intent
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.view.TextureView
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.R
import com.gymshark.ui.home.HomeActivity
import com.gymshark.ui.home.pulse.PulseViewModel
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Date
import java.util.concurrent.CopyOnWriteArrayList

/** Synthetic renderer/results only; the camera and save action are never started. */
@RunWith(AndroidJUnit4::class)
class PulseVisualPreviewTest {
    @Test fun previewEmptyConstantAndFilledSignalSeparatelyFromCurrentBpm() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("getprop ro.boot.qemu.avd_name")).bufferedReader().use { it.readText().trim() }
        check(device == "Repaw_API35_Audit") { "Preview test requires the isolated AVD" }
        val context = instrumentation.targetContext
        val intent = Intent(context, HomeActivity::class.java).putExtra(
            "android-support-nav:controller:deepLinkIds", intArrayOf(R.id.home_graph, R.id.pulseFragment)
        )
        ActivityScenario.launch<HomeActivity>(intent).use { scenario ->
            var ready = false
            repeat(100) {
                if (!ready) {
                    scenario.onActivity { ready = it.findViewById<TextureView>(R.id.graphTextureView).isAvailable }
                    if (!ready) Thread.sleep(50)
                }
            }
            assertTrue("Signal texture available", ready)
            scenario.onActivity { activity ->
                val vm = ViewModelProvider(activity)[PulseViewModel::class.java]
                listOf(72,76,74).forEach(vm::addMeasurement)
                assertEquals(74, vm.avgBpm.value)
                assertEquals(72, vm.minBpm.value)
                assertEquals(76, vm.maxBpm.value)
            }
            instrumentation.waitForIdleSync()
            val signals = listOf(emptyList(), List(30) { .5f }, List(180) { kotlin.math.sin(it / 8.0).toFloat() })
            signals.forEachIndexed { index, samples ->
                scenario.onActivity { activity ->
                    activity.findViewById<TextView>(R.id.tvTitle).text = "DEMO · Synthetic pulse"
                    activity.findViewById<TextView>(R.id.tvSubtitle).text = "Test signal and sample BPM. Not a camera measurement."
                    activity.findViewById<android.view.View>(R.id.btnFinish).isEnabled = false
                    activity.findViewById<TextureView>(R.id.graphTextureView).alpha = 1f
                    ChartDrawer(activity.findViewById(R.id.graphTextureView)).draw(CopyOnWriteArrayList(samples.map { Measurement(Date(), it) }))
                }
                Thread.sleep(300)
                val bitmap = instrumentation.uiAutomation.takeScreenshot()
                assertNotNull(bitmap)
                File(context.cacheDir, "pulse-preview-$index.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                bitmap.recycle()
            }
        }
    }
}
