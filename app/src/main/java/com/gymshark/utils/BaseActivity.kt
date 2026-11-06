package com.gymshark.utils

import android.os.Bundle
import android.graphics.Color
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import androidx.viewbinding.ViewBinding
import com.gymshark.utils.theme.AppThemeMode
import com.gymshark.utils.theme.ThemeModeStore

abstract class BaseActivity<VB : ViewBinding>(
    private val bindingInflater: (LayoutInflater) -> VB
) : AppCompatActivity() {

    protected lateinit var binding: VB
        private set

    private val screenName: String
        get() = this::class.java.simpleName.ifEmpty {
            this::class.java.name
        }

    protected open val applyDefaultSystemBarInsets: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeModeStore.applySaved(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        Log.d("ScreenLog", "$screenName -> onCreate")

        binding = bindingInflater.invoke(layoutInflater)
        setContentView(binding.root)
        applySystemBarAppearance()
        if (applyDefaultSystemBarInsets) {
            applySystemBarsInsets(binding.root)
        }
    }

    private fun applySystemBarAppearance() {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        val lightBars = ThemeModeStore.current(this) == AppThemeMode.Light
        WindowInsetsControllerCompat(window, binding.root).apply {
            isAppearanceLightStatusBars = lightBars
            isAppearanceLightNavigationBars = lightBars
        }
    }

    override fun onStart() {
        super.onStart()
        Log.d("ScreenLog", "$screenName -> onStart")
    }

    override fun onResume() {
        super.onResume()
        Log.d("ScreenLog", "$screenName -> onResume")
    }

    override fun onPause() {
        super.onPause()
        Log.d("ScreenLog", "$screenName -> onPause")
    }

    override fun onStop() {
        super.onStop()
        Log.d("ScreenLog", "$screenName -> onStop")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d("ScreenLog", "$screenName -> onDestroy")
    }

    protected fun applySystemBarsInsets(view: View) {
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val status = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val sides = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())

            v.updatePadding(
                left = sides.left,
                right = sides.right,
                top = status.top,
                bottom = if (imeVisible) ime.bottom else nav.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(view)
    }

    protected fun applyInsetsTo(view: View) = applySystemBarsInsets(view)
}
