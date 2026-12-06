package com.gymshark.ui.auth

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
import com.google.firebase.auth.FirebaseAuth
import com.gymshark.R
import com.gymshark.databinding.FragmentOnboardingBinding
import com.gymshark.ui.home.HomeActivity
import com.gymshark.ui.onboarding.adapter.OnboardingAdapter
import com.gymshark.utils.BaseFragment
import org.koin.android.ext.android.inject

class OnboardingFragment : BaseFragment<FragmentOnboardingBinding>(FragmentOnboardingBinding::inflate) {

    private val firebaseAuth: FirebaseAuth by inject()
    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null
    private var downX = 0f
    private var finishingOnboarding = false
    private var currentPage = 0

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        finishingOnboarding = false
        currentPage = savedInstanceState?.getInt("redesign_page") ?: currentPage

        val adapter = OnboardingAdapter(childFragmentManager, viewLifecycleOwner.lifecycle)
        binding.vpOnboarding.adapter = adapter
        setupPageIndicator(adapter.itemCount)
        updatePageControls(0, adapter.itemCount)
        binding.wave.setOnboardingProgress(0f)
        binding.wave.post { _binding?.let { it.wave.setOnboardingProgress(it.vpOnboarding.currentItem.toFloat()) } }

        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(
                position: Int,
                positionOffset: Float,
                positionOffsetPixels: Int
            ) {
                _binding?.wave?.setOnboardingProgress(position + positionOffset)
            }

            override fun onPageSelected(position: Int) {
                currentPage = position
                if (_binding == null) return
                binding.wave.setOnboardingProgress(position.toFloat())
                updatePageControls(position, adapter.itemCount)
            }
        }
        pageChangeCallback = callback
        binding.vpOnboarding.registerOnPageChangeCallback(callback)
        binding.btnOnboardingPrimary.setOnClickListener {
            val nextPage = binding.vpOnboarding.currentItem + 1
            if (nextPage < adapter.itemCount) {
                binding.vpOnboarding.setCurrentItem(nextPage, android.animation.ValueAnimator.areAnimatorsEnabled())
            } else {
                finishOnboarding()
            }
        }
        binding.vpOnboarding.setCurrentItem(currentPage, false)
        attachFinishSwipe(adapter)
    }

    override fun onDestroyView() {
        currentPage = binding.vpOnboarding.currentItem
        pageChangeCallback?.let(binding.vpOnboarding::unregisterOnPageChangeCallback)
        pageChangeCallback = null
        binding.vpOnboarding.getChildAt(0)?.setOnTouchListener(null)
        binding.vpOnboarding.adapter = null
        super.onDestroyView()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachFinishSwipe(adapter: OnboardingAdapter) {
        binding.vpOnboarding.getChildAt(0)?.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                }
                MotionEvent.ACTION_UP -> {
                    val isLastPage = binding.vpOnboarding.currentItem == adapter.itemCount - 1
                    val swipedPastLast = downX - event.x > 72.dp
                    if (isLastPage && swipedPastLast) {
                        finishOnboarding()
                    }
                }
            }
            false
        }
    }

    private fun finishOnboarding() {
        if (finishingOnboarding) return
        finishingOnboarding = true
        OnboardingStore(requireContext()).complete()

        if (firebaseAuth.currentUser != null) {
            (activity as? AuthActivity)?.openHomeAndFinish() ?: run {
                startActivity(
                    android.content.Intent(requireContext(), HomeActivity::class.java)
                        .addFlags(
                            android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                        )
                )
                requireActivity().finish()
            }
        } else {
            findNavController().navigate(R.id.loginFragment)
        }
    }

    private fun setupPageIndicator(pageCount: Int) {
        binding.pageIndicator.removeAllViews()
        repeat(pageCount) {
            val dot = View(requireContext()).apply {
                background = ContextCompat.getDrawable(requireContext(), R.drawable.repaw_redesign_page_dot)
                layoutParams = LinearLayout.LayoutParams(
                    8.dp.toInt(),
                    8.dp.toInt()
                ).apply {
                    marginStart = 4.dp.toInt()
                    marginEnd = 4.dp.toInt()
                }
            }
            binding.pageIndicator.addView(dot)
        }
    }

    private fun updatePageControls(position: Int, pageCount: Int) {
        binding.pageIndicator.contentDescription = "Page " + (position + 1) + " of " + pageCount
        for (index in 0 until binding.pageIndicator.childCount) {
            val dot = binding.pageIndicator.getChildAt(index)
            val isSelected = index == position
            dot.isSelected = isSelected
            dot.layoutParams = (dot.layoutParams as LinearLayout.LayoutParams).apply {
                width = (if (isSelected) 22 else 8).dp.toInt()
                height = 8.dp.toInt()
            }
        }
        binding.btnOnboardingPrimary.setText(
            if (position == pageCount - 1) R.string.onboarding_continue else R.string.onboarding_next
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        // Back-stack fragments can save state after their view has been destroyed.
        outState.putInt("redesign_page", _binding?.vpOnboarding?.currentItem ?: currentPage)
        super.onSaveInstanceState(outState)
    }

    private val Int.dp: Float
        get() = this * resources.displayMetrics.density
}
