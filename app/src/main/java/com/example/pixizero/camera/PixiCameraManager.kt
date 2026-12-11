package com.example.pixizero.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.RggbChannelVector
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.pixizero.gl.CameraShaderRenderer
import com.example.pixizero.state.CaptureAspectRatio
import com.example.pixizero.state.CapturedMedia
import com.example.pixizero.state.ExifStampMetadata
import com.example.pixizero.state.ExposureMeteringMode
import com.example.pixizero.state.FlashTorchMode
import com.example.pixizero.state.LensOption
import com.example.pixizero.state.OpticsState
import com.example.pixizero.state.VideoFrameRate
import com.example.pixizero.state.VideoResolution
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Hardware camera controller bridging CameraX, Camera2 Interop manual optics,
 * [PixiCameraEffect] OpenGL ES 3.0 rendering, simultaneous CC-graded [VideoCapture],
 * and MediaStore Dual-Save photo capture.
 */
class PixiCameraManager(
    private val context: Context,
    private val renderer: CameraShaderRenderer,
    private val onSensorTelemetry: (iso: Int, shutterNs: Long) -> Unit,
    private val onRecordingStateChanged: (isRecording: Boolean, elapsedSeconds: Long) -> Unit,
    private val onMediaSaved: (CapturedMedia) -> Unit,
    private val onError: (String) -> Unit
) {
    companion object {
        private const val TAG = "PixiCameraManager"
    }

    private var cameraProvider: ProcessCameraProvider? = null
    private var activeCamera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var currentPreviewView: PreviewView? = null
    private var boundLensIsFront: Boolean? = null
    private var boundResolution: VideoResolution? = null
    private var boundFps: VideoFrameRate? = null
    private var boundAspectRatio: CaptureAspectRatio? = null
    private var currentFlashTorchMode: FlashTorchMode = FlashTorchMode.OFF
    private var currentMeteringMode: ExposureMeteringMode = ExposureMeteringMode.MATRIX
    private var currentAeAfLocked: Boolean = false
    private var frontAdaptiveFpsRange: Range<Int>? = null
    private var frontSupportsFacePriority: Boolean = false
    private var lastTelemetryDispatchMs = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    private var attachedLayoutListenerView: PreviewView? = null
    private val previewLayoutChangeListener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
        (v as? PreviewView)?.let { updateSplitScreenAxis(it) }
    }

    private val directGpuRecorder = DirectGpuVideoRecorder(
        context = context,
        renderer = renderer,
        onRecordingStateChanged = onRecordingStateChanged,
        onMediaSaved = onMediaSaved,
        onError = onError
    )

    @OptIn(ExperimentalCamera2Interop::class)
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lens: LensOption,
        resolution: VideoResolution,
        frameRate: VideoFrameRate,
        aspectRatio: CaptureAspectRatio,
        flashTorchMode: FlashTorchMode,
        initialOptics: OpticsState
    ) {
        currentPreviewView = previewView
        if (attachedLayoutListenerView !== previewView) {
            attachedLayoutListenerView?.removeOnLayoutChangeListener(previewLayoutChangeListener)
            previewView.addOnLayoutChangeListener(previewLayoutChangeListener)
            attachedLayoutListenerView = previewView
        }
        currentFlashTorchMode = flashTorchMode
        val needsRebind = boundLensIsFront != lens.isFront ||
            boundResolution != resolution ||
            boundFps != frameRate ||
            boundAspectRatio != aspectRatio ||
            activeCamera == null

        if (!needsRebind) {
            applyOptics(initialOptics)
            applyFlashTorchMode(flashTorchMode)
            updateSplitScreenAxis(previewView)
            return
        }

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val selector = if (lens.isFront) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val availableInfo = runCatching { provider.getCameraInfo(selector) }.getOrNull()

                // Front camera exposure fix: query hardware AE FPS ranges & FACE_PRIORITY scene mode
                // and NEVER force a locked 60 FPS range on LENS_FACING_FRONT (which halves sensor integration time).
                val selectedFrontFpsRange: Range<Int>? = if (lens.isFront) {
                    val cam2Meta = availableInfo?.let { runCatching { Camera2CameraInfo.from(it) }.getOrNull() }
                    val ranges = cam2Meta?.getCameraCharacteristic(
                        CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES
                    )
                    val sceneModes = cam2Meta?.getCameraCharacteristic(
                        CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES
                    )
                    frontSupportsFacePriority = sceneModes?.contains(
                        CameraMetadata.CONTROL_SCENE_MODE_FACE_PRIORITY
                    ) == true
                    pickAdaptiveFrontFpsRange(ranges).also { frontAdaptiveFpsRange = it }
                } else {
                    frontAdaptiveFpsRange = null
                    frontSupportsFacePriority = false
                    null
                }

                // Lock Preview stream to 1080p so the single-pass GLSL shader executes in <1.5ms
                // at high frame rates even on 50MP/200MP flagship hardware sensors.
                val aspectStrategy = when (aspectRatio) {
                    CaptureAspectRatio.RATIO_16_9 -> AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                    else -> AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
                }
                val previewResolutionSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(aspectStrategy)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1920, 1080),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val previewBuilder = Preview.Builder()
                    .setResolutionSelector(previewResolutionSelector)
                val previewExtender = Camera2Interop.Extender(previewBuilder)
                if (lens.isFront && selectedFrontFpsRange != null) {
                    previewExtender.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                        selectedFrontFpsRange
                    )
                    previewExtender.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_MODE,
                        CameraMetadata.CONTROL_AE_MODE_ON
                    )
                    if (frontSupportsFacePriority) {
                        previewExtender.setCaptureRequestOption(
                            CaptureRequest.CONTROL_MODE,
                            CameraMetadata.CONTROL_MODE_USE_SCENE_MODE
                        )
                        previewExtender.setCaptureRequestOption(
                            CaptureRequest.CONTROL_SCENE_MODE,
                            CameraMetadata.CONTROL_SCENE_MODE_FACE_PRIORITY
                        )
                    }
                }
                previewExtender.setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        session: CameraCaptureSession,
                        request: CaptureRequest,
                        result: TotalCaptureResult
                    ) {
                        val now = System.currentTimeMillis()
                        if (now - lastTelemetryDispatchMs < 220L) return
                        lastTelemetryDispatchMs = now
                        val iso = result.get(TotalCaptureResult.SENSOR_SENSITIVITY) ?: 400
                        val expNs = result.get(TotalCaptureResult.SENSOR_EXPOSURE_TIME) ?: 8_000_000L
                        onSensorTelemetry(iso, expNs)
                    }
                })

                val preview = previewBuilder.build().apply {
                    surfaceProvider = previewView.surfaceProvider
                }

                val stillCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setFlashMode(mapToCameraXFlashMode(flashTorchMode))
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setAspectRatioStrategy(aspectStrategy)
                            .build()
                    )
                    .build()

                // On virtual/emulator cameras (Cuttlefish/Goldfish/Ranchu), hardware CamcorderProfiles
                // are absent and probing Recorder.getVideoCapabilities logs E/CapabilitiesByQuality and
                // E/MediaProfiles errors. Route those directly to our single-pass GPU MediaCodec recorder.
                val supportedQualities = if (availableInfo != null && !isEmulatorOrVirtualDevice()) {
                    runCatching {
                        Recorder.getVideoCapabilities(availableInfo).getSupportedQualities(DynamicRange.SDR)
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }

                provider.unbindAll()

                val camera = if (supportedQualities.isNotEmpty()) {
                    val preferredQuality = when (resolution) {
                        VideoResolution.UHD_4K -> if (Quality.UHD in supportedQualities) Quality.UHD else supportedQualities.first()
                        VideoResolution.HD_1080P -> if (Quality.FHD in supportedQualities) Quality.FHD else supportedQualities.first()
                    }
                    val qualitySelector = QualitySelector.from(
                        preferredQuality,
                        FallbackStrategy.lowerQualityOrHigherThan(supportedQualities.last())
                    )
                    val recorder = Recorder.Builder()
                        .setQualitySelector(qualitySelector)
                        .build()

                    val effectBoth = PixiCameraEffect(
                        renderer = renderer,
                        targets = CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE
                    )

                    val targetVideoFpsRange = if (lens.isFront && selectedFrontFpsRange != null) {
                        selectedFrontFpsRange
                    } else {
                        Range(frameRate.fps, frameRate.fps)
                    }
                    val vidCapture = runCatching {
                        VideoCapture.Builder(recorder)
                            .setTargetFrameRate(targetVideoFpsRange)
                            .build()
                    }.getOrElse {
                        VideoCapture.withOutput(recorder)
                    }
                    videoCapture = vidCapture

                    // Bind Preview + VideoCapture + ImageCapture; fall back gracefully on LIMITED hardware
                    runCatching {
                        imageCapture = stillCapture
                        val groupWithStill = UseCaseGroup.Builder()
                            .addUseCase(preview)
                            .addUseCase(vidCapture)
                            .addUseCase(stillCapture)
                            .addEffect(effectBoth)
                            .build()
                        provider.bindToLifecycle(lifecycleOwner, selector, groupWithStill)
                    }.getOrElse {
                        Log.w(TAG, "Hardware limited simultaneous surfaces; binding Preview + VideoCapture")
                        imageCapture = null
                        val fallbackGroup = UseCaseGroup.Builder()
                            .addUseCase(preview)
                            .addUseCase(vidCapture)
                            .addEffect(effectBoth)
                            .build()
                        provider.bindToLifecycle(lifecycleOwner, selector, fallbackGroup)
                    }
                } else {
                    // Virtual/emulator camera has no hardware EncoderProfiles: bind GPU Preview cleanly
                    // and route CINEMA recording through DirectGpuVideoRecorder (MediaCodec GPU Surface).
                    videoCapture = null
                    imageCapture = null
                    val effectPreviewOnly = PixiCameraEffect(
                        renderer = renderer,
                        targets = CameraEffect.PREVIEW
                    )
                    val previewOnlyGroup = UseCaseGroup.Builder()
                        .addUseCase(preview)
                        .addEffect(effectPreviewOnly)
                        .build()
                    provider.bindToLifecycle(lifecycleOwner, selector, previewOnlyGroup)
                }

                activeCamera = camera
                boundLensIsFront = lens.isFront
                boundResolution = resolution
                boundFps = frameRate
                boundAspectRatio = aspectRatio

                applyOptics(initialOptics)
                applyFlashTorchMode(flashTorchMode)
                updateSplitScreenAxis(previewView)
                previewView.post { updateSplitScreenAxis(previewView) }
                mainHandler.postDelayed({ updateSplitScreenAxis(previewView) }, 160L)
                mainHandler.postDelayed({ updateSplitScreenAxis(previewView) }, 450L)
            } catch (e: Exception) {
                Log.e(TAG, "CameraX bind failed", e)
                onError("Camera initialization failed: ${e.localizedMessage ?: "Hardware unavailable"}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /**
     * Computes the exact affine mapping `screenX = ax * u + ay * v + bias` from GL framebuffer
     * UV `(u, v)` to normalized horizontal PreviewView coordinates `[0..1]` (Left=0, Right=1).
     *
     * By sampling 3 corners through `PreviewView`'s child `TextureView` transform + View matrix,
     * the Split-Screen Wipe shader boundary matches the vertical white Compose divider line 1:1
     * across portrait/landscape rotations, front-camera mirroring, and `FILL_CENTER` crops.
     */
    fun updateSplitScreenAxis(previewView: PreviewView? = currentPreviewView) {
        val pv = previewView ?: return
        val pvW = pv.width.toFloat()
        val pvH = pv.height.toFloat()
        if (pvW > 1f && pvH > 1f) {
            val tv = findChildTextureView(pv)
            if (tv != null && tv.width > 1 && tv.height > 1) {
                val total = Matrix()
                tv.getTransform(total)
                total.postConcat(tv.matrix)
                total.postTranslate(tv.left.toFloat(), tv.top.toFloat())

                // Map OpenGL UV corners into Android top-left TextureView coordinates:
                // GL (u=0,v=0) -> bottom-left (0, tv.h)
                // GL (u=1,v=0) -> bottom-right (tv.w, tv.h)
                // GL (u=0,v=1) -> top-left (0, 0)
                val tw = tv.width.toFloat()
                val th = tv.height.toFloat()
                val pts = floatArrayOf(
                    0f, th,
                    tw, th,
                    0f, 0f
                )
                total.mapPoints(pts)
                val sx0 = pts[0] / pvW
                val sxU = pts[2] / pvW
                val sxV = pts[4] / pvW
                val ax = sxU - sx0
                val ay = sxV - sx0

                val sy0 = pts[1] / pvH
                val syU = pts[3] / pvH
                val syV = pts[5] / pvH
                val bx = syU - sy0
                val by = syV - sy0

                if (abs(ax) + abs(ay) > 0.05f && abs(bx) + abs(by) > 0.05f) {
                    renderer.updateScreenSpaceTransform(ax, ay, sx0, bx, by, sy0, pvW, pvH)
                    return
                }
            }
        }

        // Fallback prior to first TextureView layout pass: derive from sensor rotation & facing
        val displayRot = pv.display?.rotation ?: Surface.ROTATION_0
        val sensorRot = activeCamera?.cameraInfo?.getSensorRotationDegrees(displayRot) ?: 90
        val isFront = boundLensIsFront == true
        val safeW = if (pvW > 1f) pvW else 1080f
        val safeH = if (pvH > 1f) pvH else 1440f
        when ((sensorRot % 360 + 360) % 360) {
            90 -> {
                if (isFront) {
                    renderer.updateScreenSpaceTransform(0f, -1f, 1f, 1f, 0f, 0f, safeW, safeH)
                } else {
                    renderer.updateScreenSpaceTransform(0f, 1f, 0f, 1f, 0f, 0f, safeW, safeH)
                }
            }
            270 -> {
                if (isFront) {
                    renderer.updateScreenSpaceTransform(0f, 1f, 0f, -1f, 0f, 1f, safeW, safeH)
                } else {
                    renderer.updateScreenSpaceTransform(0f, -1f, 1f, -1f, 0f, 1f, safeW, safeH)
                }
            }
            180 -> {
                if (isFront) {
                    renderer.updateScreenSpaceTransform(1f, 0f, 0f, 0f, 1f, 0f, safeW, safeH)
                } else {
                    renderer.updateScreenSpaceTransform(-1f, 0f, 1f, 0f, 1f, 0f, safeW, safeH)
                }
            }
            else -> {
                if (isFront) {
                    renderer.updateScreenSpaceTransform(-1f, 0f, 1f, 0f, -1f, 1f, safeW, safeH)
                } else {
                    renderer.updateScreenSpaceTransform(1f, 0f, 0f, 0f, -1f, 1f, safeW, safeH)
                }
            }
        }
    }

    private fun findChildTextureView(view: View): TextureView? {
        if (view is TextureView) return view
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findChildTextureView(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    fun applyFlashTorchMode(mode: FlashTorchMode) {
        currentFlashTorchMode = mode
        imageCapture?.flashMode = mapToCameraXFlashMode(mode)
        val camera = activeCamera ?: return
        if (camera.cameraInfo.hasFlashUnit()) {
            camera.cameraControl.enableTorch(mode == FlashTorchMode.TORCH)
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyAeAfLock(locked: Boolean) {
        currentAeAfLocked = locked
        val camera = activeCamera ?: return
        try {
            val cam2Control = Camera2CameraControl.from(camera.cameraControl)
            val opts = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, locked)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, locked)
                .build()
            cam2Control.addCaptureRequestOptions(opts)
        } catch (e: Exception) {
            Log.w(TAG, "AE/AWB lock unsupported on current hardware", e)
        }
    }

    private fun mapToCameraXFlashMode(mode: FlashTorchMode): Int = when (mode) {
        FlashTorchMode.OFF -> ImageCapture.FLASH_MODE_OFF
        FlashTorchMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashTorchMode.ON -> ImageCapture.FLASH_MODE_ON
        FlashTorchMode.TORCH -> ImageCapture.FLASH_MODE_OFF
    }

    /**
     * Selects an adaptive exposure-friendly FPS range (e.g. [15, 30] or [24, 30]) from the front
     * sensor's supported ranges so auto-exposure gets full integration time instead of dark 60fps.
     */
    private fun pickAdaptiveFrontFpsRange(ranges: Array<Range<Int>>?): Range<Int> {
        if (ranges.isNullOrEmpty()) return Range(15, 30)
        // Prefer exact [15, 30] or [12, 30] or [10, 30], then [24, 30]
        ranges.firstOrNull { it.lower in 10..15 && it.upper == 30 }?.let { return it }
        ranges.firstOrNull { it.lower in 15..24 && it.upper == 30 }?.let { return it }
        // Any adaptive range capped at <= 30 FPS with widest exposure headroom (lowest lower bound)
        val adaptive30 = ranges.filter { it.upper <= 30 && it.lower < it.upper }
        if (adaptive30.isNotEmpty()) {
            return adaptive30.maxWith(compareBy<Range<Int>> { it.upper }.thenBy { -it.lower })
        }
        // Fallback to any range capped at <= 30 FPS
        ranges.filter { it.upper <= 30 }.maxByOrNull { it.upper }?.let { return it }
        return ranges.minByOrNull { it.lower } ?: Range(15, 30)
    }

    private fun isEmulatorOrVirtualDevice(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase(Locale.US)
        val model = Build.MODEL.lowercase(Locale.US)
        val hardware = Build.HARDWARE.lowercase(Locale.US)
        val product = Build.PRODUCT.lowercase(Locale.US)
        val brand = Build.BRAND.lowercase(Locale.US)
        val device = Build.DEVICE.lowercase(Locale.US)
        val manufacturer = Build.MANUFACTURER.lowercase(Locale.US)

        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            fingerprint.contains("cuttlefish") ||
            fingerprint.contains("vsoc") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("cutf") ||
            hardware.contains("vsoc") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            model.contains("cuttlefish") ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            product.contains("cuttlefish") ||
            product.contains("vsoc") ||
            manufacturer.contains("genymotion") ||
            (brand.startsWith("generic") && device.startsWith("generic"))
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyOptics(optics: OpticsState) {
        val camera = activeCamera ?: return
        try {
            val zoomState = camera.cameraInfo.zoomState.value
            val minZoom = zoomState?.minZoomRatio ?: 1.0f
            val maxZoom = zoomState?.maxZoomRatio ?: 8.0f
            camera.cameraControl.setZoomRatio(optics.zoomRatio.coerceIn(minZoom, maxZoom))

            val cam2Info = Camera2CameraInfo.from(camera.cameraInfo)
            val cam2Control = Camera2CameraControl.from(camera.cameraControl)
            val optionsBuilder = CaptureRequestOptions.Builder()

            // Manual vs Auto Exposure (ISO + Shutter)
            if (optics.autoIso && optics.autoShutter) {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CameraMetadata.CONTROL_AE_MODE_ON
                )
                val evState = camera.cameraInfo.exposureState
                if (evState.isExposureCompensationSupported) {
                    val step = evState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: 0.33f
                    val index = (optics.exposureEv / step).toInt()
                        .coerceIn(evState.exposureCompensationRange.lower, evState.exposureCompensationRange.upper)
                    camera.cameraControl.setExposureCompensationIndex(index)
                }
            } else {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CameraMetadata.CONTROL_AE_MODE_OFF
                )
                val isoRange = cam2Info.getCameraCharacteristic(
                    CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE
                )
                val clampedIso = if (isoRange != null) {
                    optics.iso.coerceIn(isoRange.lower, isoRange.upper)
                } else {
                    optics.iso
                }
                val expRange = cam2Info.getCameraCharacteristic(
                    CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE
                )
                val clampedExp = if (expRange != null) {
                    optics.shutterSpeedNs.coerceIn(expRange.lower, expRange.upper)
                } else {
                    optics.shutterSpeedNs
                }
                optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, clampedIso)
                optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, clampedExp)
            }

            // Manual Focus vs Continuous Auto Focus
            if (optics.manualFocus) {
                val minFocusDist = cam2Info.getCameraCharacteristic(
                    CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE
                ) ?: 10f
                val clampedDist = optics.focusDistanceDiopters.coerceIn(0f, minFocusDist.coerceAtLeast(0.1f))
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CameraMetadata.CONTROL_AF_MODE_OFF
                )
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.LENS_FOCUS_DISTANCE,
                    clampedDist
                )
            } else {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                )
            }

            // Manual Kelvin White Balance vs AWB
            if (optics.autoWhiteBalance) {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AWB_MODE,
                    CameraMetadata.CONTROL_AWB_MODE_AUTO
                )
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.COLOR_CORRECTION_MODE,
                    CameraMetadata.COLOR_CORRECTION_MODE_FAST
                )
            } else {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AWB_MODE,
                    CameraMetadata.CONTROL_AWB_MODE_OFF
                )
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.COLOR_CORRECTION_MODE,
                    CameraMetadata.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX
                )
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.COLOR_CORRECTION_GAINS,
                    kelvinToRggbGains(optics.whiteBalanceKelvin)
                )
            }

            // Front-facing sensor AE protection: keep adaptive FPS range ([15, 30] / [24, 30])
            // and FACE_PRIORITY scene mode active so selfies match stock camera brightness.
            if (boundLensIsFront == true) {
                frontAdaptiveFpsRange?.let { fpsRange ->
                    optionsBuilder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                        fpsRange
                    )
                }
                if (optics.autoIso && optics.autoShutter) {
                    optionsBuilder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_MODE,
                        CameraMetadata.CONTROL_AE_MODE_ON
                    )
                    if (frontSupportsFacePriority) {
                        optionsBuilder.setCaptureRequestOption(
                            CaptureRequest.CONTROL_MODE,
                            CameraMetadata.CONTROL_MODE_USE_SCENE_MODE
                        )
                        optionsBuilder.setCaptureRequestOption(
                            CaptureRequest.CONTROL_SCENE_MODE,
                            CameraMetadata.CONTROL_SCENE_MODE_FACE_PRIORITY
                        )
                    }
                }
            }

            if (currentAeAfLocked) {
                optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
                optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
            }

            cam2Control.setCaptureRequestOptions(optionsBuilder.build())
        } catch (e: Exception) {
            Log.w(TAG, "Camera2 manual control option unsupported on current hardware", e)
        }
    }

    fun applyMeteringMode(mode: ExposureMeteringMode) {
        currentMeteringMode = mode
        val previewView = currentPreviewView ?: return
        val camera = activeCamera ?: return
        val w = previewView.width.toFloat()
        val h = previewView.height.toFloat()
        if (w <= 1f || h <= 1f) return
        val factory = previewView.meteringPointFactory
        val actionBuilder = when (mode) {
            ExposureMeteringMode.SPOT -> {
                val spot = factory.createPoint(w * 0.5f, h * 0.5f, 0.08f)
                FocusMeteringAction.Builder(spot, FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB)
            }
            ExposureMeteringMode.CENTER_WEIGHTED -> {
                val center = factory.createPoint(w * 0.5f, h * 0.5f, 0.28f)
                FocusMeteringAction.Builder(center, FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB)
            }
            ExposureMeteringMode.MATRIX -> {
                val center = factory.createPoint(w * 0.5f, h * 0.5f, 0.55f)
                FocusMeteringAction.Builder(center, FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB)
                    .addPoint(factory.createPoint(w * 0.28f, h * 0.32f, 0.35f), FocusMeteringAction.FLAG_AE)
                    .addPoint(factory.createPoint(w * 0.72f, h * 0.68f, 0.35f), FocusMeteringAction.FLAG_AE)
            }
        }
        runCatching {
            camera.cameraControl.startFocusAndMetering(actionBuilder.disableAutoCancel().build())
        }
    }

    fun tapToFocus(x: Float, y: Float, meteringMode: ExposureMeteringMode = currentMeteringMode) {
        currentMeteringMode = meteringMode
        val previewView = currentPreviewView ?: return
        val camera = activeCamera ?: return
        val factory = previewView.meteringPointFactory
        val afPoint = factory.createPoint(x, y, 0.12f)
        val builder = when (meteringMode) {
            ExposureMeteringMode.SPOT -> {
                val spotAe = factory.createPoint(x, y, 0.08f)
                FocusMeteringAction.Builder(afPoint, FocusMeteringAction.FLAG_AF)
                    .addPoint(spotAe, FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB)
            }
            ExposureMeteringMode.CENTER_WEIGHTED -> {
                val centerAe = factory.createPoint(
                    previewView.width * 0.5f,
                    previewView.height * 0.5f,
                    0.28f
                )
                FocusMeteringAction.Builder(afPoint, FocusMeteringAction.FLAG_AF)
                    .addPoint(centerAe, FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB)
            }
            ExposureMeteringMode.MATRIX -> {
                val wideAe = factory.createPoint(x, y, 0.45f)
                FocusMeteringAction.Builder(afPoint, FocusMeteringAction.FLAG_AF)
                    .addPoint(wideAe, FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB)
            }
        }
        val action = builder.setAutoCancelDuration(4, TimeUnit.SECONDS).build()
        camera.cameraControl.startFocusAndMetering(action)
    }

    fun capturePhoto(
        dualSave: Boolean,
        archivalFrameStamp: Boolean,
        aspectRatio: CaptureAspectRatio,
        flashTorchMode: FlashTorchMode,
        exifMeta: ExifStampMetadata,
        jpegQuality: Int = 96,
        mirrorFrontCamera: Boolean = true,
        onFinished: () -> Unit
    ) {
        val camera = activeCamera
        val needsPreFlashPulse = flashTorchMode == FlashTorchMode.ON &&
            camera != null &&
            camera.cameraInfo.hasFlashUnit()

        val performGpuCapture = {
            renderer.capturePhotoFrame(includeCleanOriginal = dualSave) { result ->
                if (needsPreFlashPulse && camera != null) {
                    mainHandler.post {
                        camera.cameraControl.enableTorch(currentFlashTorchMode == FlashTorchMode.TORCH)
                    }
                }
                result.onSuccess { capture ->
                    try {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
                        val gradedName = "PIXI_${stamp}_CC.jpg"
                        val croppedGraded = cropToAspectRatio(capture.gradedBitmap, aspectRatio)
                        if (croppedGraded !== capture.gradedBitmap) {
                            capture.gradedBitmap.recycle()
                        }
                        val orientedGraded = maybeMirrorFront(croppedGraded, mirrorFrontCamera)
                        if (orientedGraded !== croppedGraded) {
                            croppedGraded.recycle()
                        }
                        val finalGraded = if (archivalFrameStamp) {
                            ArchivalFrameStamper.applyStamp(orientedGraded, exifMeta).also {
                                orientedGraded.recycle()
                            }
                        } else {
                            orientedGraded
                        }
                        val gradedUri = saveBitmapToMediaStore(finalGraded, gradedName, jpegQuality)
                        finalGraded.recycle()

                        var cleanUri: Uri? = null
                        if (capture.cleanBitmap != null) {
                            val cleanName = "PIXI_${stamp}_RAW.jpg"
                            val croppedClean = cropToAspectRatio(capture.cleanBitmap, aspectRatio)
                            if (croppedClean !== capture.cleanBitmap) {
                                capture.cleanBitmap.recycle()
                            }
                            val orientedClean = maybeMirrorFront(croppedClean, mirrorFrontCamera)
                            if (orientedClean !== croppedClean) {
                                croppedClean.recycle()
                            }
                            cleanUri = saveBitmapToMediaStore(orientedClean, cleanName, jpegQuality)
                            orientedClean.recycle()
                        }

                        val exifSummary = buildString {
                            append("ISO ${exifMeta.iso} • ${exifMeta.shutterSpeedFormatted} • ${exifMeta.kelvin}K • ${exifMeta.focalLabel}")
                            exifMeta.lutName?.let { append(" • LUT: $it") }
                        }

                        if (gradedUri != null) {
                            onMediaSaved(
                                CapturedMedia(
                                    uriString = gradedUri.toString(),
                                    isVideo = false,
                                    displayName = gradedName,
                                    timestampMs = System.currentTimeMillis(),
                                    cleanOriginalUriString = cleanUri?.toString(),
                                    exifSummary = exifSummary
                                )
                            )
                        } else {
                            onError("Failed to write photo to MediaStore")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Photo save error", e)
                        onError("Photo save failed: ${e.localizedMessage}")
                    } finally {
                        onFinished()
                    }
                }.onFailure { err ->
                    onError("Capture failed: ${err.localizedMessage}")
                    onFinished()
                }
            }
        }

        if (needsPreFlashPulse && camera != null) {
            camera.cameraControl.enableTorch(true)
            mainHandler.postDelayed({ performGpuCapture() }, 200L)
        } else {
            performGpuCapture()
        }
    }

    private fun cropToAspectRatio(source: Bitmap, aspectRatio: CaptureAspectRatio): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return source
        // Maintain portrait/landscape orientation of the captured bitmap
        val isPortrait = h > w
        val targetRatio = when (aspectRatio) {
            CaptureAspectRatio.RATIO_1_1 -> 1.0f
            CaptureAspectRatio.RATIO_4_3 -> if (isPortrait) 3f / 4f else 4f / 3f
            CaptureAspectRatio.RATIO_16_9 -> if (isPortrait) 9f / 16f else 16f / 9f
        }
        val currentRatio = w.toFloat() / h.toFloat()
        if (abs(currentRatio - targetRatio) < 0.03f) return source

        return if (currentRatio > targetRatio) {
            val cropW = (h * targetRatio).roundToInt().coerceIn(1, w)
            val startX = ((w - cropW) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, startX, 0, cropW, h)
        } else {
            val cropH = (w / targetRatio).roundToInt().coerceIn(1, h)
            val startY = ((h - cropH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, 0, startY, w, cropH)
        }
    }

    @SuppressLint("MissingPermission")
    fun toggleVideoRecording() {
        val current = activeRecording
        if (current != null) {
            current.stop()
            activeRecording = null
            return
        }

        if (directGpuRecorder.isRecording) {
            directGpuRecorder.stop()
            return
        }

        val vidCapture = videoCapture
        if (vidCapture == null) {
            val (w, h) = when (boundResolution) {
                VideoResolution.UHD_4K -> 1920 to 1080
                else -> 1280 to 720
            }
            directGpuRecorder.start(width = w, height = h, fps = boundFps?.fps ?: 30)
            return
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val name = "PIXI_CINEMA_$stamp.mp4"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/PixiZero")
            }
        }

        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(contentValues).build()

        var pending = vidCapture.output.prepareRecording(context, outputOptions)
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    onRecordingStateChanged(true, 0L)
                }
                is VideoRecordEvent.Status -> {
                    val seconds = TimeUnit.NANOSECONDS.toSeconds(event.recordingStats.recordedDurationNanos)
                    onRecordingStateChanged(true, seconds)
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    onRecordingStateChanged(false, 0L)
                    if (!event.hasError()) {
                        val uri = event.outputResults.outputUri
                        onMediaSaved(
                            CapturedMedia(
                                uriString = uri.toString(),
                                isVideo = true,
                                displayName = name,
                                timestampMs = System.currentTimeMillis()
                            )
                        )
                    } else {
                        onError("Video recording stopped with code ${event.error}")
                    }
                }
            }
        }
    }

    fun unbind() {
        mainHandler.removeCallbacksAndMessages(null)
        directGpuRecorder.stop()
        activeRecording?.stop()
        activeRecording = null
        activeCamera?.let { cam ->
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(false)
            }
        }
        cameraProvider?.unbindAll()
        activeCamera = null
        imageCapture = null
        videoCapture = null
        boundLensIsFront = null
        boundAspectRatio = null
    }

    private fun maybeMirrorFront(source: Bitmap, mirrorFrontCamera: Boolean): Bitmap {
        if (!mirrorFrontCamera || boundLensIsFront != true) return source
        val matrix = Matrix().apply {
            postScale(-1f, 1f, source.width / 2f, source.height / 2f)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun saveBitmapToMediaStore(bitmap: Bitmap, displayName: String, jpegQuality: Int = 96): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PixiZero")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(75, 100), stream)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }

    /**
     * Converts color temperature in Kelvin (2500K..8500K) to Camera2 [RggbChannelVector] gains
     * using Tanner Helland's Planckian locus approximation normalized around green = 1.0.
     */
    private fun kelvinToRggbGains(kelvin: Int): RggbChannelVector {
        val temp = kelvin.coerceIn(2500, 8500) / 100.0
        val red = if (temp <= 66.0) {
            255.0
        } else {
            (329.698727446 * (temp - 60.0).pow(-0.1332047592)).coerceIn(0.0, 255.0)
        }
        val green = if (temp <= 66.0) {
            (99.4708025861 * ln(temp) - 161.1195681661).coerceIn(1.0, 255.0)
        } else {
            (288.1221695283 * (temp - 60.0).pow(-0.0755148492)).coerceIn(1.0, 255.0)
        }
        val blue = when {
            temp >= 66.0 -> 255.0
            temp <= 19.0 -> 0.0
            else -> (138.5177312231 * ln(temp - 10.0) - 305.0447927307).coerceIn(1.0, 255.0)
        }

        // Camera2 WB gains compensate for illuminant color: higher Kelvin = warmer scene correction
        val rGain = (red / green * 1.45).toFloat().coerceIn(0.6f, 2.8f)
        val bGain = (blue / green * 1.45).toFloat().coerceIn(0.6f, 2.8f)
        return RggbChannelVector(rGain, 1.0f, 1.0f, bGain)
    }
}
