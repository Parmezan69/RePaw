package com.gymshark.ui.onboarding

import android.os.Bundle
import android.view.View
import com.gymshark.databinding.FragmentOnboardingoneBinding
import com.gymshark.utils.BaseFragment

class OnboardingFragmentOne :
    BaseFragment<FragmentOnboardingoneBinding>(FragmentOnboardingoneBinding::inflate) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        androidx.core.view.ViewCompat.setAccessibilityHeading(binding.tvOnboardingTitle, true)
    }
}
