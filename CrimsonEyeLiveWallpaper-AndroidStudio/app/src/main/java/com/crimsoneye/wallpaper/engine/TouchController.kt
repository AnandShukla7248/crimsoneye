package com.crimsoneye.wallpaper.engine

import android.os.SystemClock
import android.view.MotionEvent
import kotlin.math.hypot
import kotlin.math.min

class TouchController {

    interface Listener {
        fun onSingleTap(isoX: Float, isoY: Float)
        fun onDoubleTap(isoX: Float, isoY: Float)
        fun onLongPressStart(isoX: Float, isoY: Float)
        fun onLongPressEnd()
    }

    private val lock = Any()

    @Volatile var isTouching: Boolean = false
        private set
    @Volatile var touchIsoX: Float = 0f
        private set
    @Volatile var touchIsoY: Float = 0f
        private set
    @Volatile var isLongPressing: Boolean = false
        private set

    private var surfaceWidth: Float = 1080f
    private var surfaceHeight: Float = 1920f
    private var downIsoX: Float = 0f
    private var downIsoY: Float = 0f
    private var downTimeMs: Long = 0L
    private var lastTapTimeMs: Long = 0L
    private var lastTapIsoX: Float = 0f
    private var lastTapIsoY: Float = 0f
    private var holdDurationSec: Float = 0f
    private var movedBeyondSlop: Boolean = false
    private var activePointerId: Int = MotionEvent.INVALID_POINTER_ID

    private var pendingSingleTap: Boolean = false
    private var pendingDoubleTap: Boolean = false
    private var pendingTapX: Float = 0f
    private var pendingTapY: Float = 0f
    private var pendingLongStart: Boolean = false
    private var pendingLongEnd: Boolean = false

    fun setSurfaceSize(width: Int, height: Int) {
        synchronized(lock) {
            surfaceWidth = width.coerceAtLeast(1).toFloat()
            surfaceHeight = height.coerceAtLeast(1).toFloat()
        }
    }

    fun onTouchEvent(event: MotionEvent) {
        synchronized(lock) {
            val minDim = min(surfaceWidth, surfaceHeight).coerceAtLeast(1f)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    activePointerId = event.getPointerId(0)
                    val isoX = ((event.x - surfaceWidth * 0.5f) / minDim) * 2.0f
                    val isoY = -(((event.y - surfaceHeight * 0.5f) / minDim) * 2.0f)
                    isTouching = true
                    touchIsoX = isoX
                    touchIsoY = isoY
                    downIsoX = isoX
                    downIsoY = isoY
                    downTimeMs = SystemClock.uptimeMillis()
                    holdDurationSec = 0f
                    isLongPressing = false
                    movedBeyondSlop = false
                }

                MotionEvent.ACTION_MOVE -> {
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx < 0 || !isTouching) return
                    val isoX = ((event.getX(idx) - surfaceWidth * 0.5f) / minDim) * 2.0f
                    val isoY = -(((event.getY(idx) - surfaceHeight * 0.5f) / minDim) * 2.0f)
                    touchIsoX = isoX
                    touchIsoY = isoY

                    if (hypot(isoX - downIsoX, isoY - downIsoY) > TAP_SLOP_ISO) {
                        movedBeyondSlop = true
                        if (isLongPressing) {
                            isLongPressing = false
                            pendingLongEnd = true
                        }
                    }
                }

                MotionEvent.ACTION_UP -> {
                    if (!isTouching) return
                    val idx = event.findPointerIndex(activePointerId).coerceAtLeast(0)
                    val isoX = ((event.getX(idx) - surfaceWidth * 0.5f) / minDim) * 2.0f
                    val isoY = -(((event.getY(idx) - surfaceHeight * 0.5f) / minDim) * 2.0f)
                    val now = SystemClock.uptimeMillis()
                    val elapsed = now - downTimeMs

                    if (isLongPressing) {
                        isLongPressing = false
                        pendingLongEnd = true
                    } else if (!movedBeyondSlop && elapsed < 360L) {
                        val sinceLast = now - lastTapTimeMs
                        val distLast = hypot(isoX - lastTapIsoX, isoY - lastTapIsoY)
                        if (sinceLast <= DOUBLE_TAP_WINDOW_MS && distLast < 0.35f) {
                            lastTapTimeMs = 0L
                            pendingDoubleTap = true
                            pendingTapX = isoX
                            pendingTapY = isoY
                        } else {
                            lastTapTimeMs = now
                            lastTapIsoX = isoX
                            lastTapIsoY = isoY
                            pendingSingleTap = true
                            pendingTapX = isoX
                            pendingTapY = isoY
                        }
                    }

                    isTouching = false
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                    holdDurationSec = 0f
                }

                MotionEvent.ACTION_CANCEL -> {
                    if (isLongPressing) {
                        isLongPressing = false
                        pendingLongEnd = true
                    }
                    isTouching = false
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                    holdDurationSec = 0f
                }
            }
        }
    }

    fun updateAndDispatch(dt: Float, listener: Listener) {
        var fireSingle = false
        var fireDouble = false
        var fireLongStart = false
        var fireLongEnd = false
        var x = 0f
        var y = 0f

        synchronized(lock) {
            if (isTouching) {
                holdDurationSec += dt
                if (!isLongPressing && !movedBeyondSlop && holdDurationSec >= LONG_PRESS_THRESHOLD_SEC) {
                    isLongPressing = true
                    pendingLongStart = true
                }
            }

            if (pendingSingleTap) {
                fireSingle = true
                x = pendingTapX
                y = pendingTapY
                pendingSingleTap = false
            }
            if (pendingDoubleTap) {
                fireDouble = true
                x = pendingTapX
                y = pendingTapY
                pendingDoubleTap = false
            }
            if (pendingLongStart) {
                fireLongStart = true
                x = touchIsoX
                y = touchIsoY
                pendingLongStart = false
            }
            if (pendingLongEnd) {
                fireLongEnd = true
                pendingLongEnd = false
            }
        }

        if (fireSingle) listener.onSingleTap(x, y)
        if (fireDouble) listener.onDoubleTap(x, y)
        if (fireLongStart) listener.onLongPressStart(x, y)
        if (fireLongEnd) listener.onLongPressEnd()
    }

    companion object {
        private const val TAP_SLOP_ISO = 0.11f
        private const val DOUBLE_TAP_WINDOW_MS = 320L
        private const val LONG_PRESS_THRESHOLD_SEC = 0.42f
    }
}
