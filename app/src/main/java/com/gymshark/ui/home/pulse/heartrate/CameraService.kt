package com.gymshark.ui.home.pulse.heartrate

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.core.content.ContextCompat
import com.gymshark.ui.home.pulse.PulseFragment

/** Owns the preview resources; late camera callbacks cannot reopen a stopped measurement. */
internal class CameraService(private val activity: Activity, private val handler: Handler) {
    private var cameraDevice: CameraDevice? = null
    private var previewSession: CameraCaptureSession? = null
    private var previewSurface: Surface? = null
    private var generation = 0

    fun start(texture: SurfaceTexture, onReady: () -> Unit) {
        stop()
        val request = generation
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            fail(request)
            return
        }
        try {
            val manager = activity.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameras = manager.cameraIdList
            val id = cameras.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameras.firstOrNull() ?: run { fail(request); return }
            val characteristics = manager.getCameraCharacteristics(id)
            characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(SurfaceTexture::class.java)
                ?.minByOrNull { it.width.toLong() * it.height }
                ?.let { texture.setDefaultBufferSize(it.width, it.height) }
            val surface = Surface(texture)
            previewSurface = surface
            manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (generation != request) { camera.close(); return }
                    cameraDevice = camera
                    try {
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(session: CameraCaptureSession) {
                                if (generation != request) { session.close(); return }
                                previewSession = session
                                try {
                                    val capture = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                        addTarget(surface)
                                        if (characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) {
                                            set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                                        }
                                    }
                                    session.setRepeatingRequest(capture.build(), null, null)
                                    onReady()
                                } catch (_: Exception) { fail(request) }
                            }
                            override fun onConfigureFailed(session: CameraCaptureSession) {
                                session.close()
                                fail(request)
                            }
                        }, Handler(Looper.getMainLooper()))
                    } catch (_: Exception) { fail(request) }
                }
                override fun onDisconnected(camera: CameraDevice) { camera.close(); fail(request) }
                override fun onError(camera: CameraDevice, error: Int) { camera.close(); fail(request) }
            }, Handler(Looper.getMainLooper()))
        } catch (_: Exception) { fail(request) }
    }

    private fun fail(request: Int) {
        if (generation != request) return
        stop()
        handler.sendEmptyMessage(PulseFragment.MESSAGE_CAMERA_NOT_AVAILABLE)
    }

    fun stop() {
        generation++
        runCatching { previewSession?.close() }
        previewSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        previewSurface?.release()
        previewSurface = null
    }
}
