package com.gymshark.ui.home

import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.ImageView
import androidx.core.view.doOnLayout
import androidx.core.view.doOnPreDraw
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.gymshark.R
import com.gymshark.databinding.ActivityHomeBinding
import com.gymshark.ui.home.onboarding.CoachMarkTourOverlayView
import com.gymshark.ui.home.onboarding.FirstUserTourStep
import com.gymshark.utils.BaseActivity
import com.gymshark.utils.theme.ThemeModeStore
import com.gymshark.utils.theme.ThemeRevealOverlayView
import com.gymshark.utils.theme.ThemeTransitionStore

class HomeActivity : BaseActivity<ActivityHomeBinding>(ActivityHomeBinding::inflate) {

    override val applyDefaultSystemBarInsets: Boolean = false

    private var contentBottomInset = 0
    private var navigationBarInset = 0
    private var bottomNavVisible = true
    private var themeSwitchRunning = false
    private var coachMarkTourOverlay: CoachMarkTourOverlayView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

//        setSupportActionBar(binding.toolbar)

        val navController = (supportFragmentManager
            .findFragmentById(R.id.nav_host) as NavHostFragment)
            .navController

//        val appBarConfiguration = AppBarConfiguration(
//            setOf(
//                R.id.navHome,
//                R.id.navStats,
//                R.id.navMeal,
//                R.id.navProfile
//            )
//        )

//        binding.toolbar.setupWithNavController(navController, appBarConfiguration)

        setupBottomNavigation(navController)
        setupBottomNavBlur()
        setupContentInsets()
        applyHomeInsets()
    }

    fun toggleThemeFrom(anchorView: View) {
        if (themeSwitchRunning || binding.root.width == 0 || binding.root.height == 0) return
        themeSwitchRunning = true

        val center = anchorView.centerInRoot(binding.root)
        val snapshot = binding.root.snapshotBitmap()
        ThemeTransitionStore.pending = ThemeTransitionStore.PendingThemeTransition(
            snapshot = snapshot,
            centerX = center.first,
            centerY = center.second,
            scrollY = currentVerticalScrollOffset()
        )

        val targetMode = ThemeModeStore.current(this).next
        ThemeModeStore.save(this, targetMode)
        ThemeModeStore.apply(targetMode)
    }

    fun showCoachMarkTourStep(
        target: View,
        step: FirstUserTourStep,
        previousEnabled: Boolean,
        onPrevious: () -> Unit,
        onNext: () -> Unit,
        onSkip: () -> Unit
    ) {
        val overlay = coachMarkTourOverlay ?: CoachMarkTourOverlayView(this).also {
            coachMarkTourOverlay = it
            binding.root.addView(
                it,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            onBackPressedDispatcher.addCallback(this, it.backBlocker)
        }

        overlay.render(
            CoachMarkTourOverlayView.State(
                target = target,
                title = getString(step.titleRes),
                body = getString(step.bodyRes),
                index = step.index,
                total = FirstUserTourStep.total,
                previousEnabled = previousEnabled,
                nextLabel = getString(step.nextLabelRes),
                onPrevious = onPrevious,
                onNext = onNext,
                onSkip = onSkip
            )
        )
        overlay.bringToFront()
        overlay.requestFocus()
    }

    fun hideCoachMarkTour() {
        coachMarkTourOverlay?.removeFromParent()
        coachMarkTourOverlay = null
    }

    fun bottomNavigationTarget(): View = binding.morphingBottomNav

    private fun playPendingThemeReveal() {
        val transition = ThemeTransitionStore.pending ?: return
        ThemeTransitionStore.pending = null
        ThemeTransitionStore.revealRunning = true
        val blocker = ImageView(this).apply {
            setImageBitmap(transition.snapshot)
            scaleType = ImageView.ScaleType.FIT_XY
        }
        binding.root.addView(
            blocker,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        binding.root.doOnPreDraw {
            restoreCurrentVerticalScrollOffset(transition.scrollY)
            binding.root.post {
                binding.root.removeView(blocker)
                val overlay = ThemeRevealOverlayView(
                    context = this,
                    oldSnapshot = transition.snapshot,
                    centerX = transition.centerX,
                    centerY = transition.centerY
                )
                binding.root.addView(
                    overlay,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                overlay.start {
                    themeSwitchRunning = false
                    ThemeTransitionStore.revealRunning = false
                }
            }
        }
    }

    private fun currentVerticalScrollOffset(): Int {
        val root = currentFragmentRoot() ?: return 0
        val target = root.firstScrollableChild() ?: return 0
        return when (target) {
            is ScrollView -> target.scrollY
            is NestedScrollView -> target.scrollY
            is RecyclerView -> target.computeVerticalScrollOffset()
            else -> 0
        }
    }

    private fun restoreCurrentVerticalScrollOffset(scrollY: Int) {
        if (scrollY <= 0) return
        val root = currentFragmentRoot() ?: return
        val target = root.firstScrollableChild() ?: return
        when (target) {
            is ScrollView -> target.scrollTo(0, scrollY)
            is NestedScrollView -> target.scrollTo(0, scrollY)
            is RecyclerView -> target.scrollBy(0, scrollY)
        }
    }

    private fun currentFragmentRoot(): View? {
        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host) as? NavHostFragment
        return navHost
            ?.childFragmentManager
            ?.fragments
            ?.lastOrNull { it.view != null }
            ?.view
    }

    private fun View.firstScrollableChild(): View? {
        if (this is ScrollView || this is NestedScrollView || this is RecyclerView) return this
        if (this is ViewGroup) {
            for (index in 0 until childCount) {
                getChildAt(index).firstScrollableChild()?.let { return it }
            }
        }
        return null
    }

    private fun setupBottomNavigation(navController: NavController) = with(binding) {
        morphingBottomNav.setOnTabSelectedListener { index ->
            val destinationId = when (index) {
                1 -> R.id.navStats
                2 -> R.id.prepareMealFragment
                3 -> R.id.navProfile
                else -> R.id.navHome
            }
            navigateTopLevel(navController, destinationId)
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            hideCoachMarkTour()
            val selectedIndex = when (destination.id) {
                R.id.navStats -> 1
                R.id.prepareMealFragment,
                R.id.navMeal -> 2
                R.id.navProfile,
                R.id.profileSettingsFragment,
                R.id.trainingPlanEditorFragment -> 3
                else -> 0
            }

            updateBottomNavVisibility(destination.id.shouldShowBottomNav())
            morphingBottomNav.setSelectedTab(selectedIndex, animate = false)
        }
    }

    private fun Int.shouldShowBottomNav(): Boolean = when (this) {
        R.id.navHome,
        R.id.navStats,
        R.id.prepareMealFragment,
        R.id.navProfile,
        R.id.profileSettingsFragment,
        R.id.trainingPlanEditorFragment -> true
        else -> false
    }

    private fun updateBottomNavVisibility(visible: Boolean) = with(binding) {
        bottomNavVisible = visible
        bottomNavGlass.visibility = if (visible) View.VISIBLE else View.GONE
        contentBottomInset = navigationBarInset + if (visible) 108.dp else 0
        applyContentBottomInsetToCurrentFragment()
    }

    private fun navigateTopLevel(navController: NavController, destinationId: Int) {
        if (navController.currentDestination?.id == destinationId) return

        // Restoring Home's saved stack can restore a programmatically opened Profile.
        // Home always means its root, including after the setup tour opens Profile.
        if (destinationId == R.id.navHome && navController.popBackStack(R.id.navHome, false)) {
            return
        }

        val options = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(destinationId != R.id.navHome)
            .setPopUpTo(navController.graph.startDestinationId, false, true)
            .build()

        navController.navigate(destinationId, null, options)
    }

    private fun setupBottomNavBlur() {
        binding.root.doOnLayout {
            binding.navBackdropBlur.setBlurSource(findViewById(R.id.nav_host))
        }
    }

    private fun applyHomeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { root, insets ->
            val status = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val sides = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            navigationBarInset = nav.bottom

            root.updatePadding(
                left = sides.left,
                right = sides.right,
                top = 0,
                bottom = 0
            )
            findViewById<View>(R.id.nav_host).updateTopPaddingKeepingBase(status.top)

            binding.bottomNavGlass.updateLayoutParams<FrameLayout.LayoutParams> {
                bottomMargin = nav.bottom + 16.dp
            }

            contentBottomInset = navigationBarInset + if (bottomNavVisible) 108.dp else 0
            applyContentBottomInsetToCurrentFragment()
            playPendingThemeReveal()

            insets
        }

        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun setupContentInsets() {
        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host) as NavHostFragment

        navHost.childFragmentManager.registerFragmentLifecycleCallbacks(
            object : FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentViewCreated(
                    fm: FragmentManager,
                    fragment: Fragment,
                    view: View,
                    savedInstanceState: Bundle?
                ) {
                    applyContentBottomInset(view)
                }
            },
            true
        )
    }

    private fun applyContentBottomInsetToCurrentFragment() {
        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host) as NavHostFragment

        navHost.childFragmentManager.fragments
            .lastOrNull { it.view != null }
            ?.view
            ?.let(::applyContentBottomInset)
    }

    private fun applyContentBottomInset(root: View) {
        val scrollTargets = mutableListOf<View>()
        root.collectBottomInsetTargets(scrollTargets)

        if (scrollTargets.isEmpty()) {
            root.updateBottomPaddingKeepingBase(contentBottomInset)
            return
        }

        scrollTargets.forEach { target ->
            target.updateBottomPaddingKeepingBase(contentBottomInset)
            when (target) {
                is RecyclerView -> target.clipToPadding = false
                is ScrollView -> target.clipToPadding = false
                is NestedScrollView -> target.clipToPadding = false
            }
        }
    }

    private fun View.collectBottomInsetTargets(targets: MutableList<View>) {
        if (this is RecyclerView) {
            if (isVerticalRecyclerView()) {
                targets += this
            }
            return
        }

        if (this is ScrollView || this is NestedScrollView) {
            targets += this
            return
        }

        if (this is ViewGroup) {
            for (index in 0 until childCount) {
                getChildAt(index).collectBottomInsetTargets(targets)
            }
        }
    }

    private fun RecyclerView.isVerticalRecyclerView(): Boolean {
        val linearLayoutManager = layoutManager as? LinearLayoutManager
        return linearLayoutManager?.orientation != LinearLayoutManager.HORIZONTAL
    }

    private fun View.updateBottomPaddingKeepingBase(extraBottom: Int) {
        val base = getTag(R.id.tag_home_content_padding) as? PaddingSnapshot
            ?: PaddingSnapshot(paddingLeft, paddingTop, paddingRight, paddingBottom).also {
                setTag(R.id.tag_home_content_padding, it)
            }

        updatePadding(
            left = base.left,
            top = base.top,
            right = base.right,
            bottom = base.bottom + extraBottom
        )
    }

    private fun View.updateTopPaddingKeepingBase(extraTop: Int) {
        val base = getTag(R.id.tag_home_content_padding) as? PaddingSnapshot
            ?: PaddingSnapshot(paddingLeft, paddingTop, paddingRight, paddingBottom).also {
                setTag(R.id.tag_home_content_padding, it)
            }

        updatePadding(
            left = base.left,
            top = base.top + extraTop,
            right = base.right,
            bottom = base.bottom
        )
    }

    private val Int.dp: Int
        get() = (this * resources.displayMetrics.density).toInt()

    private fun View.snapshotBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap))
        return bitmap
    }

    private fun View.centerInRoot(root: View): Pair<Float, Float> {
        val rootLocation = IntArray(2)
        val viewLocation = IntArray(2)
        root.getLocationOnScreen(rootLocation)
        getLocationOnScreen(viewLocation)
        return Pair(
            viewLocation[0] - rootLocation[0] + width / 2f,
            viewLocation[1] - rootLocation[1] + height / 2f
        )
    }

    private data class PaddingSnapshot(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    )
}
