package com.example.camera

import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.util.Log
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.view.PreviewView

data class CameraHardwareCapabilities(
    val minZoom: Float = 1f,
    val maxZoom: Float = 8f,
    val minEvIndex: Int = -6,
    val maxEvIndex: Int = 6,
    val evStep: Float = 0.33f,
    val minFocusDistanceDiopters: Float = 0f, // 0 = fixed infinity or unavailable
    val isoRange: Range<Int>? = null,
    val exposureRangeNanos: Range<Long>? = null
) {
    val supportsManualFocus: Boolean
        get() = minFocusDistanceDiopters > 0.1f
}

object AstroCameraController {
    private const val TAG = "AstroCameraController"

    @OptIn(ExperimentalCamera2Interop::class)
    fun inspectCapabilities(camera: Camera): CameraHardwareCapabilities {
        val zoomState = camera.cameraInfo.zoomState.value
        val expState = camera.cameraInfo.exposureState
        val evRange = expState.exposureCompensationRange
        val evStep = expState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: 0.33f

        val (minFocus, isoRange, expRange) = try {
            val c2Info = Camera2CameraInfo.from(camera.cameraInfo)
            val focus = c2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
            val iso = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            val exp = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            Triple(focus, iso, exp)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to inspect Camera2 characteristics", e)
            Triple(0f, null, null)
        }

        return CameraHardwareCapabilities(
            minZoom = zoomState?.minZoomRatio ?: 1f,
            maxZoom = (zoomState?.maxZoomRatio ?: 8f).coerceAtLeast(1f),
            minEvIndex = evRange.lower,
            maxEvIndex = evRange.upper,
            evStep = evStep,
            minFocusDistanceDiopters = minFocus,
            isoRange = isoRange,
            exposureRangeNanos = expRange
        )
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applySettings(
        camera: Camera,
        caps: CameraHardwareCapabilities,
        settings: AstroCameraSettings
    ) {
        try {
            if (camera.cameraInfo.exposureState.isExposureCompensationSupported) {
                val clampedEv = settings.evIndex.coerceIn(caps.minEvIndex, caps.maxEvIndex)
                camera.cameraControl.setExposureCompensationIndex(clampedEv)
            }
        } catch (e: Exception) {
            Log.w(TAG, "EV compensation unavailable", e)
        }

        try {
            val c2Control = Camera2CameraControl.from(camera.cameraControl)
            val builder = CaptureRequestOptions.Builder()

            // White balance
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                settings.wb.camera2Mode
            )

            // Focus (AF vs Manual Focus 0..infinity)
            if (settings.manualFocusEnabled && caps.supportsManualFocus) {
                // focusProgress: 1f = Infinity (0.0 diopters), 0f = Macro (minFocusDistance)
                val diopters = ((1f - settings.focusProgress).coerceIn(0f, 1f)) * caps.minFocusDistanceDiopters
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_OFF
                )
                builder.setCaptureRequestOption(
                    CaptureRequest.LENS_FOCUS_DISTANCE,
                    diopters
                )
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                )
            }

            // Manual ISO & Shutter Speed (when supported by hardware)
            val requestedIso = settings.iso.value
            val requestedExp = settings.shutter.exposureNanos
            val manualAeRequested = requestedIso != null || requestedExp != null
            val hardwareSupportsManualAe = caps.isoRange != null || caps.exposureRangeNanos != null

            if (manualAeRequested && hardwareSupportsManualAe) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_OFF
                )
                if (requestedIso != null && caps.isoRange != null) {
                    val safeIso = requestedIso.coerceIn(caps.isoRange.lower, caps.isoRange.upper)
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, safeIso)
                }
                if (requestedExp != null && caps.exposureRangeNanos != null) {
                    val safeExp = requestedExp.coerceIn(caps.exposureRangeNanos.lower, caps.exposureRangeNanos.upper)
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, safeExp)
                }
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_ON
                )
            }

            c2Control.captureRequestOptions = builder.build()
        } catch (e: Exception) {
            Log.w(TAG, "Camera2Interop request options rejected by device", e)
        }
    }

    fun applyLivePreviewFilter(previewView: PreviewView, filter: AstroCameraFilter) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (filter == AstroCameraFilter.NATURAL) {
                previewView.setRenderEffect(null)
            } else {
                val effect = RenderEffect.createColorFilterEffect(
                    ColorMatrixColorFilter(filter.toColorMatrix())
                )
                previewView.setRenderEffect(effect)
            }
        }
    }
}
