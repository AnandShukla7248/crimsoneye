package com.crimsoneye.wallpaper.settings

import android.content.Context
import android.content.SharedPreferences

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): WallpaperSettings = WallpaperSettings(
        systemThemeMode = SystemThemeMode.fromPref(
            prefs.getString(KEY_SYSTEM_THEME_MODE, DEFAULT.systemThemeMode.prefValue)
        ),
        showClockOverlay = prefs.getBoolean(KEY_SHOW_CLOCK_OVERLAY, DEFAULT.showClockOverlay),
        irisColor = IrisColor.fromPref(
            prefs.getString(KEY_IRIS_COLOR, DEFAULT.irisColor.prefValue)
        ),
        autoIrisColorEnabled = prefs.getBoolean(KEY_AUTO_IRIS_ENABLED, DEFAULT.autoIrisColorEnabled),
        autoIrisCurrentIndex = prefs.getInt(KEY_AUTO_IRIS_INDEX, DEFAULT.autoIrisCurrentIndex),
        autoIrisLastChangeMs = prefs.getLong(KEY_AUTO_IRIS_LAST_MS, DEFAULT.autoIrisLastChangeMs),
        gyroParallaxEnabled = prefs.getBoolean(KEY_GYRO_PARALLAX, DEFAULT.gyroParallaxEnabled),
        gyroSensitivity = prefs.getFloat(KEY_GYRO_SENSITIVITY, DEFAULT.gyroSensitivity),
        proximityReactionEnabled = prefs.getBoolean(KEY_PROXIMITY_REACTION, DEFAULT.proximityReactionEnabled),
        animationEnabled = prefs.getBoolean(KEY_ANIMATION_ENABLED, DEFAULT.animationEnabled),
        touchSensitivity = prefs.getFloat(KEY_TOUCH_SENSITIVITY, DEFAULT.touchSensitivity),
        animationSpeed = prefs.getFloat(KEY_ANIMATION_SPEED, DEFAULT.animationSpeed),
        eyeGlowIntensity = prefs.getFloat(KEY_EYE_GLOW, DEFAULT.eyeGlowIntensity),
        glitchIntensity = prefs.getFloat(KEY_GLITCH_INTENSITY, DEFAULT.glitchIntensity),
        autoBlinkEnabled = prefs.getBoolean(KEY_AUTO_BLINK, DEFAULT.autoBlinkEnabled),
        idleHorrorCycleEnabled = prefs.getBoolean(KEY_IDLE_HORROR, DEFAULT.idleHorrorCycleEnabled),
        batterySavingMode = prefs.getBoolean(KEY_BATTERY_SAVING, DEFAULT.batterySavingMode),
        targetFps = prefs.getInt(KEY_TARGET_FPS, DEFAULT.targetFps)
    )

    fun save(settings: WallpaperSettings) {
        prefs.edit()
            .putString(KEY_SYSTEM_THEME_MODE, settings.systemThemeMode.prefValue)
            .putBoolean(KEY_SHOW_CLOCK_OVERLAY, settings.showClockOverlay)
            .putString(KEY_IRIS_COLOR, settings.irisColor.prefValue)
            .putBoolean(KEY_AUTO_IRIS_ENABLED, settings.autoIrisColorEnabled)
            .putInt(KEY_AUTO_IRIS_INDEX, settings.autoIrisCurrentIndex)
            .putLong(KEY_AUTO_IRIS_LAST_MS, settings.autoIrisLastChangeMs)
            .putBoolean(KEY_GYRO_PARALLAX, settings.gyroParallaxEnabled)
            .putFloat(KEY_GYRO_SENSITIVITY, settings.gyroSensitivity)
            .putBoolean(KEY_PROXIMITY_REACTION, settings.proximityReactionEnabled)
            .putBoolean(KEY_ANIMATION_ENABLED, settings.animationEnabled)
            .putFloat(KEY_TOUCH_SENSITIVITY, settings.touchSensitivity)
            .putFloat(KEY_ANIMATION_SPEED, settings.animationSpeed)
            .putFloat(KEY_EYE_GLOW, settings.eyeGlowIntensity)
            .putFloat(KEY_GLITCH_INTENSITY, settings.glitchIntensity)
            .putBoolean(KEY_AUTO_BLINK, settings.autoBlinkEnabled)
            .putBoolean(KEY_IDLE_HORROR, settings.idleHorrorCycleEnabled)
            .putBoolean(KEY_BATTERY_SAVING, settings.batterySavingMode)
            .putInt(KEY_TARGET_FPS, settings.targetFps)
            .apply()
    }

    /**
     * Persists only automatic rotation index and wall-clock timestamp so restarting
     * the app or wallpaper keeps the 10-minute sequence consistent without altering manual colour.
     */
    fun persistAutoIrisProgress(nextIndex: Int, nextTimestampMs: Long) {
        prefs.edit()
            .putInt(KEY_AUTO_IRIS_INDEX, nextIndex)
            .putLong(KEY_AUTO_IRIS_LAST_MS, nextTimestampMs)
            .apply()
    }

    fun reset(): WallpaperSettings {
        save(DEFAULT)
        return DEFAULT
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        private const val PREFS_NAME = "crimson_eye_wallpaper_prefs"
        private const val KEY_SYSTEM_THEME_MODE = "system_theme_mode"
        private const val KEY_SHOW_CLOCK_OVERLAY = "show_clock_overlay"
        private const val KEY_IRIS_COLOR = "iris_color"
        private const val KEY_AUTO_IRIS_ENABLED = "auto_iris_color_enabled"
        private const val KEY_AUTO_IRIS_INDEX = "auto_iris_current_index"
        private const val KEY_AUTO_IRIS_LAST_MS = "auto_iris_last_change_ms"
        private const val KEY_GYRO_PARALLAX = "gyro_parallax_enabled"
        private const val KEY_GYRO_SENSITIVITY = "gyro_sensitivity"
        private const val KEY_PROXIMITY_REACTION = "proximity_reaction_enabled"
        private const val KEY_ANIMATION_ENABLED = "animation_enabled"
        private const val KEY_TOUCH_SENSITIVITY = "touch_sensitivity"
        private const val KEY_ANIMATION_SPEED = "animation_speed"
        private const val KEY_EYE_GLOW = "eye_glow_intensity"
        private const val KEY_GLITCH_INTENSITY = "glitch_intensity"
        private const val KEY_AUTO_BLINK = "auto_blink_enabled"
        private const val KEY_IDLE_HORROR = "idle_horror_cycle_enabled"
        private const val KEY_BATTERY_SAVING = "battery_saving_mode"
        private const val KEY_TARGET_FPS = "target_fps"

        val DEFAULT = WallpaperSettings()
    }
}
