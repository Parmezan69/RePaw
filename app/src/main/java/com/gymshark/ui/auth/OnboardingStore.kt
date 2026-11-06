package com.gymshark.ui.auth

import android.content.Context

/** Independent of sign-in: logging out must not replay the introduction. */
class OnboardingStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("onboarding", Context.MODE_PRIVATE)

    val completed: Boolean get() = preferences.getBoolean("completed", false)

    fun complete() {
        preferences.edit().putBoolean("completed", true).apply()
    }
}
