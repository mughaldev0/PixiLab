package com.example.pixizero.gl

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import com.example.pixizero.state.HistogramData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Hardware-accelerated OpenGL ES 3.0 [SurfaceProcessor] for PIXI ZERO.
 *
 * Architecture highlights:
 * - Zero CPU pixel copies for live preview or video recording: frames flow from the camera sensor
 *   directly into `GL_TEXTURE_EXTERNAL_OES` in GPU VRAM and are rendered straight to both the
 *   Preview EGLSurface AND the `VideoCapture` MediaCodec encoder EGLSurface in ONE single shader pass.
 * - Lock-free uniform synchronization via `@Volatile` [ShaderUniformSnapshot] so sliders update
 *   shader uniforms at 60–120Hz without recomposing Compose or blocking the UI thread.
 * - Lightweight 32x32 GPU FBO downscale sampled at ~10Hz feeds the live RGB Histogram HUD.
 * - Full-resolution GPU FBO photo capture supports instant single-shutter Dual-Save (CC Graded +
 *   Clean Raw Sensor) from the exact same GPU texture frame.
 */
class CameraShaderRenderer(
    private val onTelemetryUpdate: (fps: Int, gpuPassMs: Float) -> Unit,
    private val onHistogramUpdate: (HistogramData) -> Unit
) : SurfaceProcessor {

    companion object {
        private const val TAG = "CameraShaderRenderer"
        private const val EGL_RECORDABLE_ANDROID = 0x3142
        private const val HISTOGRAM_FBO_SIZE = 32
        private const val HISTOGRAM_MIN_INTERVAL_NS = 83_333_333L // ~12 FPS cap

        private val FULLSCREEN_QUAD = floatArrayOf(
            // X, Y, U, V
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f
        )
    }

    data class PhotoCaptureResult(
        val gradedBitmap: Bitmap,
        val cleanBitmap: Bitmap?
    )

    private val glThread = HandlerThread("PixiZeroGLThread").apply { start() }
    private val glHandler = Handler(glThread.looper)
    val glExecutor: Executor = Executor { command -> glHandler.post(command) }
    private val histogramScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val histogramBusy = AtomicBoolean(false)
    private var lastHistogramTimeNs = 0L

    private val isReleased = AtomicBoolean(false)
    private val uniformSnapshot = AtomicReference(ShaderUniformSnapshot())
    private val splitScreenXAxis = AtomicReference(floatArrayOf(1f, 0f, 0f))
    private val screenYAxis = AtomicReference(floatArrayOf(0f, -1f, 1f))
    private val loupeViewportScale = AtomicReference(floatArrayOf(1f, 1.333f))
    // [enabled (0/1), screenX (0..1), screenY (0..1), radius, zoom]
    private val loupeState = AtomicReference(floatArrayOf(0f, 0.5f, 0.5f, 0.21f, 2.5f))
    private val pendingLutUploads = Array(3) { AtomicReference<Lut3DData?>(null) }
    private val pendingToneCurveUpload = AtomicReference<ToneCurveTextureData?>(null)
    private val clearLutFlags = Array(3) { AtomicBoolean(false) }

    // EGL state (owned exclusively by glThread)
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var pbufferSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var glInitialized = false

    // Shader program & uniform locations
    private var programId = 0
    private var quadBuffer: FloatBuffer? = null
    private var uTexMatrixLoc = -1
    private var uCameraTextureLoc = -1
    private var uLutTexLocs = intArrayOf(-1, -1, -1)
    private var uToneCurveTextureLoc = -1
    private var uBypassCCLoc = -1
    private var uIsPreviewSurfaceLoc = -1
    private var uShowFocusPeakingLoc = -1
    private var uShowZebrasLoc = -1
    private var uShowFalseColorLoc = -1
    private var uFrontSensorBoostLoc = -1
    private var uDesqueezeFactorLoc = -1
    private var uSplitWipeEnabledLoc = -1
    private var uSplitWipeXLoc = -1
    private var uSplitScreenXAxisLoc = -1
    private var uScreenYAxisLoc = -1
    private var uLoupeEnabledLoc = -1
    private var uLoupeCenterScreenLoc = -1
    private var uLoupeCenterUvLoc = -1
    private var uLoupeScaleLoc = -1
    private var uLoupeRadiusLoc = -1
    private var uLoupeZoomLoc = -1
    private var uLayerOrderLoc = -1
    private var uTimeLoc = -1
    private var uTexelSizeLoc = -1
    private var uToneMixLoc = -1
    private var uExposureLoc = -1
    private var uContrastLoc = -1
    private var uHighlightsLoc = -1
    private var uShadowsLoc = -1
    private var uFadeLoc = -1
    private var uClarityLoc = -1
    private var uSharpnessLoc = -1
    private var uNoiseReductionLoc = -1
    private var uToneCurveMixLoc = -1
    private var uColorMixLoc = -1
    private var uSaturationLoc = -1
    private var uVibranceLoc = -1
    private var uTemperatureLoc = -1
    private var uTintLoc = -1
    private var uShadowHueLoc = -1
    private var uShadowSatLoc = -1
    private var uHighlightHueLoc = -1
    private var uHighlightSatLoc = -1
    private var uLutActiveLoc = -1
    private var uLutSizeLoc = -1
    private var uLutWeightLoc = -1
    private var uLutBlendModeLoc = -1
    private var uOpticsMixLoc = -1
    private var uHalationThresholdLoc = -1
    private var uHalationIntensityLoc = -1
    private var uVignetteRadiusLoc = -1
    private var uVignetteSoftnessLoc = -1
    private var uFilmGrainLoc = -1

    // Camera input texture & SurfaceTexture
    private var oesTextureId = 0
    private var inputSurfaceTexture: SurfaceTexture? = null
    private var inputSurface: Surface? = null
    private var inputWidth = 1920
    private var inputHeight = 1080

    // 3 simultaneous 3D LUT textures & 256x1 Tone Curve 1D LUT texture
    private val lutTextureIds = IntArray(3)
    private var toneCurveTextureId = 0
    private val activeLutSizes = FloatArray(3)
    private val effectiveLutActiveBuf = IntArray(3)
    private val effectiveLutSizeBuf = FloatArray(3) { 2f }

    // Histogram 32x32 FBO
    private var histFboId = 0
    private var histTexId = 0
    private var histPixelBuffer: ByteBuffer =
        ByteBuffer.allocateDirect(HISTOGRAM_FBO_SIZE * HISTOGRAM_FBO_SIZE * 4)
            .order(ByteOrder.nativeOrder())

    // Active CameraX output targets (Preview + VideoCapture simultaneously)
    private data class OutputTarget(
        val surfaceOutput: SurfaceOutput,
        val surface: Surface,
        val eglSurface: EGLSurface,
        val isPreview: Boolean
    )

    // Optional direct MediaCodec encoder surface (used when virtual cameras lack CameraX EncoderProfiles)
    private data class DirectEncoderTarget(
        val surface: Surface,
        val eglSurface: EGLSurface,
        val width: Int,
        val height: Int
    )

    private val outputTargets = LinkedHashMap<SurfaceOutput, OutputTarget>()
    private var directEncoderTarget: DirectEncoderTarget? = null
    private var fallbackLutTextureId = 0
    private val surfaceTexMatrix = FloatArray(16)
    private val outputTexMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    // Telemetry counters
    private var frameCounter = 0
    private var fpsWindowStartNs = System.nanoTime()
    private var fpsFrameCount = 0
    private val startTimeNs = System.nanoTime()

    /** Atomically updates shader uniforms for the very next GPU frame (0ms UI overhead). */
    fun updateUniforms(snapshot: ShaderUniformSnapshot) {
        uniformSnapshot.set(snapshot)
    }

    /**
     * Updates the affine projection `screenX = ax * u + ay * v + biasX` and
     * `screenY = bx * u + by * v + biasY` mapping GL framebuffer UV `(u, v)` to normalized
     * PreviewView screen coordinates `[0..1]`, ensuring Split-Screen Wipe and 2.5x Focus Loupe
     * stay locked 1:1 with finger touch across all orientations, crops, and lenses.
     */
    fun updateScreenSpaceTransform(
        ax: Float,
        ay: Float,
        biasX: Float,
        bx: Float,
        by: Float,
        biasY: Float,
        viewportWidth: Float,
        viewportHeight: Float
    ) {
        if (ax.isFinite() && ay.isFinite() && biasX.isFinite()) {
            splitScreenXAxis.set(floatArrayOf(ax, ay, biasX))
        }
        if (bx.isFinite() && by.isFinite() && biasY.isFinite()) {
            screenYAxis.set(floatArrayOf(bx, by, biasY))
        }
        if (viewportWidth > 1f && viewportHeight > 1f) {
            val minDim = minOf(viewportWidth, viewportHeight)
            loupeViewportScale.set(floatArrayOf(viewportWidth / minDim, viewportHeight / minDim))
        }
    }

    fun updateSplitScreenXAxis(ax: Float, ay: Float, bias: Float) {
        if (ax.isFinite() && ay.isFinite() && bias.isFinite()) {
            splitScreenXAxis.set(floatArrayOf(ax, ay, bias))
        }
    }

    /**
     * Lock-free toggle & touch position update for the single-pass GPU 2.5x Focus Loupe Magnifier.
     */
    fun updateLoupe(enabled: Boolean, screenX: Float, screenY: Float, zoom: Float = 2.5f) {
        loupeState.set(
            floatArrayOf(
                if (enabled) 1f else 0f,
                screenX.coerceIn(0.05f, 0.95f),
                screenY.coerceIn(0.05f, 0.95f),
                0.21f,
                zoom.coerceIn(1.5f, 4.0f)
            )
        )
    }

    /** Queues a 3D LUT texture upload onto slot 0 (clears slots 1 & 2 for single-LUT mode). */
    fun uploadLut(lut: Lut3DData) {
        uploadLutSlot(0, lut)
        clearLutSlot(1)
        clearLutSlot(2)
    }

    /** Queues a 3D LUT texture upload onto a specific hardware slot (`0..2`). */
    fun uploadLutSlot(slotIndex: Int, lut: Lut3DData) {
        if (slotIndex !in 0..2) return
        clearLutFlags[slotIndex].set(false)
        pendingLutUploads[slotIndex].set(lut)
    }

    /** Queues a baked 256x1 RGB Tone Curve 1D LUT texture upload onto the GL thread. */
    fun uploadToneCurve(curve: ToneCurveTextureData) {
        pendingToneCurveUpload.set(curve)
    }

    /** Clears a specific 3D LUT slot (`0..2`). */
    fun clearLutSlot(slotIndex: Int) {
        if (slotIndex !in 0..2) return
        pendingLutUploads[slotIndex].set(null)
        clearLutFlags[slotIndex].set(true)
    }

    /** Clears all active 3D LUT texture bindings across slots 0..2. */
    fun clearLut() {
        for (i in 0..2) {
            pendingLutUploads[i].set(null)
            clearLutFlags[i].set(true)
        }
    }

    /** Attaches a MediaCodec input [Surface] directly to the single-pass GPU render loop. */
    fun attachDirectEncoderSurface(surface: Surface, width: Int, height: Int) {
        glHandler.post {
            if (isReleased.get() || !surface.isValid) return@post
            ensureGlInitialized()
            detachDirectEncoderInternal()
            val config = eglConfig ?: return@post
            val eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay,
                config,
                surface,
                intArrayOf(EGL14.EGL_NONE),
                0
            )
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                directEncoderTarget = DirectEncoderTarget(surface, eglSurface, width, height)
            }
        }
    }

    /** Detaches the direct MediaCodec input [Surface] cleanly on the GL thread. */
    fun detachDirectEncoderSurface(onDetached: (() -> Unit)? = null) {
        glHandler.post {
            detachDirectEncoderInternal()
            onDetached?.invoke()
        }
    }

    private fun detachDirectEncoderInternal() {
        val current = directEncoderTarget ?: return
        directEncoderTarget = null
        if (eglDisplay != EGL14.EGL_NO_DISPLAY && current.eglSurface != EGL14.EGL_NO_SURFACE) {
            makePbufferCurrent()
            EGL14.eglDestroySurface(eglDisplay, current.eglSurface)
        }
    }

    /**
     * Captures the current GPU camera frame directly through the single-pass shader into an
     * offscreen FBO (and optionally a clean raw bypass frame for Dual-Save).
     */
    fun capturePhotoFrame(
        includeCleanOriginal: Boolean,
        onComplete: (Result<PhotoCaptureResult>) -> Unit
    ) {
        glHandler.post {
            if (isReleased.get() || !glInitialized || oesTextureId == 0) {
                onComplete(Result.failure(IllegalStateException("GL pipeline not initialized")))
                return@post
            }
            try {
                if (!makePbufferCurrent()) {
                    onComplete(Result.failure(IllegalStateException("Unable to bind offscreen EGL context")))
                    return@post
                }
                processPendingLutChanges()

                val previewTarget = outputTargets.values.firstOrNull { it.isPreview }
                    ?: outputTargets.values.firstOrNull()
                val captureW = (previewTarget?.surfaceOutput?.size?.width ?: inputWidth).coerceAtMost(2560)
                val captureH = (previewTarget?.surfaceOutput?.size?.height ?: inputHeight).coerceAtMost(2560)

                val matrix = FloatArray(16)
                if (previewTarget != null) {
                    previewTarget.surfaceOutput.updateTransformMatrix(matrix, surfaceTexMatrix)
                } else {
                    System.arraycopy(surfaceTexMatrix, 0, matrix, 0, 16)
                }

                val snap = uniformSnapshot.get()
                val graded = renderToBitmap(
                    width = captureW,
                    height = captureH,
                    texMatrix = matrix,
                    uniforms = snap.copyForCapture(bypassCC = false)
                )

                val clean = if (includeCleanOriginal) {
                    renderToBitmap(
                        width = captureW,
                        height = captureH,
                        texMatrix = matrix,
                        uniforms = snap.copyForCapture(bypassCC = true)
                    )
                } else {
                    null
                }

                onComplete(Result.success(PhotoCaptureResult(graded, clean)))
            } catch (t: Throwable) {
                Log.e(TAG, "GPU photo capture failed", t)
                onComplete(Result.failure(t))
            }
        }
    }

    /**
     * Captures a lightweight downscaled GPU FBO snapshot on demand (only when the user triggers
     * AI Colorist viewfinder prompting or opens the QR Preset Scanner — never during idle 60fps preview).
     */
    fun capturePreviewSnapshot(
        maxDimension: Int = 512,
        bypassCC: Boolean = false,
        onComplete: (Result<Bitmap>) -> Unit
    ) {
        glHandler.post {
            if (isReleased.get() || !glInitialized || oesTextureId == 0) {
                onComplete(Result.failure(IllegalStateException("GL pipeline not initialized")))
                return@post
            }
            try {
                if (!makePbufferCurrent()) {
                    onComplete(Result.failure(IllegalStateException("Unable to bind offscreen EGL context")))
                    return@post
                }
                processPendingLutChanges()

                val previewTarget = outputTargets.values.firstOrNull { it.isPreview }
                    ?: outputTargets.values.firstOrNull()
                val srcW = (previewTarget?.surfaceOutput?.size?.width ?: inputWidth).coerceAtLeast(1)
                val srcH = (previewTarget?.surfaceOutput?.size?.height ?: inputHeight).coerceAtLeast(1)
                val scale = maxDimension.toFloat() / maxOf(srcW, srcH).coerceAtLeast(1)
                val targetW = (srcW * scale).toInt().coerceIn(64, maxDimension)
                val targetH = (srcH * scale).toInt().coerceIn(64, maxDimension)

                val matrix = FloatArray(16)
                if (previewTarget != null) {
                    previewTarget.surfaceOutput.updateTransformMatrix(matrix, surfaceTexMatrix)
                } else {
                    System.arraycopy(surfaceTexMatrix, 0, matrix, 0, 16)
                }

                val snap = uniformSnapshot.get()
                val bmp = renderToBitmap(
                    width = targetW,
                    height = targetH,
                    texMatrix = matrix,
                    uniforms = snap.copyForCapture(bypassCC = bypassCC)
                )
                onComplete(Result.success(bmp))
            } catch (t: Throwable) {
                Log.e(TAG, "Preview snapshot failed", t)
                onComplete(Result.failure(t))
            }
        }
    }

    override fun onInputSurface(request: SurfaceRequest) {
        glHandler.post {
            if (isReleased.get()) {
                request.willNotProvideSurface()
                return@post
            }
            ensureGlInitialized()
            makePbufferCurrent()

            inputSurfaceTexture?.setOnFrameAvailableListener(null)
            inputSurface?.release()
            inputSurfaceTexture?.release()

            inputWidth = request.resolution.width
            inputHeight = request.resolution.height

            val st = SurfaceTexture(oesTextureId).apply {
                setDefaultBufferSize(inputWidth, inputHeight)
                setOnFrameAvailableListener({ renderCurrentFrame() }, glHandler)
            }
            val surface = Surface(st)
            inputSurfaceTexture = st
            inputSurface = surface

            request.provideSurface(surface, glExecutor) {
                st.setOnFrameAvailableListener(null)
                st.release()
                surface.release()
                if (inputSurfaceTexture === st) {
                    inputSurfaceTexture = null
                    inputSurface = null
                }
            }
        }
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        glHandler.post {
            if (isReleased.get()) {
                surfaceOutput.close()
                return@post
            }
            ensureGlInitialized()

            val surface = surfaceOutput.getSurface(glExecutor) {
                removeOutputTarget(surfaceOutput)
                surfaceOutput.close()
            }

            if (!surface.isValid) {
                surfaceOutput.close()
                return@post
            }

            val config = eglConfig ?: return@post
            val eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay,
                config,
                surface,
                intArrayOf(EGL14.EGL_NONE),
                0
            )
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                val err = EGL14.eglGetError()
                Log.e(TAG, "Failed to create EGLSurface for CameraX output target=${surfaceOutput.targets} (eglErr=0x${err.toString(16)})")
                surfaceOutput.close()
                return@post
            }
            EGL14.eglGetError()

            // CameraEffect.PREVIEW == 1; VIDEO_CAPTURE == 2
            val isPreview = (surfaceOutput.targets and 1) != 0
            outputTargets[surfaceOutput] = OutputTarget(
                surfaceOutput = surfaceOutput,
                surface = surface,
                eglSurface = eglSurface,
                isPreview = isPreview
            )
        }
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        histogramScope.cancel()
        glHandler.post {
            detachDirectEncoderInternal()
            outputTargets.values.forEach { target ->
                if (target.eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, target.eglSurface)
                }
                target.surfaceOutput.close()
            }
            outputTargets.clear()

            inputSurfaceTexture?.setOnFrameAvailableListener(null)
            inputSurfaceTexture?.release()
            inputSurfaceTexture = null
            inputSurface?.release()
            inputSurface = null

            if (glInitialized) {
                makePbufferCurrent()
                if (histFboId != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(histFboId), 0)
                if (histTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(histTexId), 0)
                for (i in 0..2) {
                    if (lutTextureIds[i] != 0) GLES30.glDeleteTextures(1, intArrayOf(lutTextureIds[i]), 0)
                }
                if (toneCurveTextureId != 0) GLES30.glDeleteTextures(1, intArrayOf(toneCurveTextureId), 0)
                if (fallbackLutTextureId != 0) GLES30.glDeleteTextures(1, intArrayOf(fallbackLutTextureId), 0)
                if (oesTextureId != 0) GLES30.glDeleteTextures(1, intArrayOf(oesTextureId), 0)
                if (programId != 0) GLES30.glDeleteProgram(programId)

                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                if (pbufferSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, pbufferSurface)
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                }
                EGL14.eglTerminate(eglDisplay)
                glInitialized = false
            }
            glThread.quitSafely()
        }
    }

    private fun removeOutputTarget(surfaceOutput: SurfaceOutput) {
        val removed = outputTargets.remove(surfaceOutput) ?: return
        if (eglDisplay != EGL14.EGL_NO_DISPLAY && removed.eglSurface != EGL14.EGL_NO_SURFACE) {
            makePbufferCurrent()
            EGL14.eglDestroySurface(eglDisplay, removed.eglSurface)
        }
    }

    private fun renderCurrentFrame() {
        val st = inputSurfaceTexture ?: return
        if (isReleased.get() || !glInitialized) return

        val passStartNs = System.nanoTime()
        if (EGL14.eglGetCurrentContext() != eglContext) {
            makePbufferCurrent()
        }
        try {
            st.updateTexImage()
            st.getTransformMatrix(surfaceTexMatrix)
            // Drain any non-fatal emulator EGL_BAD_ATTRIBUTE (0x32c0 EGL_PROTECTED_CONTENT_EXT)
            // emitted internally by Android's SurfaceTexture/GLConsumer on emulated GPU drivers.
            EGL14.eglGetError()
        } catch (e: Exception) {
            Log.w(TAG, "updateTexImage skipped", e)
            return
        }

        processPendingLutChanges()

        val timestampNs = st.timestamp
        val timeSec = (passStartNs - startTimeNs) / 1_000_000_000f
        val snapshot = uniformSnapshot.get()

        val iterator = outputTargets.values.iterator()
        while (iterator.hasNext()) {
            val target = iterator.next()
            if (!target.surface.isValid) continue

            if (!makeSurfaceCurrent(target.eglSurface)) {
                continue
            }

            target.surfaceOutput.updateTransformMatrix(outputTexMatrix, surfaceTexMatrix)
            val w = target.surfaceOutput.size.width.coerceAtLeast(1)
            val h = target.surfaceOutput.size.height.coerceAtLeast(1)
            GLES30.glViewport(0, 0, w, h)

            drawUberShaderPass(
                texMatrix = outputTexMatrix,
                uniforms = snapshot,
                isPreviewSurface = target.isPreview,
                timeSec = timeSec,
                viewportWidth = w,
                viewportHeight = h
            )

            if (!target.isPreview && timestampNs > 0L) {
                EGLExt.eglPresentationTimeANDROID(eglDisplay, target.eglSurface, timestampNs)
            }
            if (!EGL14.eglSwapBuffers(eglDisplay, target.eglSurface)) {
                EGL14.eglGetError()
            }
        }

        // Render to optional direct MediaCodec encoder target (fallback when CameraX EncoderProfiles unavailable)
        val directEnc = directEncoderTarget
        if (directEnc != null && directEnc.surface.isValid) {
            if (makeSurfaceCurrent(directEnc.eglSurface)) {
                val previewTarget = outputTargets.values.firstOrNull { it.isPreview }
                if (previewTarget != null) {
                    previewTarget.surfaceOutput.updateTransformMatrix(outputTexMatrix, surfaceTexMatrix)
                } else {
                    System.arraycopy(surfaceTexMatrix, 0, outputTexMatrix, 0, 16)
                }
                GLES30.glViewport(0, 0, directEnc.width, directEnc.height)
                drawUberShaderPass(
                    texMatrix = outputTexMatrix,
                    uniforms = snapshot,
                    isPreviewSurface = false,
                    timeSec = timeSec,
                    viewportWidth = directEnc.width,
                    viewportHeight = directEnc.height
                )
                EGLExt.eglPresentationTimeANDROID(
                    eglDisplay,
                    directEnc.eglSurface,
                    if (timestampNs > 0L) timestampNs else System.nanoTime()
                )
                if (!EGL14.eglSwapBuffers(eglDisplay, directEnc.eglSurface)) {
                    EGL14.eglGetError()
                }
            }
        }

        val passDurationMs = (System.nanoTime() - passStartNs) / 1_000_000f

        // Compute GPU-downsampled 32x32 RGB Histogram throttled to ~12 FPS only when HUD is visible
        frameCounter++
        val histNowNs = System.nanoTime()
        if (snapshot.computeHistogram &&
            !histogramBusy.get() &&
            (histNowNs - lastHistogramTimeNs) >= HISTOGRAM_MIN_INTERVAL_NS
        ) {
            lastHistogramTimeNs = histNowNs
            computeGpuHistogram(snapshot, timeSec)
        }

        // Update live FPS telemetry every 500ms
        fpsFrameCount++
        val nowNs = System.nanoTime()
        val elapsedNs = nowNs - fpsWindowStartNs
        if (elapsedNs >= 500_000_000L) {
            val fps = ((fpsFrameCount * 1_000_000_000.0) / elapsedNs).toInt().coerceIn(1, 120)
            fpsFrameCount = 0
            fpsWindowStartNs = nowNs
            onTelemetryUpdate(fps, passDurationMs)
        }
    }

    private fun drawUberShaderPass(
        texMatrix: FloatArray,
        uniforms: ShaderUniformSnapshot,
        isPreviewSurface: Boolean,
        timeSec: Float,
        viewportWidth: Int,
        viewportHeight: Int
    ) {
        GLES30.glUseProgram(programId)

        GLES30.glUniformMatrix4fv(uTexMatrixLoc, 1, false, texMatrix, 0)
        GLES30.glUniform1i(uBypassCCLoc, if (uniforms.bypassCC) 1 else 0)
        GLES30.glUniform1i(uIsPreviewSurfaceLoc, if (isPreviewSurface) 1 else 0)
        GLES30.glUniform1i(uShowFocusPeakingLoc, if (uniforms.showFocusPeaking) 1 else 0)
        GLES30.glUniform1i(uShowZebrasLoc, if (uniforms.showExposureZebras) 1 else 0)
        GLES30.glUniform1i(uShowFalseColorLoc, if (uniforms.showFalseColor) 1 else 0)
        GLES30.glUniform1f(uFrontSensorBoostLoc, uniforms.frontSensorBoost)
        GLES30.glUniform1f(uDesqueezeFactorLoc, uniforms.desqueezeFactor)
        GLES30.glUniform1i(uSplitWipeEnabledLoc, if (uniforms.splitWipeEnabled) 1 else 0)
        GLES30.glUniform1f(uSplitWipeXLoc, uniforms.splitWipeX)
        val splitAxis = splitScreenXAxis.get()
        val yAxis = screenYAxis.get()
        GLES30.glUniform3f(uSplitScreenXAxisLoc, splitAxis[0], splitAxis[1], splitAxis[2])
        GLES30.glUniform3f(uScreenYAxisLoc, yAxis[0], yAxis[1], yAxis[2])

        // 2.5x GPU Focus Loupe Magnifier (Preview-only, exact inverse affine projection into GL UV)
        val loupe = loupeState.get()
        val loupeOn = isPreviewSurface && loupe[0] > 0.5f
        GLES30.glUniform1i(uLoupeEnabledLoc, if (loupeOn) 1 else 0)
        if (loupeOn) {
            val sx = loupe[1]
            val sy = loupe[2]
            val dx = sx - splitAxis[2]
            val dy = sy - yAxis[2]
            val det = splitAxis[0] * yAxis[1] - splitAxis[1] * yAxis[0]
            val centerU: Float
            val centerV: Float
            if (kotlin.math.abs(det) > 0.0001f) {
                centerU = ((yAxis[1] * dx - splitAxis[1] * dy) / det).coerceIn(0f, 1f)
                centerV = ((-yAxis[0] * dx + splitAxis[0] * dy) / det).coerceIn(0f, 1f)
            } else {
                centerU = sx
                centerV = 1f - sy
            }
            val scale = loupeViewportScale.get()
            GLES30.glUniform2f(uLoupeCenterScreenLoc, sx, sy)
            GLES30.glUniform2f(uLoupeCenterUvLoc, centerU, centerV)
            GLES30.glUniform2f(uLoupeScaleLoc, scale[0], scale[1])
            GLES30.glUniform1f(uLoupeRadiusLoc, loupe[3])
            GLES30.glUniform1f(uLoupeZoomLoc, loupe[4])
        }
        GLES30.glUniform1iv(uLayerOrderLoc, 5, uniforms.layerOrder, 0)
        GLES30.glUniform1f(uTimeLoc, timeSec)
        GLES30.glUniform2f(
            uTexelSizeLoc,
            1f / viewportWidth.coerceAtLeast(1),
            1f / viewportHeight.coerceAtLeast(1)
        )

        // Tone & Exposure
        GLES30.glUniform1f(uToneMixLoc, uniforms.toneMix)
        GLES30.glUniform1f(uExposureLoc, uniforms.exposure)
        GLES30.glUniform1f(uContrastLoc, uniforms.contrast)
        GLES30.glUniform1f(uHighlightsLoc, uniforms.highlights)
        GLES30.glUniform1f(uShadowsLoc, uniforms.shadows)
        GLES30.glUniform1f(uFadeLoc, uniforms.fade)
        GLES30.glUniform1f(uClarityLoc, uniforms.clarity)
        GLES30.glUniform1f(uSharpnessLoc, uniforms.sharpness)
        GLES30.glUniform1f(uNoiseReductionLoc, uniforms.noiseReduction)

        // 5-Point RGB Tone Curve
        GLES30.glUniform1f(uToneCurveMixLoc, uniforms.toneCurveMix)

        // Color & Split Tone
        GLES30.glUniform1f(uColorMixLoc, uniforms.colorMix)
        GLES30.glUniform1f(uSaturationLoc, uniforms.saturation)
        GLES30.glUniform1f(uVibranceLoc, uniforms.vibrance)
        GLES30.glUniform1f(uTemperatureLoc, uniforms.temperature)
        GLES30.glUniform1f(uTintLoc, uniforms.tint)
        GLES30.glUniform1f(uShadowHueLoc, uniforms.shadowHue)
        GLES30.glUniform1f(uShadowSatLoc, uniforms.shadowSat)
        GLES30.glUniform1f(uHighlightHueLoc, uniforms.highlightHue)
        GLES30.glUniform1f(uHighlightSatLoc, uniforms.highlightSat)

        // Multi-Slot 3D LUTs (slots 0, 1, 2)
        for (slot in 0..2) {
            val slotReady = uniforms.lutSlotActive[slot] == 1 &&
                lutTextureIds[slot] != 0 &&
                activeLutSizes[slot] >= 2f &&
                uniforms.lutSlotWeight[slot] > 0.001f
            effectiveLutActiveBuf[slot] = if (slotReady) 1 else 0
            effectiveLutSizeBuf[slot] = activeLutSizes[slot].coerceAtLeast(2f)
        }
        GLES30.glUniform1iv(uLutActiveLoc, 3, effectiveLutActiveBuf, 0)
        GLES30.glUniform1fv(uLutSizeLoc, 3, effectiveLutSizeBuf, 0)
        GLES30.glUniform1fv(uLutWeightLoc, 3, uniforms.lutSlotWeight, 0)
        GLES30.glUniform1iv(uLutBlendModeLoc, 3, uniforms.lutSlotBlendMode, 0)

        // Cinema Optics
        GLES30.glUniform1f(uOpticsMixLoc, uniforms.opticsMix)
        GLES30.glUniform1f(uHalationThresholdLoc, uniforms.halationThreshold)
        GLES30.glUniform1f(uHalationIntensityLoc, uniforms.halationIntensity)
        GLES30.glUniform1f(uVignetteRadiusLoc, uniforms.vignetteRadius)
        GLES30.glUniform1f(uVignetteSoftnessLoc, uniforms.vignetteSoftness)
        GLES30.glUniform1f(uFilmGrainLoc, uniforms.filmGrain)

        // Texture Unit 0: Camera OES SurfaceTexture
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES30.glUniform1i(uCameraTextureLoc, 0)

        // Texture Unit 1: 3D LUT Slot 0
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(
            GLES30.GL_TEXTURE_3D,
            if (effectiveLutActiveBuf[0] == 1) lutTextureIds[0] else fallbackLutTextureId
        )
        GLES30.glUniform1i(uLutTexLocs[0], 1)

        // Texture Unit 2: 256x1 RGB Tone Curve 1D LUT Texture
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, toneCurveTextureId)
        GLES30.glUniform1i(uToneCurveTextureLoc, 2)

        // Texture Unit 3: 3D LUT Slot 1
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(
            GLES30.GL_TEXTURE_3D,
            if (effectiveLutActiveBuf[1] == 1) lutTextureIds[1] else fallbackLutTextureId
        )
        GLES30.glUniform1i(uLutTexLocs[1], 3)

        // Texture Unit 4: 3D LUT Slot 2
        GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
        GLES30.glBindTexture(
            GLES30.GL_TEXTURE_3D,
            if (effectiveLutActiveBuf[2] == 1) lutTextureIds[2] else fallbackLutTextureId
        )
        GLES30.glUniform1i(uLutTexLocs[2], 4)

        val vb = quadBuffer ?: return
        vb.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, vb)

        vb.position(2)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, vb)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    private fun computeGpuHistogram(uniforms: ShaderUniformSnapshot, timeSec: Float) {
        if (histFboId == 0) return
        makePbufferCurrent()
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, histFboId)
        GLES30.glViewport(0, 0, HISTOGRAM_FBO_SIZE, HISTOGRAM_FBO_SIZE)

        drawUberShaderPass(
            texMatrix = surfaceTexMatrix,
            uniforms = uniforms.copyForCapture(bypassCC = uniforms.bypassCC),
            isPreviewSurface = false,
            timeSec = timeSec,
            viewportWidth = HISTOGRAM_FBO_SIZE,
            viewportHeight = HISTOGRAM_FBO_SIZE
        )

        histPixelBuffer.position(0)
        GLES30.glReadPixels(
            0, 0,
            HISTOGRAM_FBO_SIZE, HISTOGRAM_FBO_SIZE,
            GLES30.GL_RGBA,
            GLES30.GL_UNSIGNED_BYTE,
            histPixelBuffer
        )
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)

        // Copy 4KB RGBA bytes and run binning off the GL thread so preview stays locked at 60 FPS
        val byteCount = HISTOGRAM_FBO_SIZE * HISTOGRAM_FBO_SIZE * 4
        val pixelCopy = ByteArray(byteCount)
        histPixelBuffer.position(0)
        histPixelBuffer.get(pixelCopy)

        if (!histogramBusy.compareAndSet(false, true)) return
        histogramScope.launch {
            try {
                val bins = 32
                val rBins = FloatArray(bins)
                val gBins = FloatArray(bins)
                val bBins = FloatArray(bins)
                val lBins = FloatArray(bins)

                var idx = 0
                while (idx < byteCount) {
                    val r = pixelCopy[idx].toInt() and 0xFF
                    val g = pixelCopy[idx + 1].toInt() and 0xFF
                    val b = pixelCopy[idx + 2].toInt() and 0xFF
                    idx += 4
                    val l = (0.2126f * r + 0.7152f * g + 0.0722f * b).toInt().coerceIn(0, 255)
                    rBins[r shr 3] += 1f
                    gBins[g shr 3] += 1f
                    bBins[b shr 3] += 1f
                    lBins[l shr 3] += 1f
                }

                var maxVal = 1f
                for (i in 0 until bins) {
                    if (rBins[i] > maxVal) maxVal = rBins[i]
                    if (gBins[i] > maxVal) maxVal = gBins[i]
                    if (bBins[i] > maxVal) maxVal = bBins[i]
                    if (lBins[i] > maxVal) maxVal = lBins[i]
                }
                for (i in 0 until bins) {
                    rBins[i] /= maxVal
                    gBins[i] /= maxVal
                    bBins[i] /= maxVal
                    lBins[i] /= maxVal
                }
                onHistogramUpdate(HistogramData(rBins, gBins, bBins, lBins))
            } finally {
                histogramBusy.set(false)
            }
        }
    }

    private fun renderToBitmap(
        width: Int,
        height: Int,
        texMatrix: FloatArray,
        uniforms: ShaderUniformSnapshot
    ): Bitmap {
        val fboIds = IntArray(1)
        val texIds = IntArray(1)
        GLES30.glGenFramebuffers(1, fboIds, 0)
        GLES30.glGenTextures(1, texIds, 0)

        val fbo = fboIds[0]
        val tex = texIds[0]

        try {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
                width, height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null
            )
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
            GLES30.glFramebufferTexture2D(
                GLES30.GL_FRAMEBUFFER,
                GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D,
                tex,
                0
            )
            GLES30.glViewport(0, 0, width, height)

            // Flip Y for Bitmap top-left origin
            val flippedMatrix = FloatArray(16)
            val flipY = FloatArray(16).apply {
                Matrix.setIdentityM(this, 0)
                Matrix.translateM(this, 0, 0f, 1f, 0f)
                Matrix.scaleM(this, 0, 1f, -1f, 1f)
            }
            Matrix.multiplyMM(flippedMatrix, 0, texMatrix, 0, flipY, 0)

            drawUberShaderPass(
                texMatrix = flippedMatrix,
                uniforms = uniforms,
                isPreviewSurface = false,
                timeSec = (System.nanoTime() - startTimeNs) / 1_000_000_000f,
                viewportWidth = width,
                viewportHeight = height
            )

            val pixelBuf = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixelBuf)
            pixelBuf.rewind()

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.copyPixelsFromBuffer(pixelBuf)
            return bitmap
        } finally {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glDeleteTextures(1, texIds, 0)
            GLES30.glDeleteFramebuffers(1, fboIds, 0)
        }
    }

    private fun processPendingLutChanges() {
        val pendingCurve = pendingToneCurveUpload.getAndSet(null)
        if (pendingCurve != null && toneCurveTextureId != 0) {
            val curveBuf = pendingCurve.rgbaBuffer.duplicate()
            curveBuf.position(0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, toneCurveTextureId)
            GLES30.glTexSubImage2D(
                GLES30.GL_TEXTURE_2D, 0, 0, 0,
                pendingCurve.width, 1,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, curveBuf
            )
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        }

        for (slot in 0..2) {
            if (clearLutFlags[slot].getAndSet(false)) {
                activeLutSizes[slot] = 0f
            }
            val lut = pendingLutUploads[slot].getAndSet(null) ?: continue
            if (lutTextureIds[slot] == 0) {
                val ids = IntArray(1)
                GLES30.glGenTextures(1, ids, 0)
                lutTextureIds[slot] = ids[0]
            }
            GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTextureIds[slot])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_R, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)

            val buf = lut.rgbaBuffer.duplicate()
            buf.position(0)
            GLES30.glTexImage3D(
                GLES30.GL_TEXTURE_3D,
                0,
                GLES30.GL_RGBA8,
                lut.size,
                lut.size,
                lut.size,
                0,
                GLES30.GL_RGBA,
                GLES30.GL_UNSIGNED_BYTE,
                buf
            )
            GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, 0)
            activeLutSizes[slot] = lut.size.toFloat()
        }
    }

    private fun ensureGlInitialized() {
        if (glInitialized) return

        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

        val configCandidates = listOf(
            intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                EGL_RECORDABLE_ANDROID, 1,
                EGL14.EGL_NONE
            ),
            intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                EGL14.EGL_NONE
            ),
            intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        var chosen: EGLConfig? = null
        for (attribs in configCandidates) {
            if (EGL14.eglChooseConfig(eglDisplay, attribs, 0, configs, 0, 1, numConfigs, 0) &&
                numConfigs[0] > 0 && configs[0] != null
            ) {
                chosen = configs[0]
                break
            }
        }
        eglConfig = chosen ?: error("No compatible OpenGL ES 3.0 EGLConfig found")

        val ctxAttribs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 3,
            EGL14.EGL_NONE
        )
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)

        pbufferSurface = EGL14.eglCreatePbufferSurface(
            eglDisplay,
            eglConfig,
            intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE),
            0
        )
        makePbufferCurrent()

        programId = createProgram(PixiUberShader.VERTEX_SHADER, PixiUberShader.FRAGMENT_SHADER)
        resolveUniformLocations()

        quadBuffer = ByteBuffer.allocateDirect(FULLSCREEN_QUAD.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(FULLSCREEN_QUAD)
                position(0)
            }

        // Create external OES texture for camera frames
        val oesIds = IntArray(1)
        GLES30.glGenTextures(1, oesIds, 0)
        oesTextureId = oesIds[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        // Create complete 1x1x1 fallback 3D texture for sampler3D completeness
        val dummyIds = IntArray(1)
        GLES30.glGenTextures(1, dummyIds, 0)
        fallbackLutTextureId = dummyIds[0]
        val dummyPixel = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).apply {
            put(255.toByte()); put(255.toByte()); put(255.toByte()); put(255.toByte()); position(0)
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, fallbackLutTextureId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_R, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage3D(
            GLES30.GL_TEXTURE_3D, 0, GLES30.GL_RGBA8,
            1, 1, 1, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, dummyPixel
        )
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, 0)

        // Create 256x1 RGBA8 1D Tone Curve LUT texture (identity by default)
        val curveIds = IntArray(1)
        GLES30.glGenTextures(1, curveIds, 0)
        toneCurveTextureId = curveIds[0]
        val identityCurve = ToneCurveBaker.identityTexture()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, toneCurveTextureId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            identityCurve.width, 1, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, identityCurve.rgbaBuffer
        )
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

        // Create 32x32 Histogram FBO
        initHistogramFbo()

        glInitialized = true
    }

    private fun initHistogramFbo() {
        val fbo = IntArray(1)
        val tex = IntArray(1)
        GLES30.glGenFramebuffers(1, fbo, 0)
        GLES30.glGenTextures(1, tex, 0)
        histFboId = fbo[0]
        histTexId = tex[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, histTexId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
            HISTOGRAM_FBO_SIZE, HISTOGRAM_FBO_SIZE, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, histFboId)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER,
            GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D,
            histTexId,
            0
        )
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun makeSurfaceCurrent(surface: EGLSurface): Boolean {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || surface == EGL14.EGL_NO_SURFACE || eglContext == EGL14.EGL_NO_CONTEXT) {
            return false
        }
        if (EGL14.eglGetCurrentContext() == eglContext &&
            EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW) == surface &&
            EGL14.eglGetCurrentSurface(EGL14.EGL_READ) == surface
        ) {
            return true
        }
        val ok = EGL14.eglMakeCurrent(eglDisplay, surface, surface, eglContext)
        // Always drain any non-fatal emulator driver error state after context binding
        EGL14.eglGetError()
        return ok
    }

    private fun makePbufferCurrent(): Boolean {
        return makeSurfaceCurrent(pbufferSurface)
    }

    private fun resolveUniformLocations() {
        uTexMatrixLoc = GLES30.glGetUniformLocation(programId, "uTexMatrix")
        uCameraTextureLoc = GLES30.glGetUniformLocation(programId, "uCameraTexture")
        uLutTexLocs[0] = GLES30.glGetUniformLocation(programId, "uLutTex0")
        uLutTexLocs[1] = GLES30.glGetUniformLocation(programId, "uLutTex1")
        uLutTexLocs[2] = GLES30.glGetUniformLocation(programId, "uLutTex2")
        uToneCurveTextureLoc = GLES30.glGetUniformLocation(programId, "uToneCurveTexture")
        uBypassCCLoc = GLES30.glGetUniformLocation(programId, "uBypassCC")
        uIsPreviewSurfaceLoc = GLES30.glGetUniformLocation(programId, "uIsPreviewSurface")
        uShowFocusPeakingLoc = GLES30.glGetUniformLocation(programId, "uShowFocusPeaking")
        uShowZebrasLoc = GLES30.glGetUniformLocation(programId, "uShowZebras")
        uShowFalseColorLoc = GLES30.glGetUniformLocation(programId, "uShowFalseColor")
        uFrontSensorBoostLoc = GLES30.glGetUniformLocation(programId, "uFrontSensorBoost")
        uDesqueezeFactorLoc = GLES30.glGetUniformLocation(programId, "uDesqueezeFactor")
        uSplitWipeEnabledLoc = GLES30.glGetUniformLocation(programId, "uSplitWipeEnabled")
        uSplitWipeXLoc = GLES30.glGetUniformLocation(programId, "uSplitWipeX")
        uSplitScreenXAxisLoc = GLES30.glGetUniformLocation(programId, "uSplitScreenXAxis")
        uScreenYAxisLoc = GLES30.glGetUniformLocation(programId, "uScreenYAxis")
        uLoupeEnabledLoc = GLES30.glGetUniformLocation(programId, "uLoupeEnabled")
        uLoupeCenterScreenLoc = GLES30.glGetUniformLocation(programId, "uLoupeCenterScreen")
        uLoupeCenterUvLoc = GLES30.glGetUniformLocation(programId, "uLoupeCenterUv")
        uLoupeScaleLoc = GLES30.glGetUniformLocation(programId, "uLoupeScale")
        uLoupeRadiusLoc = GLES30.glGetUniformLocation(programId, "uLoupeRadius")
        uLoupeZoomLoc = GLES30.glGetUniformLocation(programId, "uLoupeZoom")
        uLayerOrderLoc = GLES30.glGetUniformLocation(programId, "uLayerOrder")
        uTimeLoc = GLES30.glGetUniformLocation(programId, "uTime")
        uTexelSizeLoc = GLES30.glGetUniformLocation(programId, "uTexelSize")

        uToneMixLoc = GLES30.glGetUniformLocation(programId, "uToneMix")
        uExposureLoc = GLES30.glGetUniformLocation(programId, "uExposure")
        uContrastLoc = GLES30.glGetUniformLocation(programId, "uContrast")
        uHighlightsLoc = GLES30.glGetUniformLocation(programId, "uHighlights")
        uShadowsLoc = GLES30.glGetUniformLocation(programId, "uShadows")
        uFadeLoc = GLES30.glGetUniformLocation(programId, "uFade")
        uClarityLoc = GLES30.glGetUniformLocation(programId, "uClarity")
        uSharpnessLoc = GLES30.glGetUniformLocation(programId, "uSharpness")
        uNoiseReductionLoc = GLES30.glGetUniformLocation(programId, "uNoiseReduction")

        uToneCurveMixLoc = GLES30.glGetUniformLocation(programId, "uToneCurveMix")

        uColorMixLoc = GLES30.glGetUniformLocation(programId, "uColorMix")
        uSaturationLoc = GLES30.glGetUniformLocation(programId, "uSaturation")
        uVibranceLoc = GLES30.glGetUniformLocation(programId, "uVibrance")
        uTemperatureLoc = GLES30.glGetUniformLocation(programId, "uTemperature")
        uTintLoc = GLES30.glGetUniformLocation(programId, "uTint")
        uShadowHueLoc = GLES30.glGetUniformLocation(programId, "uShadowHue")
        uShadowSatLoc = GLES30.glGetUniformLocation(programId, "uShadowSat")
        uHighlightHueLoc = GLES30.glGetUniformLocation(programId, "uHighlightHue")
        uHighlightSatLoc = GLES30.glGetUniformLocation(programId, "uHighlightSat")

        uLutActiveLoc = GLES30.glGetUniformLocation(programId, "uLutActive")
        uLutSizeLoc = GLES30.glGetUniformLocation(programId, "uLutSize")
        uLutWeightLoc = GLES30.glGetUniformLocation(programId, "uLutWeight")
        uLutBlendModeLoc = GLES30.glGetUniformLocation(programId, "uLutBlendMode")

        uOpticsMixLoc = GLES30.glGetUniformLocation(programId, "uOpticsMix")
        uHalationThresholdLoc = GLES30.glGetUniformLocation(programId, "uHalationThreshold")
        uHalationIntensityLoc = GLES30.glGetUniformLocation(programId, "uHalationIntensity")
        uVignetteRadiusLoc = GLES30.glGetUniformLocation(programId, "uVignetteRadius")
        uVignetteSoftnessLoc = GLES30.glGetUniformLocation(programId, "uVignetteSoftness")
        uFilmGrainLoc = GLES30.glGetUniformLocation(programId, "uFilmGrain")
    }

    private fun createProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vShader = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fShader = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vShader)
        GLES30.glAttachShader(program, fShader)
        GLES30.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(program)
            GLES30.glDeleteProgram(program)
            throw IllegalStateException("GLSL program link failed: $log")
        }
        GLES30.glDeleteShader(vShader)
        GLES30.glDeleteShader(fShader)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            throw IllegalStateException("GLSL shader compile failed ($type): $log")
        }
        return shader
    }
}
