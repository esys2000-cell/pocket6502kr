package com.pocket6502.input

import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * A real mouse (USB or Bluetooth) given to the machine: clicking the picture
 * captures it (Android's pointer capture), so its moves and buttons go to the
 * machine's mouse and Android's arrow is gone, as on a PC emulator.
 *
 * Freeing it: a mouse button the machine doesn't have (IIgs: right or
 * middle; a 2-button machine: middle), F12, a touch on the screen, or a
 * menu or dialog over the game. Android also frees it when the app loses
 * focus. The machine's buttons are its first [machineButtons] mouse buttons
 * in Android's order (primary, secondary, tertiary).
 *
 * Plain Kotlin: the screen does the Android calls, on the main thread. It
 * asks [click] before requesting capture, sends what Android reports
 * ([captureChanged], [motion]), and releases the capture whenever
 * [releases] emits.
 */
class CapturedMouse(
    /** The running machine's mouse buttons; 0 when it has no mouse. */
    private val machineButtons: () -> Int,
    /** Game input is on: the machine runs and no menu or dialog is open. */
    private val gameInput: () -> Boolean,
    /** Moves the machine's pointer by [dx], [dy] (its pixels) with its button [down]. */
    private val move: (dx: Int, dy: Int, down: Boolean) -> Unit,
    /** The pointer starts from where the machine shows it (see IigsTouchpad's sync). */
    private val sync: () -> Unit,
    /** What the screen shows: the MOUSE badge, the "use the mouse" hint. */
    private val shown: (MouseUi) -> Unit,
    /** A short note over the game: how to free the mouse. */
    private val notice: (String) -> Unit
) {
    private var ui = MouseUi()

    val captured: Boolean get() = ui.captured

    private val _releases = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The screen releases Android's pointer capture when this emits. */
    val releases: SharedFlow<Unit> = _releases.asSharedFlow()

    private var held = 0          // Android buttons held that the machine has
    private var clickHeld = 0     // buttons the capturing click held: not presses until let go
    private var armed = 0         // buttons that count as presses in this capture
    private var restX = 0f
    private var restY = 0f

    /**
     * A mouse clicked the picture with [buttons] held (MotionEvent's bits):
     * whether to request the capture. That click is the capture, not a
     * click on the machine.
     */
    fun click(buttons: Int): Boolean {
        if (captured || machineButtons() <= 0 || !gameInput()) return false
        clickHeld = buttons
        return true
    }

    /** The screen couldn't take the capture [click] asked for. */
    fun captureFailed() {
        clickHeld = 0
        notice("The mouse couldn't be captured. Touch the Apple's screen to move the pointer.")
    }

    /** A mouse (not captured) came over the picture, or left it. */
    fun over(onPicture: Boolean) = show(ui.copy(over = onPicture))

    /** Android says the pointer is captured, or isn't any more. */
    fun captureChanged(hasCapture: Boolean) {
        if (hasCapture == captured) return
        val wasDown = held and MotionEvent.BUTTON_PRIMARY != 0
        held = 0
        armed = clickHeld.inv()
        clickHeld = 0
        restX = 0f; restY = 0f
        if (hasCapture) {
            sync()
            notice("Mouse captured. ${freeWords(machineButtons())}")
        } else if (wasDown) {
            move(0, 0, false)
        }
        show(ui.copy(captured = hasCapture))
    }

    private fun show(next: MouseUi) {
        if (next == ui) return
        ui = next
        shown(next)
    }

    /**
     * A captured mouse event: moved [dx], [dy] (Android's relative counts,
     * history included) with [buttons] held (MotionEvent.getButtonState).
     */
    fun motion(dx: Float, dy: Float, buttons: Int) {
        if (!captured) return
        armed = armed or buttons.inv()
        val pressed = buttons and armed
        val machineMask = (1 shl machineButtons()) - 1
        if (pressed and machineMask.inv() != 0) {
            free()
            return
        }
        restX += dx; restY += dy
        val ix = restX.toInt()
        val iy = restY.toInt()
        restX -= ix; restY -= iy
        val down = pressed and MotionEvent.BUTTON_PRIMARY != 0
        if (ix != 0 || iy != 0 || pressed != held) move(ix, iy, down)
        held = pressed
    }

    /** F12 on a keyboard. Returns true when it freed the mouse (the key is taken). */
    fun key(keyCode: Int): Boolean {
        if (!captured || keyCode != KeyEvent.KEYCODE_F12) return false
        free()
        return true
    }

    /** A finger touched the screen, a menu or dialog opened, or the picture went. */
    fun free() {
        if (captured) _releases.tryEmit(Unit)
    }

    companion object {
        /**
         * Android's mouse buttons in their bit order (MotionEvent.BUTTON_PRIMARY,
         * _SECONDARY, _TERTIARY), named: the first the machine lacks frees the mouse.
         */
        private val CLICKS = listOf("Click", "Right-click", "Middle-click")

        /** How to free a captured mouse on a machine with [machineButtons] buttons. */
        fun freeWords(machineButtons: Int): String =
            CLICKS.getOrNull(machineButtons)?.let { "$it or F12 frees it." } ?: "F12 frees it."
    }
}

/** A real mouse as the screen shows it: [over] the picture (not captured), [captured] for the machine. */
data class MouseUi(val over: Boolean = false, val captured: Boolean = false)
