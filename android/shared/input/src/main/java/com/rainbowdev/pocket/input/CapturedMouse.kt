package com.rainbowdev.pocket.input

import android.view.KeyEvent
import android.view.MotionEvent
import com.rainbowdev.pocket.core.MachineTerms
import com.rainbowdev.pocket.core.MouseButtons
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * A real mouse (USB or Bluetooth) given to the machine: clicking the machine's screen
 * captures it (Android's pointer capture), so its moves and buttons go to the
 * machine's mouse and Android's arrow is gone, as on a PC emulator.
 *
 * Freeing it: a mouse button the machine doesn't have (IIgs: right or
 * middle; a 2-button machine: middle), F12, a touch on the screen, or a
 * menu or dialog over the game. Android also frees it when the app loses
 * focus. The machine's buttons are its first [machineButtons] mouse buttons
 * in Android's order (primary, secondary, tertiary).
 *
 * Android ignores a capture asked for by a window without focus, and says
 * nothing. A click can come before its window's focus does (split screen,
 * desktop windows: the click is what moves the focus), so such a click asks
 * once the focus arrives.
 *
 * Plain Kotlin: the screen does the Android calls, on the main thread. It
 * sends mouse clicks ([click]) and what Android reports ([windowFocusChanged],
 * [captureChanged], [motion]), requests the capture whenever [requests] emits
 * and releases it whenever [releases] emits.
 */
class CapturedMouse(
    /** The running machine's mouse buttons; 0 when it has no mouse. */
    private val machineButtons: () -> Int,
    /** Game input is on: the machine runs and no menu or dialog is open. */
    private val gameInput: () -> Boolean,
    /** Moves the machine's pointer by [dx], [dy] (its pixels) with its buttons [held]. */
    private val move: (dx: Int, dy: Int, held: MouseButtons) -> Unit,
    /** The pointer starts from where the machine shows it (see PictureTouchpad's sync). */
    private val sync: () -> Unit,
    /** What the screen shows: the MOUSE badge, the "use the mouse" hint. */
    private val shown: (MouseUi) -> Unit,
    /** A short note over the game: how to free the mouse. */
    private val notice: (String) -> Unit,
    /** How the notes name the machine chosen now. */
    private val terms: () -> MachineTerms
) {
    private var ui = MouseUi()

    val captured: Boolean get() = ui.captured

    private val _requests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The screen requests Android's pointer capture when this emits. */
    val requests: SharedFlow<Unit> = _requests.asSharedFlow()

    private val _releases = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The screen releases Android's pointer capture when this emits. */
    val releases: SharedFlow<Unit> = _releases.asSharedFlow()

    private var windowFocused = false
    private var awaitingFocus = false  // a click came before the window's focus

    private var held = 0          // Android buttons held that the machine has
    private var clickHeld = 0     // buttons the capturing click held: not presses until let go
    private var armed = 0         // buttons that count as presses in this capture
    private var restX = 0f
    private var restY = 0f

    /**
     * A mouse clicked the Apple's screen with [buttons] held (MotionEvent's
     * bits): the capture is requested, now or once the window has focus.
     * That click is the capture, not a click on the machine.
     */
    fun click(buttons: Int) {
        if (!canCapture()) return
        clickHeld = buttons
        if (windowFocused) _requests.tryEmit(Unit) else awaitingFocus = true
    }

    /**
     * The app's window got focus, or lost it. A click waiting for it asks
     * now if the machine still takes it; losing the focus drops the click.
     */
    fun windowFocusChanged(hasFocus: Boolean) {
        windowFocused = hasFocus
        if (!awaitingFocus) return
        if (hasFocus && canCapture()) {
            awaitingFocus = false
            _requests.tryEmit(Unit)
        } else {
            dropWaitingClick()
        }
    }

    private fun canCapture() = !captured && machineButtons() > 0 && gameInput()

    private fun dropWaitingClick() {
        awaitingFocus = false
        clickHeld = 0
    }

    /** The screen couldn't take the capture [requests] asked for. */
    fun captureFailed() {
        clickHeld = 0
        notice("The mouse couldn't be captured. Touch ${terms().screen} to move the pointer.")
    }

    /** A mouse (not captured) came over the machine's screen, or left it. */
    fun over(onPicture: Boolean) = show(ui.copy(over = onPicture))

    /** Android says the pointer is captured, or isn't any more. */
    fun captureChanged(hasCapture: Boolean) {
        if (hasCapture == captured) return
        val wasHeld = held != 0
        held = 0
        armed = clickHeld.inv()
        clickHeld = 0
        restX = 0f; restY = 0f
        if (hasCapture) {
            sync()
            notice("Mouse captured. ${freeWords(machineButtons())}")
        } else if (wasHeld) {
            move(0, 0, MouseButtons.NONE)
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
        // Android's buttons are in the machine's order (primary, secondary), and none it lacks is pressed here.
        if (ix != 0 || iy != 0 || pressed != held) move(ix, iy, MouseButtons(pressed))
        held = pressed
    }

    /** F12 on a keyboard. Returns true when it freed the mouse (the key is taken). */
    fun key(keyCode: Int): Boolean {
        if (!captured || keyCode != KeyEvent.KEYCODE_F12) return false
        free()
        return true
    }

    /**
     * A finger touched the screen, a menu or dialog opened, or the Apple's
     * screen went: the mouse is freed, and a click waiting for focus is dropped.
     */
    fun free() {
        if (awaitingFocus) dropWaitingClick()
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

/** A real mouse as the screen shows it: [over] the Apple's screen (not captured), [captured] for the machine. */
data class MouseUi(val over: Boolean = false, val captured: Boolean = false)
