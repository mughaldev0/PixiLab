package com.example.pixizero.data

import android.content.Context
import com.example.pixizero.state.CameraState
import com.example.pixizero.state.CaptureAspectRatio
import com.example.pixizero.state.DriveMode
import com.example.pixizero.state.GridOverlayMode
import com.example.pixizero.state.JpegQualityPreset
import com.example.pixizero.state.SelfTimerOption
import com.example.pixizero.state.VideoFrameRate
import com.example.pixizero.state.VideoResolution
import com.example.pixizero.state.VolumeKeyAction

/**
 * Lightweight SharedPreferences persistence for PIXI ZERO hardware preferences,
 * ease-of-access toggles, and pinned favorite preset IDs so settings survive app restarts.
 */
class SettingsPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("pixi_zero_settings_v1", Context.MODE_PRIVATE)

    fun loadInto(base: CameraState): CameraState {
        return base.copy(
            gridMode = enumOrDefault(prefs.getString(KEY_GRID, null), base.gridMode),
            captureAspectRatio = enumOrDefault(prefs.getString(KEY_ASPECT, null), base.captureAspectRatio),
            videoResolution = enumOrDefault(prefs.getString(KEY_VID_RES, null), base.videoResolution),
            videoFrameRate = enumOrDefault(prefs.getString(KEY_VID_FPS, null), base.videoFrameRate),
            selfTimer = enumOrDefault(prefs.getString(KEY_TIMER, null), base.selfTimer),
            volumeKeyAction = enumOrDefault(prefs.getString(KEY_VOL_ACTION, null), base.volumeKeyAction),
            driveMode = enumOrDefault(prefs.getString(KEY_DRIVE_MODE, null), base.driveMode),
            jpegQuality = enumOrDefault(prefs.getString(KEY_JPEG_QUALITY, null), base.jpegQuality),
            shutterSoundEnabled = prefs.getBoolean(KEY_SHUTTER_SOUND, base.shutterSoundEnabled),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, base.hapticsEnabled),
            dualSaveEnabled = prefs.getBoolean(KEY_DUAL_SAVE, base.dualSaveEnabled),
            archivalFrameStampEnabled = prefs.getBoolean(KEY_EXIF_STAMP, base.archivalFrameStampEnabled),
            mirrorFrontCamera = prefs.getBoolean(KEY_MIRROR_FRONT, base.mirrorFrontCamera),
            frontSensorBoostEnabled = prefs.getBoolean(KEY_FRONT_BOOST, base.frontSensorBoostEnabled),
            keepScreenAwake = prefs.getBoolean(KEY_KEEP_AWAKE, base.keepScreenAwake),
            maxScreenBrightness = prefs.getBoolean(KEY_MAX_BRIGHTNESS, base.maxScreenBrightness),
            swipePresetsEnabled = prefs.getBoolean(KEY_SWIPE_PRESETS, base.swipePresetsEnabled),
            doubleTapFlipLens = prefs.getBoolean(KEY_DOUBLE_TAP_FLIP, base.doubleTapFlipLens),
            showQuickAccessRail = prefs.getBoolean(KEY_QUICK_RAIL, base.showQuickAccessRail),
            showCenterCrosshair = prefs.getBoolean(KEY_CROSSHAIR, base.showCenterCrosshair),
            showSafeAreaGuide = prefs.getBoolean(KEY_SAFE_AREA, base.showSafeAreaGuide),
            showHistogram = prefs.getBoolean(KEY_HISTOGRAM, base.showHistogram),
            showHorizonLevel = prefs.getBoolean(KEY_HORIZON, base.showHorizonLevel),
            favoritePresetIds = prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet(),
            recentPresetIds = prefs.getString(KEY_RECENT_PRESETS, null)
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.take(8)
                ?: emptyList()
        )
    }

    fun saveFrom(state: CameraState) {
        prefs.edit()
            .putString(KEY_GRID, state.gridMode.name)
            .putString(KEY_ASPECT, state.captureAspectRatio.name)
            .putString(KEY_VID_RES, state.videoResolution.name)
            .putString(KEY_VID_FPS, state.videoFrameRate.name)
            .putString(KEY_TIMER, state.selfTimer.name)
            .putString(KEY_VOL_ACTION, state.volumeKeyAction.name)
            .putString(KEY_DRIVE_MODE, state.driveMode.name)
            .putString(KEY_JPEG_QUALITY, state.jpegQuality.name)
            .putBoolean(KEY_SHUTTER_SOUND, state.shutterSoundEnabled)
            .putBoolean(KEY_HAPTICS, state.hapticsEnabled)
            .putBoolean(KEY_DUAL_SAVE, state.dualSaveEnabled)
            .putBoolean(KEY_EXIF_STAMP, state.archivalFrameStampEnabled)
            .putBoolean(KEY_MIRROR_FRONT, state.mirrorFrontCamera)
            .putBoolean(KEY_FRONT_BOOST, state.frontSensorBoostEnabled)
            .putBoolean(KEY_KEEP_AWAKE, state.keepScreenAwake)
            .putBoolean(KEY_MAX_BRIGHTNESS, state.maxScreenBrightness)
            .putBoolean(KEY_SWIPE_PRESETS, state.swipePresetsEnabled)
            .putBoolean(KEY_DOUBLE_TAP_FLIP, state.doubleTapFlipLens)
            .putBoolean(KEY_QUICK_RAIL, state.showQuickAccessRail)
            .putBoolean(KEY_CROSSHAIR, state.showCenterCrosshair)
            .putBoolean(KEY_SAFE_AREA, state.showSafeAreaGuide)
            .putBoolean(KEY_HISTOGRAM, state.showHistogram)
            .putBoolean(KEY_HORIZON, state.showHorizonLevel)
            .putStringSet(KEY_FAVORITES, state.favoritePresetIds)
            .putString(KEY_RECENT_PRESETS, state.recentPresetIds.take(8).joinToString(","))
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    companion object {
        private const val KEY_GRID = "grid_mode"
        private const val KEY_ASPECT = "capture_aspect"
        private const val KEY_VID_RES = "video_res"
        private const val KEY_VID_FPS = "video_fps"
        private const val KEY_TIMER = "self_timer"
        private const val KEY_VOL_ACTION = "volume_key_action"
        private const val KEY_DRIVE_MODE = "drive_mode"
        private const val KEY_JPEG_QUALITY = "jpeg_quality"
        private const val KEY_SHUTTER_SOUND = "shutter_sound"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_DUAL_SAVE = "dual_save"
        private const val KEY_EXIF_STAMP = "exif_stamp"
        private const val KEY_MIRROR_FRONT = "mirror_front"
        private const val KEY_FRONT_BOOST = "front_sensor_boost"
        private const val KEY_KEEP_AWAKE = "keep_awake"
        private const val KEY_MAX_BRIGHTNESS = "max_brightness"
        private const val KEY_SWIPE_PRESETS = "swipe_presets"
        private const val KEY_DOUBLE_TAP_FLIP = "double_tap_flip"
        private const val KEY_QUICK_RAIL = "quick_rail"
        private const val KEY_CROSSHAIR = "crosshair"
        private const val KEY_SAFE_AREA = "safe_area"
        private const val KEY_HISTOGRAM = "histogram"
        private const val KEY_HORIZON = "horizon"
        private const val KEY_FAVORITES = "favorite_presets"
        private const val KEY_RECENT_PRESETS = "recent_presets"
    }
}
