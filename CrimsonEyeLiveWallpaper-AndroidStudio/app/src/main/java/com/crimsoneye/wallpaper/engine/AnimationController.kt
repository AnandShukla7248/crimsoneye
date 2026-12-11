package com.crimsoneye.wallpaper.engine

import com.crimsoneye.wallpaper.settings.IrisColor
import com.crimsoneye.wallpaper.settings.WallpaperSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

class AnimationController : TouchController.Listener {

    var elapsedSec: Float = 0f
        private set
    var gazeX: Float = 0f
        private set
    var gazeY: Float = 0f
        private set
    var blinkAmount: Float = 0f
        private set
    var pupilDilation: Float = 0.24f
        private set
    var longPressCharge: Float = 0f
        private set
    var zoom: Float = 1.0f
        private set
    var redFlash: Float = 0f
        private set
    var microGlitch: Float = 0f
        private set
    var horrorPulse: Float = 0f
        private set

    // Smooth Dark/Light system theme blend (0 = dark, 1 = light)
    var lightModeBlend: Float = 0f
        private set
    private var lightModeInitialized: Boolean = false

    // Smooth 2.5-second iris colour transition state
    var irisFromIndex: Int = 0
        private set
    var irisToIndex: Int = 0
        private set
    var irisBlend: Float = 1.0f
        private set
    private var irisInitialized: Boolean = false

    // Phone gyroscope tilt parallax & proximity wide-eyed alertness
    var proximityAlert: Float = 0f
        private set
    private var smoothTiltX: Float = 0f
    private var smoothTiltY: Float = 0f

    private var activeSensitivity: Float = 1.0f
    private var gazeVelX: Float = 0f
    private var gazeVelY: Float = 0f
    private var idleTargetX: Float = 0f
    private var idleTargetY: Float = 0f
    private var nextSaccadeTimer: Float = 1.6f

    private var tapGazeTimer: Float = 0f
    private var tapGazeX: Float = 0f
    private var tapGazeY: Float = 0f

    private var blinkPhase: Float = -1f
    private var blinkDuration: Float = 0.24f
    private var nextBlinkTimer: Float = 2.8f

    private var tapPupilTimer: Float = 0f
    private var tapPupilIntensity: Float = 0f
    private var nextGlitchTimer: Float = 4.2f
    private var glitchDuration: Float = 0f
    private var horrorCyclePhase: Float = 0f

    override fun onSingleTap(isoX: Float, isoY: Float) {
        tapGazeX = (isoX * 0.46f * activeSensitivity).coerceIn(-MAX_YAW, MAX_YAW)
        tapGazeY = (isoY * 0.38f * activeSensitivity).coerceIn(-MAX_PITCH, MAX_PITCH)
        tapGazeTimer = 0.78f
        gazeVelX += (tapGazeX - gazeX) * 4.2f
        gazeVelY += (tapGazeY - gazeY) * 4.2f

        tapPupilTimer = 0.95f
        tapPupilIntensity = 0.34f
    }

    override fun onDoubleTap(isoX: Float, isoY: Float) {
        onSingleTap(isoX, isoY)
        tapGazeTimer = 1.05f
        tapPupilIntensity = 0.52f
        redFlash = 1.0f
        microGlitch = max(microGlitch, 0.55f)
        glitchDuration = max(glitchDuration, 0.24f)
    }

    override fun onLongPressStart(isoX: Float, isoY: Float) {
        // 2-second hold smoothly escalates dilation, glitch, and zoom with zero UI overlay
    }

    override fun onLongPressEnd() {
        // Charge decays smoothly in update()
    }

    fun triggerBlink() {
        if (blinkPhase < 0f) {
            blinkPhase = 0f
            blinkDuration = 0.21f + Random.nextFloat() * 0.08f
        }
    }

    private fun transitionToIris(targetIdx: Int) {
        val count = IrisColor.entries.size
        val normalized = ((targetIdx % count) + count) % count
        if (!irisInitialized) {
            irisInitialized = true
            irisFromIndex = normalized
            irisToIndex = normalized
            irisBlend = 1.0f
            return
        }
        if (normalized == irisToIndex) return
        irisFromIndex = if (irisBlend > 0.5f) irisToIndex else irisFromIndex
        irisToIndex = normalized
        irisBlend = 0.0f
    }

    fun update(
        dtRaw: Float,
        settings: WallpaperSettings,
        touch: TouchController,
        isResolvedLightMode: Boolean,
        sensorTiltX: Float = 0f,
        sensorTiltY: Float = 0f,
        isProximityNear: Boolean = false,
        onAutoIrisAdvance: ((Int, Long) -> Unit)? = null
    ) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        activeSensitivity = settings.touchSensitivity
        val speed = if (settings.animationEnabled) settings.animationSpeed else 0f
        val animDt = dt * speed
        elapsedSec += animDt

        // 1. Smooth Dark/Light system theme interpolation
        val targetLight = if (isResolvedLightMode) 1.0f else 0.0f
        if (!lightModeInitialized) {
            lightModeInitialized = true
            lightModeBlend = targetLight
        } else {
            lightModeBlend += (targetLight - lightModeBlend) * min(1f, dt * 4.5f)
        }

        // 2. Dynamic Iris Colour & Lifecycle-Safe 10-Minute Rotation
        val irisCount = IrisColor.entries.size
        var desiredIrisIndex = settings.irisColor.index
        if (settings.autoIrisColorEnabled) {
            val nowMs = System.currentTimeMillis()
            val lastMs = if (settings.autoIrisLastChangeMs > 0L) settings.autoIrisLastChangeMs else nowMs
            val elapsedMs = (nowMs - lastMs).coerceAtLeast(0L)
            if (elapsedMs >= WallpaperSettings.AUTO_IRIS_INTERVAL_MS) {
                val steps = (elapsedMs / WallpaperSettings.AUTO_IRIS_INTERVAL_MS).toInt()
                val nextIdx = (settings.autoIrisCurrentIndex + steps) % irisCount
                val alignedMs = lastMs + steps * WallpaperSettings.AUTO_IRIS_INTERVAL_MS
                desiredIrisIndex = nextIdx
                onAutoIrisAdvance?.invoke(nextIdx, alignedMs)
            } else {
                desiredIrisIndex = ((settings.autoIrisCurrentIndex % irisCount) + irisCount) % irisCount
            }
        }
        transitionToIris(desiredIrisIndex)
        if (irisBlend < 1.0f) {
            irisBlend = min(1.0f, irisBlend + dt / IRIS_TRANSITION_SEC)
            if (irisBlend >= 1.0f) {
                irisFromIndex = irisToIndex
            }
        }

        redFlash = max(0f, redFlash - dt * 2.15f)
        if (tapGazeTimer > 0f) tapGazeTimer = max(0f, tapGazeTimer - dt)
        if (tapPupilTimer > 0f) tapPupilTimer = max(0f, tapPupilTimer - dt)

        // 2-second sustained long-press charge
        if (touch.isLongPressing) {
            longPressCharge = min(1.0f, longPressCharge + dt / LONG_PRESS_RAMP_SEC)
            if (longPressCharge > 0.96f && redFlash < 0.15f) {
                redFlash = 0.45f
            }
        } else {
            longPressCharge = max(0f, longPressCharge - dt * 2.2f)
        }

        // Optional idle horror cycle
        if (settings.animationEnabled && settings.idleHorrorCycleEnabled && !touch.isTouching) {
            horrorCyclePhase += animDt * 0.048f
            val cycle = horrorCyclePhase % 1.0f
            if (cycle > 0.76f && cycle < 0.94f) {
                val localT = (cycle - 0.76f) / 0.18f
                horrorPulse = sin(localT * PI).toFloat().coerceAtLeast(0f).pow(1.4f)
            } else {
                horrorPulse = max(0f, horrorPulse - dt * 1.8f)
            }
        } else {
            horrorPulse = max(0f, horrorPulse - dt * 2.5f)
        }

        // Gyroscope tilt smoothing & proximity wide-eyed alertness
        val targetTiltX = if (settings.gyroParallaxEnabled) sensorTiltX.coerceIn(-1f, 1f) else 0f
        val targetTiltY = if (settings.gyroParallaxEnabled) sensorTiltY.coerceIn(-1f, 1f) else 0f
        val tiltLerp = min(1f, dt * 6.5f)
        smoothTiltX += (targetTiltX - smoothTiltX) * tiltLerp
        smoothTiltY += (targetTiltY - smoothTiltY) * tiltLerp

        val targetProx = if (settings.proximityReactionEnabled && isProximityNear) 1.0f else 0.0f
        val proxRate = if (targetProx > proximityAlert) 3.4f else 2.1f
        proximityAlert += (targetProx - proximityAlert) * min(1f, dt * proxRate)

        // Jump-scare zoom + subtle proximity lean-in
        val climax = max(longPressCharge, horrorPulse * 0.92f)
        val climaxZoom = 1.0f + climax.pow(1.65f) * 0.84f
        val proximityZoom = 1.0f + proximityAlert * 0.18f
        val targetZoom = max(climaxZoom, proximityZoom)
        val zoomRate = if (targetZoom > zoom) 5.2f else 3.2f
        zoom += (targetZoom - zoom) * min(1f, dt * zoomRate)

        // Gaze tracking with anatomical limits, gyro parallax & proximity stare lock
        var targetX = idleTargetX
        var targetY = idleTargetY
        val gyroX = smoothTiltX * 0.36f * settings.gyroSensitivity
        val gyroY = smoothTiltY * 0.28f * settings.gyroSensitivity

        if (touch.isTouching) {
            val sens = settings.touchSensitivity
            val clampedX = (touch.touchIsoX * 0.44f * sens).coerceIn(-MAX_YAW, MAX_YAW)
            val clampedY = (touch.touchIsoY * 0.36f * sens).coerceIn(-MAX_PITCH, MAX_PITCH)
            val lockMix = longPressCharge.pow(2.0f) * 0.65f
            targetX = clampedX * (1f - lockMix)
            targetY = clampedY * (1f - lockMix)
        } else if (tapGazeTimer > 0f) {
            targetX = tapGazeX
            targetY = tapGazeY
        } else {
            if (settings.animationEnabled) {
                nextSaccadeTimer -= animDt
                if (nextSaccadeTimer <= 0f) {
                    nextSaccadeTimer = 1.2f + Random.nextFloat() * 2.9f
                    if (Random.nextFloat() < 0.32f || horrorPulse > 0.35f) {
                        idleTargetX = (Random.nextFloat() - 0.5f) * 0.08f
                        idleTargetY = (Random.nextFloat() - 0.5f) * 0.06f
                    } else {
                        idleTargetX = (Random.nextFloat() * 2f - 1f) * 0.36f
                        idleTargetY = (Random.nextFloat() * 2f - 1f) * 0.25f
                    }
                }
                targetX = idleTargetX + sin(elapsedSec * 0.65f) * 0.032f
                targetY = idleTargetY + cos(elapsedSec * 0.52f) * 0.022f
            } else {
                targetX = 0f
                targetY = 0f
            }
            targetX = (targetX * 0.65f + gyroX).coerceIn(-MAX_YAW, MAX_YAW)
            targetY = (targetY * 0.65f + gyroY).coerceIn(-MAX_PITCH, MAX_PITCH)
        }

        if (proximityAlert > 0.01f && !touch.isTouching) {
            val stareLock = proximityAlert * 0.80f
            targetX *= 1f - stareLock
            targetY *= 1f - stareLock
        }

        val isSnapping = touch.isTouching || tapGazeTimer > 0f || proximityAlert > 0.35f
        val stiffness = if (isSnapping) 94.0f else 34.0f
        val damping = if (isSnapping) 16.0f else 10.4f
        gazeVelX += ((targetX - gazeX) * stiffness - gazeVelX * damping) * dt
        gazeVelY += ((targetY - gazeY) * stiffness - gazeVelY * damping) * dt
        gazeX = (gazeX + gazeVelX * dt).coerceIn(-MAX_YAW, MAX_YAW)
        gazeY = (gazeY + gazeVelY * dt).coerceIn(-MAX_PITCH, MAX_PITCH)

        // Natural asymmetric blinking (suppressed during proximity stare or climax)
        if (blinkPhase >= 0f) {
            blinkPhase += dt / blinkDuration
            blinkAmount = when {
                blinkPhase >= 1.0f -> {
                    blinkPhase = -1f
                    0f
                }
                blinkPhase < 0.34f -> {
                    val t = blinkPhase / 0.34f
                    t * t
                }
                else -> {
                    val t = (blinkPhase - 0.34f) / 0.66f
                    1.0f - (1.0f - (1.0f - t).pow(2.2f))
                }
            }
        } else if (settings.animationEnabled && settings.autoBlinkEnabled && climax < 0.45f && proximityAlert < 0.45f) {
            nextBlinkTimer -= animDt
            if (nextBlinkTimer <= 0f) {
                triggerBlink()
                nextBlinkTimer = if (Random.nextFloat() < 0.16f) 0.38f else 2.4f + Random.nextFloat() * 4.4f
            }
        }

        // Biological pupil dilation
        var tapPupilDelta = 0f
        if (tapPupilTimer > 0f) {
            val progress = 1.0f - tapPupilTimer / 0.95f
            tapPupilDelta = if (progress < 0.22f) {
                -0.10f * sin((progress / 0.22f) * PI).toFloat()
            } else {
                val dilT = (progress - 0.22f) / 0.78f
                tapPupilIntensity * sin(dilT * PI).toFloat()
            }
        }

        val baseDilation = 0.22f +
            (if (settings.animationEnabled) sin(elapsedSec * 0.9f) * 0.05f else 0f) +
            (if (touch.isTouching) 0.12f else 0f) +
            tapPupilDelta +
            max(climax * 0.60f, proximityAlert * 0.52f)
        val clampedPupil = baseDilation.coerceIn(0.05f, 1.0f)
        pupilDilation += (clampedPupil - pupilDilation) * min(1f, dt * 7.2f)

        // Occasional micro-glitches
        if (glitchDuration > 0f) {
            glitchDuration -= dt
            if (glitchDuration <= 0f) {
                microGlitch = 0f
            }
        } else if (settings.animationEnabled && settings.glitchIntensity > 0.02f) {
            nextGlitchTimer -= animDt
            if (nextGlitchTimer <= 0f) {
                nextGlitchTimer = 3.2f + Random.nextFloat() * 5.8f
                glitchDuration = 0.09f + Random.nextFloat() * 0.18f
                microGlitch = 0.35f + Random.nextFloat() * 0.55f
            }
        }
    }

    companion object {
        private const val MAX_YAW = 0.52f
        private const val MAX_PITCH = 0.40f
        private const val LONG_PRESS_RAMP_SEC = 1.65f
        private const val IRIS_TRANSITION_SEC = 2.5f
    }
}
