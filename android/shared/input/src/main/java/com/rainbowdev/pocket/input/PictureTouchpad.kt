package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.FrameScale
import kotlin.math.hypot

/** Runs [block] after [delayMs]; the returned function cancels it. */
fun interface TouchpadTimers {
    fun schedule(delayMs: Long, block: () -> Unit): () -> Unit
}

/**
 * How a touchpad's pointer follows a finger: [sensitivity], pointer distance
 * per finger distance (scaled to the picture) before acceleration, and
 * [acceleration], the most a fast swipe is multiplied by (1 = off). The
 * picture's touchpad uses [DEFAULT]; a strip touchpad's ⚙ sets its own.
 */
data class TouchpadFeel(val sensitivity: Float = 1f, val acceleration: Float = 3f) {
    /** Each setting out of its range, said of [name] ("Touchpad"). */
    fun rangeProblems(name: String): List<String> = buildList {
        if (!sensitivity.isFinite() || sensitivity !in SENSITIVITY) {
            add("$name sensitivity must be between ${SENSITIVITY.start} and ${SENSITIVITY.endInclusive}")
        }
        if (!acceleration.isFinite() || acceleration !in ACCELERATION) {
            add("$name acceleration must be between ${ACCELERATION.start} and ${ACCELERATION.endInclusive}")
        }
    }

    companion object {
        val DEFAULT = TouchpadFeel()
        val SENSITIVITY = 0.5f..3f
        val ACCELERATION = 1f..5f
        /** The ⚙ slider's acceleration stops: OFF, ×1.5, ×2 … ×5. */
        const val ACCELERATION_STEP = 0.5f
    }
}

/**
 * The picture as a laptop touchpad for the machine's mouse (the IIgs's:
 * IIGS_DESIGN.md section 6; the spike's ScreenView.padTouch):
 *
 * | Gesture | Mouse |
 * |---|---|
 * | Drag | Pointer moves from where it is; fast swipes go further, up to [feel]'s acceleration |
 * | Tap | Click (the release waits [TAP_MS] in case a drag follows) |
 * | Tap twice | Double-click |
 * | Tap, then touch again and drag | Drag with the button down |
 * | Touch and hold still [LONG_PRESS_MS] | Button down (buzz) until the finger lifts |
 *
 * Plain Kotlin (times in ms, positions in screen pixels), so it's tested
 * without a device. [mouse] gets relative moves in frame pixels and the
 * button; [sync] is called as a finger lands with no button held.
 */
class PictureTouchpad(
    private val mouse: (dx: Int, dy: Int, down: Boolean) -> Unit,
    private val sync: () -> Unit,
    private val buzz: () -> Unit,
    private val timers: TouchpadTimers,
    private val touchSlopPx: Float,
    private val density: Float
) {
    /** Frame pixels per screen pixel, across and down, of the picture on screen. */
    var frameScale = FrameScale(1f, 1f)

    var feel: TouchpadFeel = TouchpadFeel.DEFAULT

    private var held = false               // button down from a tap, tap-drag or hold
    private var releasePending = false     // a tap's release is waiting
    private var cancelRelease: (() -> Unit)? = null
    private var cancelLongPress: (() -> Unit)? = null
    private var downMs = 0L
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var lastMs = 0L
    private var moved = false
    private var restX = 0f                 // fractions of a frame pixel left over
    private var restY = 0f

    fun down(x: Float, y: Float, timeMs: Long) {
        if (!held) sync()
        downMs = timeMs
        downX = x; downY = y
        lastX = x; lastY = y; lastMs = timeMs
        moved = false
        restX = 0f; restY = 0f
        if (releasePending) {
            // Back within the tap time: the button is still down from the tap.
            cancelRelease?.invoke()
            cancelRelease = null
            releasePending = false
        } else if (!held) {
            cancelLongPress = timers.schedule(LONG_PRESS_MS) {
                cancelLongPress = null
                if (!held && !moved) {
                    mouse(0, 0, true)
                    held = true
                    buzz()
                }
            }
        }
    }

    fun move(x: Float, y: Float, timeMs: Long) {
        if (!moved && hypot(x - downX, y - downY) > touchSlopPx) {
            moved = true
            stopLongPress()
            lastX = x; lastY = y; lastMs = timeMs
        }
        if (!moved) return
        val dx = x - lastX
        val dy = y - lastY
        val dt = maxOf(1L, timeMs - lastMs)
        // Speed in dp per ms: slow is 1:1, fast up to the feel's acceleration.
        val speed = hypot(dx, dy) / density / dt
        val gain = (1f + (speed - ACCELERATION_FROM) * ACCELERATION_RATE).coerceIn(1f, feel.acceleration)
        restX += dx * frameScale.x * feel.sensitivity * gain
        restY += dy * frameScale.y * feel.sensitivity * gain
        val ix = restX.toInt()
        val iy = restY.toInt()
        restX -= ix; restY -= iy
        if (ix != 0 || iy != 0) mouse(ix, iy, held)
        lastX = x; lastY = y; lastMs = timeMs
    }

    fun up(timeMs: Long) {
        stopLongPress()
        val tap = !moved && timeMs - downMs < TAP_MS
        when {
            held && tap -> {
                // Second tap of a double-click: up, down, up.
                mouse(0, 0, false)
                mouse(0, 0, true)
                mouse(0, 0, false)
                held = false
            }
            held -> {
                // End of a tap-drag or a held press.
                mouse(0, 0, false)
                held = false
            }
            tap -> {
                // Click; the release waits in case a drag follows.
                mouse(0, 0, true)
                held = true
                releasePending = true
                cancelRelease = timers.schedule(TAP_MS) {
                    cancelRelease = null
                    releasePending = false
                    held = false
                    mouse(0, 0, false)
                }
            }
        }
    }

    /** The touch was taken away (another gesture, the picture went): let go of everything. */
    fun cancel() {
        stopLongPress()
        cancelRelease?.invoke()
        cancelRelease = null
        if (held) mouse(0, 0, false)
        held = false
        releasePending = false
    }

    private fun stopLongPress() {
        cancelLongPress?.invoke()
        cancelLongPress = null
    }

    companion object {
        /** A touch shorter than this, without moving, is a tap (~3× Android's tap timeout, as in the spike). */
        const val TAP_MS = 300L
        const val LONG_PRESS_MS = 400L

        // How acceleration builds, on every touchpad (not a setting; the
        // cap is the feel's acceleration).

        /** Finger speed (dp per ms) above which moves accelerate; slower is 1:1. */
        const val ACCELERATION_FROM = 0.3f
        /** How fast the gain grows per dp/ms above [ACCELERATION_FROM]. */
        const val ACCELERATION_RATE = 1.5f
    }
}
