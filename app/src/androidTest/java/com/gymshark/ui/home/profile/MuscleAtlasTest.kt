package com.gymshark.ui.home.profile

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.View
import android.widget.ScrollView
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymshark.R
import com.gymshark.data.db.entity.UserEntity
import com.gymshark.data.user.UserRepository
import com.gymshark.domain.models.DaySlot
import com.gymshark.domain.models.MuscleRegion
import com.gymshark.domain.models.Pentagon
import com.gymshark.domain.models.Series
import com.gymshark.ui.home.HomeActivity
import com.gymshark.ui.home.profile.muscleselector.MuscleAtlasView
import com.gymshark.utils.theme.AppThemeMode
import com.gymshark.utils.theme.ThemeModeStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File
import java.time.DayOfWeek
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Run explicitly with -e atlasAudit true on a disposable emulator. Restores the profile. */
@RunWith(AndroidJUnit4::class)
class MuscleAtlasTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun renderedMusclesRespondToTouchSaveAndSurviveRecreation() {
        check(InstrumentationRegistry.getArguments().getString("atlasAudit") == "true") {
            "Run only on a disposable emulator with -e atlasAudit true"
        }
        val qemu = android.os.ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand("getprop ro.kernel.qemu")
        ).bufferedReader().use { it.readText().trim() }
        check(qemu == "1") { "Requires emulator" }
        val context = instrumentation.targetContext
        val repo = GlobalContext.get().get<UserRepository>()
        val userId = runBlocking { repo.currentUserId() }!!
        val original = runBlocking { repo.getById(userId) }
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val originalTour = prefs.all.filterKeys { it.startsWith("first_user_tour_") }
        val originalTheme = ThemeModeStore.current(context)
        InstrumentationRegistry.getArguments().getString("atlasTheme")?.let { mode ->
            ThemeModeStore.save(context, AppThemeMode.valueOf(mode))
        }
        prefs.edit().putBoolean("first_user_tour_completed", true).commit()
        val days = listOf(
            DaySlot(1, DayOfWeek.MONDAY, emptyList()),
            DaySlot(3, DayOfWeek.WEDNESDAY, listOf(MuscleRegion.BACK.storageName))
        )
        val fixture = (original ?: UserEntity(userId, "Atlas audit", 30, true, 75f,
            175, 60, 160, 75, Pentagon(), Series(0, 0, 0))).copy(trainingSlots = days)
        try {
            runBlocking { repo.upsert(fixture) }
            val intent = Intent(context, HomeActivity::class.java).putExtra(
                "android-support-nav:controller:deepLinkIds",
                intArrayOf(R.id.home_graph, R.id.trainingPlanEditorFragment))
            ActivityScenario.launch<HomeActivity>(intent).use { scenario ->
                fun vm(activity: HomeActivity) = ViewModelProvider(activity)[TrainingSetsViewModel::class.java]
                fun await(message: String, predicate: (HomeActivity) -> Boolean) {
                    val deadline = SystemClock.elapsedRealtime() + 20000
                    do {
                        var ready = false
                        scenario.onActivity { ready = predicate(it) }
                        if (ready) return
                        Thread.sleep(100)
                    } while (SystemClock.elapsedRealtime() < deadline)
                    fail(message)
                }
                fun atlas(activity: HomeActivity) = activity.findViewById<MuscleAtlasView>(R.id.muscleAtlas)
                fun capture(name: String): Bitmap {
                    val done = CountDownLatch(1)
                    var result = -1
                    lateinit var bitmap: Bitmap
                    scenario.onActivity {
                        val view = atlas(it)
                        bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                        PixelCopy.request(view, bitmap, { status -> result = status; done.countDown() }, Handler(Looper.getMainLooper()))
                    }
                    assertTrue("Surface capture timed out", done.await(10, TimeUnit.SECONDS))
                    assertEquals("Surface capture", PixelCopy.SUCCESS, result)
                    File(context.getExternalFilesDir(null), "$name.png").outputStream().use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    return bitmap
                }
                fun tap(xFraction: Float, yFraction: Float) {
                    var x = 0f; var y = 0f
                    scenario.onActivity {
                        val view = atlas(it)
                        val location = IntArray(2); view.getLocationOnScreen(location)
                        x = location[0] + view.width * xFraction
                        y = location[1] + view.height * yFraction
                    }
                    val time = SystemClock.uptimeMillis()
                    for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                        val event = MotionEvent.obtain(time, SystemClock.uptimeMillis(), action, x, y, 0)
                        instrumentation.uiAutomation.injectInputEvent(event, true)
                        event.recycle()
                    }
                }
                await("3D model did not load") { atlas(it)?.modelReady == true && vm(it).displayedSlots.value.size == 2 }
                scenario.onActivity {
                    it.hideCoachMarkTour()
                    val view = atlas(it)
                    val scroll = it.findViewById<ScrollView>(R.id.planEditorScroll)
                    val bounds = Rect(0, 0, view.width, view.height)
                    scroll.offsetDescendantRectToMyCoords(view, bounds)
                    scroll.scrollTo(0, bounds.top - 12)
                }
                Thread.sleep(400)
                instrumentation.uiAutomation.takeScreenshot().let { screenshot ->
                    File(context.getExternalFilesDir(null), "atlas-screen.png").outputStream().use {
                        screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    screenshot.recycle()
                }
                val front = capture("atlas-front")
                val background = front.getPixel(0, 0)
                var bodyPixels = 0
                for (y in 0 until front.height step 3) for (x in 0 until front.width step 3) {
                    if (front.getPixel(x, y) != background) bodyPixels++
                }
                assertTrue("The rendered body is missing", bodyPixels > 1000)
                // Chest is above the waist, slightly left of the centre of the front-facing atlas.
                tap(.46f, .30f)
                await("Tapping the chest did not select Chest") {
                    MuscleRegion.CHEST.storageName in vm(it).displayedSlots.value.first().types &&
                        vm(it).saveState.value == PlanSaveState.Saved
                }
                Thread.sleep(200)
                val selected = capture("atlas-chest-selected")
                var changed = 0
                for (y in 0 until front.height step 3) for (x in 0 until front.width step 3) {
                    if (front.getPixel(x, y) != selected.getPixel(x, y)) changed++
                }
                assertTrue("Selection did not change the rendered shading", changed > 50)
                assertEquals(listOf(MuscleRegion.CHEST.storageName), runBlocking { repo.getTrainingSlots(userId) }.first().types)
                assertEquals(days[1], runBlocking { repo.getTrainingSlots(userId) }[1])
                tap(.46f, .30f)
                await("Second tap did not remove Chest") {
                    vm(it).displayedSlots.value.first().types.isEmpty() && vm(it).saveState.value == PlanSaveState.Saved
                }
                // Background does not select a muscle.
                tap(.03f, .03f)
                Thread.sleep(200)
                scenario.onActivity { assertTrue(vm(it).displayedSlots.value.first().types.isEmpty()) }
                // A real drag must rotate the surface without selecting a group or scrolling the page.
                var startX = 0f; var startY = 0f; var distance = 0f; var scrollBefore = 0
                scenario.onActivity {
                    val view = atlas(it)
                    val position = IntArray(2); view.getLocationOnScreen(position)
                    startX = position[0] + view.width * .35f
                    startY = position[1] + view.height * .5f
                    distance = view.width * .2f
                    scrollBefore = it.findViewById<ScrollView>(R.id.planEditorScroll).scrollY
                }
                val dragTime = SystemClock.uptimeMillis()
                for (step in 0..8) {
                    val action = when (step) { 0 -> MotionEvent.ACTION_DOWN; 8 -> MotionEvent.ACTION_UP; else -> MotionEvent.ACTION_MOVE }
                    MotionEvent.obtain(dragTime, SystemClock.uptimeMillis(), action,
                        startX + distance * step / 8f, startY, 0).let {
                        instrumentation.uiAutomation.injectInputEvent(it, true); it.recycle()
                    }
                    Thread.sleep(25)
                }
                scenario.onActivity {
                    assertTrue("Dragging did not rotate the model", kotlin.math.abs(atlas(it).yaw) > 20f)
                    assertEquals(scrollBefore, it.findViewById<ScrollView>(R.id.planEditorScroll).scrollY)
                    assertTrue(vm(it).displayedSlots.value.first().types.isEmpty())
                }
                scenario.onActivity { it.findViewById<View>(R.id.atlasBack).performClick() }
                Thread.sleep(250)
                capture("atlas-back").recycle()
                tap(.46f, .32f)
                await("Back-facing tap did not select Back") {
                    MuscleRegion.BACK.storageName in vm(it).displayedSlots.value.first().types &&
                        vm(it).saveState.value == PlanSaveState.Saved
                }
                // Use a non-default day to catch state being reset by initial empty Flow emissions.
                scenario.onActivity {
                    val list = it.findViewById<RecyclerView>(R.id.daysList)
                    list.findViewHolderForAdapterPosition(1)!!.itemView.performClick()
                }
                var activeLabel = ""
                scenario.onActivity { activeLabel = it.findViewById<android.widget.TextView>(R.id.tvActiveDay).text.toString() }
                scenario.recreate()
                await("Atlas did not reload after recreation") { atlas(it)?.modelReady == true && vm(it).displayedSlots.value.size == 2 }
                scenario.onActivity {
                    assertEquals(180f, atlas(it).yaw, .01f)
                    assertEquals("Selected day was lost on recreation", activeLabel,
                        it.findViewById<android.widget.TextView>(R.id.tvActiveDay).text.toString())
                    assertTrue(MuscleRegion.BACK.storageName in vm(it).displayedSlots.value.first().types)
                    assertEquals(View.GONE, it.findViewById<View>(R.id.atlasStatus).visibility)
                    it.findViewById<View>(R.id.atlasFront).performClick()
                    assertEquals(0f, atlas(it).yaw, .01f)
                }
                front.recycle(); selected.recycle()
            }
        } finally {
            ThemeModeStore.save(context, originalTheme)
            runBlocking { if (original == null) repo.deleteById(userId) else repo.upsert(original) }
            prefs.edit().remove("first_user_tour_completed").remove("first_user_tour_step").apply {
                originalTour.forEach { (key, value) -> when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                } }
            }.commit()
        }
    }
}
