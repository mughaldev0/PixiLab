package com.example.pixizero.camera

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import com.example.pixizero.gl.CameraShaderRenderer
import com.example.pixizero.state.CapturedMedia
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Direct GPU-surface H.264 + MP4 recorder used automatically when a device/emulator camera
 * reports zero hardware `EncoderProfiles` for CameraX `VideoCapture`.
 *
 * Attaches its `MediaCodec.createInputSurface()` directly into [CameraShaderRenderer]'s
 * single-pass OpenGL ES 3.0 render loop so live CC layers and 3D LUTs are still burned directly
 * into MP4 video frames with zero CPU copies.
 */
class DirectGpuVideoRecorder(
    private val context: Context,
    private val renderer: CameraShaderRenderer,
    private val onRecordingStateChanged: (isRecording: Boolean, elapsedSeconds: Long) -> Unit,
    private val onMediaSaved: (CapturedMedia) -> Unit,
    private val onError: (String) -> Unit
) {
    companion object {
        private const val TAG = "DirectGpuVideoRecorder"
        private const val MIME_AVC = MediaFormat.MIMETYPE_VIDEO_AVC
    }

    private val recording = AtomicBoolean(false)
    private var workerThread: Thread? = null
    private var codec: MediaCodec? = null
    private var inputSurface: Surface? = null

    val isRecording: Boolean
        get() = recording.get()

    fun start(width: Int = 1280, height: Int = 720, fps: Int = 30) {
        if (!recording.compareAndSet(false, true)) return

        val alignedW = (width / 16) * 16
        val alignedH = (height / 16) * 16
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val displayName = "PIXI_CINEMA_$stamp.mp4"
        val tempFile = File(context.cacheDir, displayName)

        workerThread = Thread({
            var localCodec: MediaCodec? = null
            var localSurface: Surface? = null
            var muxer: MediaMuxer? = null
            var muxerStarted = false
            var videoTrackIndex = -1
            val startMs = System.currentTimeMillis()
            var lastReportedSec = -1L

            try {
                localCodec = MediaCodec.createEncoderByType(MIME_AVC)
                val videoCaps = runCatching {
                    localCodec.codecInfo.getCapabilitiesForType(MIME_AVC).videoCapabilities
                }.getOrNull()

                val safeW = videoCaps?.supportedWidths?.clamp(alignedW) ?: alignedW
                val safeH = videoCaps?.getSupportedHeightsFor(safeW)?.clamp(alignedH) ?: alignedH
                val finalW = (safeW / 16) * 16
                val finalH = (safeH / 16) * 16
                val safeFps = videoCaps?.getSupportedFrameRatesFor(finalW, finalH)
                    ?.clamp(fps.toDouble())?.toInt()?.coerceIn(15, 60) ?: fps
                val targetBitrate = if (finalW >= 1920) 10_000_000 else 6_000_000
                val safeBitrate = videoCaps?.bitrateRange?.clamp(targetBitrate) ?: targetBitrate

                val format = MediaFormat.createVideoFormat(MIME_AVC, finalW, finalH).apply {
                    setInteger(
                        MediaFormat.KEY_COLOR_FORMAT,
                        MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, safeBitrate)
                    setInteger(MediaFormat.KEY_FRAME_RATE, safeFps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }

                localCodec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                localSurface = localCodec.createInputSurface()
                localCodec.start()

                codec = localCodec
                inputSurface = localSurface

                muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                renderer.attachDirectEncoderSurface(localSurface, finalW, finalH)
                onRecordingStateChanged(true, 0L)

                val bufferInfo = MediaCodec.BufferInfo()
                while (recording.get()) {
                    val elapsedSec = (System.currentTimeMillis() - startMs) / 1000L
                    if (elapsedSec != lastReportedSec) {
                        lastReportedSec = elapsedSec
                        onRecordingStateChanged(true, elapsedSec)
                    }
                    drainEncoder(localCodec, muxer, bufferInfo, endOfStream = false, onFormat = { fmt ->
                        if (!muxerStarted) {
                            videoTrackIndex = muxer.addTrack(fmt)
                            muxer.start()
                            muxerStarted = true
                        }
                    }, getTrackIndex = { videoTrackIndex }, isMuxerStarted = { muxerStarted })
                }

                // Signal EOS and drain remaining frames
                renderer.detachDirectEncoderSurface()
                runCatching { localCodec.signalEndOfInputStream() }
                drainEncoder(localCodec, muxer, bufferInfo, endOfStream = true, onFormat = { fmt ->
                    if (!muxerStarted) {
                        videoTrackIndex = muxer.addTrack(fmt)
                        muxer.start()
                        muxerStarted = true
                    }
                }, getTrackIndex = { videoTrackIndex }, isMuxerStarted = { muxerStarted })

                if (muxerStarted) {
                    muxer.stop()
                    val uri = exportTempMp4ToMediaStore(tempFile, displayName)
                    if (uri != null) {
                        onMediaSaved(
                            CapturedMedia(
                                uriString = uri.toString(),
                                isVideo = true,
                                displayName = displayName,
                                timestampMs = System.currentTimeMillis()
                            )
                        )
                    } else {
                        onError("Failed to export MP4 to MediaStore")
                    }
                } else {
                    onError("No video frames encoded")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Direct GPU video recording error", e)
                onError("Video recording failed: ${e.localizedMessage ?: "Encoder error"}")
            } finally {
                recording.set(false)
                renderer.detachDirectEncoderSurface()
                runCatching { localCodec?.stop() }
                runCatching { localCodec?.release() }
                runCatching { localSurface?.release() }
                runCatching { muxer?.release() }
                tempFile.delete()
                codec = null
                inputSurface = null
                onRecordingStateChanged(false, 0L)
            }
        }, "PixiDirectGpuRecorder").apply { start() }
    }

    fun stop() {
        recording.set(false)
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onFormat: (MediaFormat) -> Unit,
        getTrackIndex: () -> Int,
        isMuxerStarted: () -> Boolean
    ) {
        val timeoutUs = if (endOfStream) 10_000L else 10_000L
        var loops = 0
        while (loops < 32) {
            loops++
            val outputIndex = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                    if (loops > 10) break
                }
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    onFormat(encoder.outputFormat)
                }
                outputIndex >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outputIndex)
                    if (encodedData != null) {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size > 0 && isMuxerStarted() && getTrackIndex() >= 0) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(getTrackIndex(), encodedData, bufferInfo)
                        }
                    }
                    encoder.releaseOutputBuffer(outputIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            }
        }
    }

    private fun exportTempMp4ToMediaStore(tempFile: File, displayName: String): Uri? {
        if (!tempFile.exists() || tempFile.length() == 0L) return null
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/PixiZero")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            tempFile.inputStream().use { input ->
                input.copyTo(out)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }
}
