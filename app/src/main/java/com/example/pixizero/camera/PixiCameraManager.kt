package com.example.pixizero.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.RggbChannelVector
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Range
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
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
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
import com.example.pixizero.state.CapturedMedia
import com.example.pixizero.state.ExifStampMetadata
import com.example.pixizero.state.LensOption
import com.example.pixizero.state.OpticsState
import com.example.pixizero.state.VideoFrameRate
import com.example.pixizero.state.VideoResolution
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ln
import kotlin.math.pow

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
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var currentPreviewView: PreviewView? = null
    private var boundLensIsFront: Boolean? = null
    private var boundResolution: VideoResolution? = null
    private var boundFps: VideoFrameRate? = null
    private var lastTelemetryDispatchMs = 0L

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
        initialOptics: OpticsState
    ) {
        currentPreviewView = previewView
        val needsRebind = boundLensIsFront != lens.isFront ||
            boundResolution != resolution ||
            boundFps != frameRate ||
            activeCamera == null

        if (!needsRebind) {
            applyOptics(initialOptics)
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

                val previewBuilder = Preview.Builder()
                val previewExtender = Camera2Interop.Extender(previewBuilder)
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

                // On virtual/emulator cameras (Cuttlefish/Goldfish/Ranchu), hardware CamcorderProfiles
                // are absent and probing Recorder.getVideoCapabilities logs E/CapabilitiesByQuality and
                // E/MediaProfiles errors. Route those directly to our single-pass GPU MediaCodec recorder.
                val availableInfo = runCatching { provider.getCameraInfo(selector) }.getOrNull()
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

                    try {
                        val vidCapture = VideoCapture.Builder(recorder)
                            .setTargetFrameRate(Range(frameRate.fps, frameRate.fps))
                            .build()
                        videoCapture = vidCapture
                        val useCaseGroup = UseCaseGroup.Builder()
                            .addUseCase(preview)
                            .addUseCase(vidCapture)
                            .addEffect(effectBoth)
                            .build()
                        provider.bindToLifecycle(lifecycleOwner, selector, useCaseGroup)
                    } catch (fpsEx: Exception) {
                        Log.w(TAG, "Falling back to default FPS range for VideoCapture", fpsEx)
                        val fallbackVideo = VideoCapture.withOutput(recorder)
                        videoCapture = fallbackVideo
                        val fallbackGroup = UseCaseGroup.Builder()
                            .addUseCase(preview)
                            .addUseCase(fallbackVideo)
                            .addEffect(effectBoth)
                            .build()
                        provider.bindToLifecycle(lifecycleOwner, selector, fallbackGroup)
                    }
                } else {
                    // Virtual/emulator camera has no hardware EncoderProfiles: bind GPU Preview cleanly
                    // and route CINEMA recording through DirectGpuVideoRecorder (MediaCodec GPU Surface).
                    videoCapture = null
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

                applyOptics(initialOptics)
            } catch (e: Exception) {
                Log.e(TAG, "CameraX bind failed", e)
                onError("Camera initialization failed: ${e.localizedMessage ?: "Hardware unavailable"}")
            }
        }, ContextCompat.getMainExecutor(context))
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

            cam2Control.setCaptureRequestOptions(optionsBuilder.build())
        } catch (e: Exception) {
            Log.w(TAG, "Camera2 manual control option unsupported on current hardware", e)
        }
    }

    fun tapToFocus(x: Float, y: Float) {
        val previewView = currentPreviewView ?: return
        val camera = activeCamera ?: return
        val factory = previewView.meteringPointFactory
        val point = factory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        camera.cameraControl.startFocusAndMetering(action)
    }

    fun capturePhoto(
        dualSave: Boolean,
        archivalFrameStamp: Boolean,
        exifMeta: ExifStampMetadata,
        onFinished: () -> Unit
    ) {
        renderer.capturePhotoFrame(includeCleanOriginal = dualSave) { result ->
            result.onSuccess { capture ->
                try {
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val gradedName = "PIXI_${stamp}_CC.jpg"
                    val finalGraded = if (archivalFrameStamp) {
                        ArchivalFrameStamper.applyStamp(capture.gradedBitmap, exifMeta).also {
                            capture.gradedBitmap.recycle()
                        }
                    } else {
                        capture.gradedBitmap
                    }
                    val gradedUri = saveBitmapToMediaStore(finalGraded, gradedName)
                    finalGraded.recycle()

                    var cleanUri: Uri? = null
                    if (capture.cleanBitmap != null) {
                        val cleanName = "PIXI_${stamp}_RAW.jpg"
                        cleanUri = saveBitmapToMediaStore(capture.cleanBitmap, cleanName)
                        capture.cleanBitmap.recycle()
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
        directGpuRecorder.stop()
        activeRecording?.stop()
        activeRecording = null
        cameraProvider?.unbindAll()
        activeCamera = null
        videoCapture = null
        boundLensIsFront = null
    }

    private fun saveBitmapToMediaStore(bitmap: Bitmap, displayName: String): Uri? {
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
            bitmap.compress(Bitmap.CompressFormat.JPEG, 96, stream)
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
