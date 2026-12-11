package com.crimsoneye.wallpaper.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.crimsoneye.wallpaper.R
import com.crimsoneye.wallpaper.databinding.ActivitySettingsBinding
import com.crimsoneye.wallpaper.settings.IrisColor
import com.crimsoneye.wallpaper.settings.SettingsRepository
import com.crimsoneye.wallpaper.settings.SystemThemeMode
import com.crimsoneye.wallpaper.settings.WallpaperSettings
import java.util.Locale
import kotlin.math.roundToInt

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var settingsRepo: SettingsRepository
    private var current = WallpaperSettings()
    private var isBindingUi = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settingsRepo = SettingsRepository(this)
        current = settingsRepo.load()

        setSupportActionBar(binding.settingsToolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.settingsToolbar.setNavigationOnClickListener { finish() }

        bindValuesToUi(current)
        attachListeners()
    }

    private fun bindValuesToUi(s: WallpaperSettings) {
        isBindingUi = true

        // Display: System Theme & Middle-Upper Clock
        val themeBtnId = when (s.systemThemeMode) {
            SystemThemeMode.FOLLOW_SYSTEM -> R.id.btnThemeSystem
            SystemThemeMode.DARK -> R.id.btnThemeDark
            SystemThemeMode.LIGHT -> R.id.btnThemeLight
        }
        binding.themeToggleGroup.check(themeBtnId)
        binding.switchShowClock.isChecked = s.showClockOverlay

        // Iris Colour selection highlight
        updateIrisSelectionUi(s.irisColor)

        // Phone Sensors: Gyroscope & Proximity
        binding.switchGyroParallax.isChecked = s.gyroParallaxEnabled
        binding.sliderGyroSensitivity.value = snapSliderValue(s.gyroSensitivity, 0.0f, 1.5f, 0.05f)
        binding.valueGyroSensitivity.text = String.format(Locale.US, "%d%%", (s.gyroSensitivity * 100).toInt())
        binding.switchProximityReaction.isChecked = s.proximityReactionEnabled

        // Automation: Auto Iris Colour
        binding.switchAutoIris.isChecked = s.autoIrisColorEnabled

        // Existing Animation & Performance Settings
        binding.switchAnimationEnabled.isChecked = s.animationEnabled
        binding.switchAutoBlink.isChecked = s.autoBlinkEnabled
        binding.switchIdleHorror.isChecked = s.idleHorrorCycleEnabled
        binding.switchBatterySaving.isChecked = s.batterySavingMode

        binding.sliderTouchSensitivity.value = snapSliderValue(s.touchSensitivity, 0.2f, 2.0f, 0.05f)
        binding.valueTouchSensitivity.text = String.format(Locale.US, "%.2fx", s.touchSensitivity)

        binding.sliderAnimationSpeed.value = snapSliderValue(s.animationSpeed, 0.25f, 2.0f, 0.05f)
        binding.valueAnimationSpeed.text = String.format(Locale.US, "%.2fx", s.animationSpeed)

        binding.sliderEyeGlow.value = snapSliderValue(s.eyeGlowIntensity, 0.0f, 2.0f, 0.05f)
        binding.valueEyeGlow.text = String.format(Locale.US, "%d%%", (s.eyeGlowIntensity * 100).toInt())

        binding.sliderGlitchIntensity.value = snapSliderValue(s.glitchIntensity, 0.0f, 1.5f, 0.05f)
        binding.valueGlitchIntensity.text = String.format(Locale.US, "%d%%", (s.glitchIntensity * 100).toInt())

        binding.fpsToggleGroup.check(if (s.targetFps <= 30) R.id.btnFps30 else R.id.btnFps60)
        isBindingUi = false
    }

    private fun snapSliderValue(raw: Float, min: Float, max: Float, step: Float): Float {
        val clamped = raw.coerceIn(min, max)
        val steps = ((clamped - min) / step).roundToInt()
        return (min + steps * step).coerceIn(min, max)
    }

    private fun updateIrisSelectionUi(selected: IrisColor) {
        val rows = listOf(
            IrisColor.CRIMSON to Pair(binding.irisOptionCrimson, binding.checkIrisCrimson),
            IrisColor.ICY_BLUE to Pair(binding.irisOptionIcyBlue, binding.checkIrisIcyBlue),
            IrisColor.PURPLE to Pair(binding.irisOptionPurple, binding.checkIrisPurple),
            IrisColor.EMERALD to Pair(binding.irisOptionEmerald, binding.checkIrisEmerald),
            IrisColor.SILVER_GREY to Pair(binding.irisOptionSilverGrey, binding.checkIrisSilverGrey)
        )
        for ((color, views) in rows) {
            val isActive = color == selected
            views.first.setBackgroundResource(
                if (isActive) R.drawable.bg_iris_option_selected else R.drawable.bg_iris_option_normal
            )
            views.second.visibility = if (isActive) View.VISIBLE else View.INVISIBLE
        }
    }

    private fun selectIrisColor(color: IrisColor) {
        update {
            it.copy(
                irisColor = color,
                autoIrisCurrentIndex = color.index,
                autoIrisLastChangeMs = System.currentTimeMillis()
            )
        }
        updateIrisSelectionUi(color)
    }

    private fun attachListeners() {
        binding.themeToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked && !isBindingUi) {
                val mode = when (checkedId) {
                    R.id.btnThemeDark -> SystemThemeMode.DARK
                    R.id.btnThemeLight -> SystemThemeMode.LIGHT
                    else -> SystemThemeMode.FOLLOW_SYSTEM
                }
                update { it.copy(systemThemeMode = mode) }
            }
        }

        binding.switchShowClock.setOnCheckedChangeListener { _, checked ->
            if (!isBindingUi) update { it.copy(showClockOverlay = checked) }
        }

        binding.irisOptionCrimson.setOnClickListener { selectIrisColor(IrisColor.CRIMSON) }
        binding.irisOptionIcyBlue.setOnClickListener { selectIrisColor(IrisColor.ICY_BLUE) }
        binding.irisOptionPurple.setOnClickListener { selectIrisColor(IrisColor.PURPLE) }
        binding.irisOptionEmerald.setOnClickListener { selectIrisColor(IrisColor.EMERALD) }
        binding.irisOptionSilverGrey.setOnClickListener { selectIrisColor(IrisColor.SILVER_GREY) }

        binding.switchGyroParallax.setOnCheckedChangeListener { _, checked ->
            if (!isBindingUi) update { it.copy(gyroParallaxEnabled = checked) }
        }
        binding.sliderGyroSensitivity.addOnChangeListener { _, value, fromUser ->
            binding.valueGyroSensitivity.text = String.format(Locale.US, "%d%%", (value * 100).toInt())
            if (fromUser && !isBindingUi) update { it.copy(gyroSensitivity = value) }
        }
        binding.switchProximityReaction.setOnCheckedChangeListener { _, checked ->
            if (!isBindingUi) update { it.copy(proximityReactionEnabled = checked) }
        }

        binding.switchAutoIris.setOnCheckedChangeListener { _, checked ->
            if (!isBindingUi) {
                update { s ->
                    if (checked) {
                        val initializedTime =
                            if (s.autoIrisLastChangeMs > 0L) s.autoIrisLastChangeMs else System.currentTimeMillis()
                        val startIdx =
                            if (s.autoIrisLastChangeMs > 0L) s.autoIrisCurrentIndex else s.irisColor.index
                        s.copy(
                            autoIrisColorEnabled = true,
                            autoIrisCurrentIndex = startIdx,
                            autoIrisLastChangeMs = initializedTime
                        )
                    } else {
                        s.copy(autoIrisColorEnabled = false)
                    }
                }
            }
        }

        binding.switchAnimationEnabled.setOnCheckedChangeListener { _, checked ->
            if (!isBindingUi) update { it.copy(animationEnabled = checked) }
        }
        binding.switchAutoBlink.setOnCheckedChangeListener { _, checked ->
            if (!isBindingUi) update { it.copy(autoBlinkEnabled = checked) }
        }
        binding.switchIdleHorror.setOnCheckedChangeListener { _, checked ->
            if (!isBindingUi) update { it.copy(idleHorrorCycleEnabled = checked) }
        }
        binding.switchBatterySaving.setOnCheckedChangeListener { _, checked ->
            if (!isBindingUi) update { it.copy(batterySavingMode = checked) }
        }

        binding.sliderTouchSensitivity.addOnChangeListener { _, value, fromUser ->
            binding.valueTouchSensitivity.text = String.format(Locale.US, "%.2fx", value)
            if (fromUser && !isBindingUi) update { it.copy(touchSensitivity = value) }
        }
        binding.sliderAnimationSpeed.addOnChangeListener { _, value, fromUser ->
            binding.valueAnimationSpeed.text = String.format(Locale.US, "%.2fx", value)
            if (fromUser && !isBindingUi) update { it.copy(animationSpeed = value) }
        }
        binding.sliderEyeGlow.addOnChangeListener { _, value, fromUser ->
            binding.valueEyeGlow.text = String.format(Locale.US, "%d%%", (value * 100).toInt())
            if (fromUser && !isBindingUi) update { it.copy(eyeGlowIntensity = value) }
        }
        binding.sliderGlitchIntensity.addOnChangeListener { _, value, fromUser ->
            binding.valueGlitchIntensity.text = String.format(Locale.US, "%d%%", (value * 100).toInt())
            if (fromUser && !isBindingUi) update { it.copy(glitchIntensity = value) }
        }

        binding.fpsToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked && !isBindingUi) {
                val fps = if (checkedId == R.id.btnFps30) 30 else 60
                update { it.copy(targetFps = fps) }
            }
        }

        binding.btnResetSettings.setOnClickListener {
            current = settingsRepo.reset()
            bindValuesToUi(current)
            Toast.makeText(this, R.string.settings_reset_toast, Toast.LENGTH_SHORT).show()
        }
    }

    private fun update(transform: (WallpaperSettings) -> WallpaperSettings) {
        current = transform(current)
        settingsRepo.save(current)
    }
}
