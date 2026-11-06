package com.gymshark.ui.home.meal

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.gymshark.R
import androidx.core.view.isVisible
import kotlinx.coroutines.withTimeoutOrNull
import com.gymshark.databinding.FragmentMealBinding
import com.gymshark.ui.home.meal.barcode.BarcodeAnalyzer
import com.gymshark.utils.BaseFragment
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.util.concurrent.Executors

class MealFragment : BaseFragment<FragmentMealBinding>(FragmentMealBinding::inflate) {
    private val mealViewModel: MealViewModel by viewModel()
    private var cameraExecutor = Executors.newSingleThreadExecutor()
    private var isScanned = false
    private var lastBarcode: String? = null
    private var lastScanTime = 0L

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (cameraExecutor.isShutdown) cameraExecutor = Executors.newSingleThreadExecutor()
        androidx.core.view.ViewCompat.setAccessibilityHeading(binding.tvScannerTitle, true)
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnRetry.setOnClickListener {
            findNavController().navigate(R.id.navMeal, null,
                androidx.navigation.NavOptions.Builder().setPopUpTo(R.id.navMeal, true).build())
        }
        checkCameraPermission()
    }

    private fun checkCameraPermission() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                startCamera()
            }
            else -> {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                startCamera()
            } else {
                onCameraPermissionDenied()
            }
        }

    private fun onCameraPermissionDenied() {
        if (_binding == null) return
        binding.tvResult.text = "Camera access is needed to scan. Allow it in Android settings, then try again."
        binding.btnRetry.isVisible = true
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())

        cameraProviderFuture.addListener({
            if (_binding == null) return@addListener
            val cameraProvider = try { cameraProviderFuture.get() } catch (_: Exception) {
                binding.tvResult.text = "The camera could not start. Try again."
                binding.btnRetry.isVisible = true
                return@addListener
            }

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.previewView.surfaceProvider)
            }

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analyzer ->
                    analyzer.setAnalyzer(cameraExecutor, BarcodeAnalyzer { barcode ->
                        if (_binding == null || isScanned) return@BarcodeAnalyzer

                        val now = System.currentTimeMillis()
                        if (now - lastScanTime < 1500) return@BarcodeAnalyzer

                        lastScanTime = now
                        isScanned = true
                        lastBarcode = barcode

                        binding.tvResult.text = "Looking up this product…"
                        binding.scanProgress.isVisible = true

                        mealViewModel.clearProduct()
                        mealViewModel.getFood(barcode)

                        viewLifecycleOwner.lifecycleScope.launch {
                            val product = withTimeoutOrNull(20_000L) {
                                mealViewModel.productState.filterNotNull().first()
                            }
                            if (product == null) {
                                binding.scanProgress.isVisible = false
                                binding.tvResult.text = "No product details were received. Check your connection and try again."
                                binding.btnRetry.isVisible = true
                                return@launch
                            }
                            product.let { product ->
                                    binding.tvResult.text = "Found!"

                                    findNavController().previousBackStackEntry
                                        ?.savedStateHandle
                                        ?.set("scanned_food", product)

                                    findNavController().popBackStack()
                                }
                        }
                    })
                }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            cameraProvider.unbindAll()
            try {
                cameraProvider.bindToLifecycle(viewLifecycleOwner, cameraSelector, preview, imageAnalyzer)
            } catch (_: Exception) {
                binding.tvResult.text = "The camera is unavailable. Try again."
                binding.btnRetry.isVisible = true
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    override fun onResume() {
        super.onResume()
        isScanned = false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        cameraExecutor.shutdown()
    }
}
