package com.example.pixizero.camera

import android.util.Log
import androidx.camera.core.CameraEffect
import androidx.core.util.Consumer
import com.example.pixizero.gl.CameraShaderRenderer

/**
 * CameraX [CameraEffect] routing [CameraEffect.PREVIEW] (and [CameraEffect.VIDEO_CAPTURE] when
 * supported by the hardware encoder profiles) through [CameraShaderRenderer]'s single-pass
 * OpenGL ES 3.0 uber-shader.
 *
 * Because all output targets share the exact same hardware OES input texture and GL context,
 * real-time CC layers and 3D LUTs are burned directly into recorded MP4 video frames at
 * native hardware encoding speed with zero CPU copies.
 */
class PixiCameraEffect(
    renderer: CameraShaderRenderer,
    targets: Int = PREVIEW or VIDEO_CAPTURE
) : CameraEffect(
    targets,
    renderer.glExecutor,
    renderer,
    Consumer { throwable ->
        Log.e("PixiCameraEffect", "CameraX GPU SurfaceProcessor error", throwable)
    }
)
