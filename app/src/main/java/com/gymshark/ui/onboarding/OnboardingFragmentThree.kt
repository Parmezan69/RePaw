package com.gymshark.ui.onboarding

import android.os.Bundle
import android.view.View
import com.gymshark.databinding.FragmentOnboardingthreeBinding
import com.gymshark.utils.BaseFragment

class OnboardingFragmentThree :
    BaseFragment<FragmentOnboardingthreeBinding>(FragmentOnboardingthreeBinding::inflate) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        androidx.core.view.ViewCompat.setAccessibilityHeading(binding.tvOnboardingTitle, true)
    }
}
