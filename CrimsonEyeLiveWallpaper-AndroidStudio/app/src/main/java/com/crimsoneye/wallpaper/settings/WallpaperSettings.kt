package com.crimsoneye.wallpaper.settings

enum class SystemThemeMode(val prefValue: String) {
    FOLLOW_SYSTEM("system"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromPref(value: String?): SystemThemeMode =
            entries.firstOrNull { it.prefValue == value } ?: FOLLOW_SYSTEM
    }
}

enum class IrisColor(val index: Int, val prefValue: String) {
    CRIMSON(0, "crimson"),
    ICY_BLUE(1, "icy_blue"),
    PURPLE(2, "purple"),
    EMERALD(3, "emerald"),
    SILVER_GREY(4, "silver_grey");

    companion object {
        fun fromPref(value: String?): IrisColor =
            entries.firstOrNull { it.prefValue == value } ?: CRIMSON

        fun fromIndex(idx: Int): IrisColor {
            val size = entries.size
            val norm = ((idx % size) + size) % size
            return entries[norm]
        }
    }
}

data class WallpaperSettings(
    val systemThemeMode: SystemThemeMode = SystemThemeMode.DARK,
    val showClockOverlay: Boolean = true,
    val irisColor: IrisColor = IrisColor.CRIMSON,
    val autoIrisColorEnabled: Boolean = true,
    val autoIrisCurrentIndex: Int = 0,
    val autoIrisLastChangeMs: Long = 0L,
    val gyroParallaxEnabled: Boolean = false,
    val gyroSensitivity: Float = 0.75f,
    val proximityReactionEnabled: Boolean = true,
    val animationEnabled: Boolean = true,
    val touchSensitivity: Float = 1.00f,
    val animationSpeed: Float = 1.00f,
    val eyeGlowIntensity: Float = 1.15f,
    val glitchIntensity: Float = 0.55f,
    val autoBlinkEnabled: Boolean = true,
    val idleHorrorCycleEnabled: Boolean = false,
    val batterySavingMode: Boolean = false,
    val targetFps: Int = 60
) {
    val effectiveFps: Int
        get() = if (batterySavingMode) minOf(targetFps, 30) else targetFps

    fun resolveLightMode(systemIsNightMode: Boolean): Boolean = when (systemThemeMode) {
        SystemThemeMode.FOLLOW_SYSTEM -> !systemIsNightMode
        SystemThemeMode.DARK -> false
        SystemThemeMode.LIGHT -> true
    }

    companion object {
        const val AUTO_IRIS_INTERVAL_MS: Long = 10L * 60L * 1000L
    }
}
