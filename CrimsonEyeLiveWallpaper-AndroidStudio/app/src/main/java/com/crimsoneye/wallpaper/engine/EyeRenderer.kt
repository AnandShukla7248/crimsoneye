package com.crimsoneye.wallpaper.engine

import android.content.Context
import android.opengl.GLES20
import android.os.SystemClock
import com.crimsoneye.wallpaper.R
import com.crimsoneye.wallpaper.settings.WallpaperSettings

class EyeRenderer(
    private val context: Context,
    private val isEs3: Boolean,
    val touchController: TouchController = TouchController(),
    val animationController: AnimationController = AnimationController(),
    private val sensorController: DeviceSensorController? = null,
    private val onAutoIrisAdvance: ((Int, Long) -> Unit)? = null
) {
    private var shader: ShaderProgram? = null
    private var geometry: EyeGeometry? = null
    private var clockOverlay: ClockOverlayRenderer? = null

    private var surfaceWidth: Int = 1
    private var surfaceHeight: Int = 1
    private var lastFrameTimeNs: Long = 0L

    @Volatile
    var settings: WallpaperSettings = WallpaperSettings()

    @Volatile
    var isSystemNightMode: Boolean = true

    // Cached uniform & attribute locations (zero string lookups per frame)
    private var uResolution = -1
    private var uTime = -1
    private var uGaze = -1
    private var uBlink = -1
    private var uPupilDilation = -1
    private var uEyeGlow = -1
    private var uGlitchIntensity = -1
    private var uMicroGlitch = -1
    private var uLongPressCharge = -1
    private var uZoom = -1
    private var uRedFlash = -1
    private var uHorrorPulse = -1
    private var uBatterySaving = -1
    private var uLightMode = -1
    private var uIrisFrom = -1
    private var uIrisTo = -1
    private var uIrisBlend = -1
    private var uProximity = -1
    private var aPosition = -1
    private var aTexCoord = -1

    fun onSurfaceCreated() {
        GLES20.glClearColor(0.02f, 0.02f, 0.027f, 1.0f)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        val vsRes = if (isEs3) R.raw.eye_vertex_es3 else R.raw.eye_vertex_es2
        val fsRes = if (isEs3) R.raw.eye_fragment_es3 else R.raw.eye_fragment_es2

        val program = ShaderProgram(context, vsRes, fsRes)
        shader = program

        uResolution = program.getUniformLocation("uResolution")
        uTime = program.getUniformLocation("uTime")
        uGaze = program.getUniformLocation("uGaze")
        uBlink = program.getUniformLocation("uBlink")
        uPupilDilation = program.getUniformLocation("uPupilDilation")
        uEyeGlow = program.getUniformLocation("uEyeGlow")
        uGlitchIntensity = program.getUniformLocation("uGlitchIntensity")
        uMicroGlitch = program.getUniformLocation("uMicroGlitch")
        uLongPressCharge = program.getUniformLocation("uLongPressCharge")
        uZoom = program.getUniformLocation("uZoom")
        uRedFlash = program.getUniformLocation("uRedFlash")
        uHorrorPulse = program.getUniformLocation("uHorrorPulse")
        uBatterySaving = program.getUniformLocation("uBatterySaving")
        uLightMode = program.getUniformLocation("uLightMode")
        uIrisFrom = program.getUniformLocation("uIrisFrom")
        uIrisTo = program.getUniformLocation("uIrisTo")
        uIrisBlend = program.getUniformLocation("uIrisBlend")
        uProximity = program.getUniformLocation("uProximity")
        aPosition = program.getAttribLocation("aPosition")
        aTexCoord = program.getAttribLocation("aTexCoord")

        geometry = EyeGeometry(isEs3).also { it.uploadQuad() }
        clockOverlay = ClockOverlayRenderer(context).also { it.initGl() }
        lastFrameTimeNs = SystemClock.elapsedRealtimeNanos()
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        touchController.setSurfaceSize(surfaceWidth, surfaceHeight)
    }

    fun onDrawFrame() {
        val program = shader ?: return
        val geom = geometry ?: return

        val nowNs = SystemClock.elapsedRealtimeNanos()
        val dt = if (lastFrameTimeNs == 0L) 0.016f else (nowNs - lastFrameTimeNs) / 1_000_000_000f
        lastFrameTimeNs = nowNs

        val currentSettings = settings
        val resolvedLightMode = currentSettings.resolveLightMode(isSystemNightMode)

        touchController.updateAndDispatch(dt.coerceIn(0.001f, 0.05f), animationController)
        animationController.update(
            dtRaw = dt,
            settings = currentSettings,
            touch = touchController,
            isResolvedLightMode = resolvedLightMode,
            sensorTiltX = sensorController?.tiltX ?: 0f,
            sensorTiltY = sensorController?.tiltY ?: 0f,
            isProximityNear = sensorController?.isProximityNear ?: false,
            onAutoIrisAdvance = { nextIdx, nextMs ->
                settings = settings.copy(
                    autoIrisCurrentIndex = nextIdx,
                    autoIrisLastChangeMs = nextMs
                )
                onAutoIrisAdvance?.invoke(nextIdx, nextMs)
            }
        )

        program.use()
        GLES20.glUniform2f(uResolution, surfaceWidth.toFloat(), surfaceHeight.toFloat())
        GLES20.glUniform1f(uTime, animationController.elapsedSec)
        GLES20.glUniform2f(uGaze, animationController.gazeX, animationController.gazeY)
        GLES20.glUniform1f(uBlink, animationController.blinkAmount)
        GLES20.glUniform1f(uPupilDilation, animationController.pupilDilation)
        GLES20.glUniform1f(uEyeGlow, currentSettings.eyeGlowIntensity)
        GLES20.glUniform1f(uGlitchIntensity, currentSettings.glitchIntensity)
        GLES20.glUniform1f(uMicroGlitch, animationController.microGlitch)
        GLES20.glUniform1f(uLongPressCharge, animationController.longPressCharge)
        GLES20.glUniform1f(uZoom, animationController.zoom)
        GLES20.glUniform1f(uRedFlash, animationController.redFlash)
        GLES20.glUniform1f(uHorrorPulse, animationController.horrorPulse)
        GLES20.glUniform1f(uBatterySaving, if (currentSettings.batterySavingMode) 1.0f else 0.0f)
        GLES20.glUniform1f(uLightMode, animationController.lightModeBlend)
        GLES20.glUniform1f(uIrisFrom, animationController.irisFromIndex.toFloat())
        GLES20.glUniform1f(uIrisTo, animationController.irisToIndex.toFloat())
        GLES20.glUniform1f(uIrisBlend, animationController.irisBlend)
        GLES20.glUniform1f(uProximity, animationController.proximityAlert)

        geom.drawQuad(aPosition, aTexCoord)

        // Optional centered middle-upper Time & Date overlay (cached bitmap texture, updates 1x/min)
        if (currentSettings.showClockOverlay) {
            clockOverlay?.draw(surfaceWidth, surfaceHeight, resolvedLightMode)
        }
    }

    fun resetFrameClock() {
        lastFrameTimeNs = SystemClock.elapsedRealtimeNanos()
    }

    fun release() {
        clockOverlay?.release()
        clockOverlay = null
        geometry?.release()
        geometry = null
        shader?.release()
        shader = null
    }
}
