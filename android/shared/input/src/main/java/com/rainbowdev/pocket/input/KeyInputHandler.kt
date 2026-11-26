package com.rainbowdev.pocket.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.FireButton
import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.KeyActionBehavior
import com.rainbowdev.pocket.core.KeyActionMetadata
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.KeyboardPort
import com.rainbowdev.pocket.core.LetterCase
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.core.PhysicalKeyResult
import com.rainbowdev.pocket.core.has
import java.util.concurrent.atomic.AtomicLong

object PhysicalKeyTokens {
    private val nextToken = AtomicLong(1L)

    fun next(): Long = nextToken.getAndUpdate { current ->
        if (current == Long.MAX_VALUE) 1L else current + 1L
    }
}

/** Who holds a button down ([HeldButtons]). */
private sealed interface ButtonHolder {
    /** A touch or controller key, by its press token. */
    data class Key(val token: Long) : ButtonHolder
    /** A physical keyboard key, by its Android key code. */
    data class PhysicalKey(val keyCode: Int) : ButtonHolder
    /** A profile's or a controller's button, by the source it names itself. */
    data class Control(val source: String) : ButtonHolder
}

/**
 * Who holds each button (the fire buttons, or the machine buttons; bit n of a
 * mask is button n): one is down while anyone holds it. [send] gets the mask
 * when it changes.
 */
private class HeldButtons(private val send: (Int) -> Unit) {
    private val holders = mutableMapOf<Int, MutableSet<ButtonHolder>>()
    private var mask = 0

    fun update(affectedMask: Int, holder: ButtonHolder, pressed: Boolean) {
        for (button in 0 until Int.SIZE_BITS) {
            if (affectedMask and (1 shl button) == 0) continue
            val held = holders.getOrPut(button) { mutableSetOf() }
            if (pressed) held += holder else held -= holder
        }
        val next = holders.entries.fold(0) { m, (button, held) ->
            if (held.isEmpty()) m else m or (1 shl button)
        }
        if (next != mask) {
            mask = next
            send(next)
        }
    }

    /** Forget every holder; the engine was already told to let go. */
    fun clear() {
        holders.clear()
        mask = 0
    }
}

/**
 * The touch controls', controllers' and keyboards' input, to the machine.
 * The stick and fire buttons drive the joystick the machine says it has
 * ([KeyboardLayout.joystick]): an analogue one (the Apple's paddles) where
 * they're put, or a digital one, the stick's eight ways and any fire button
 * its one.
 */
class KeyInputHandler(
    private val engine: Engine,
    private val keyboard: () -> KeyboardLayout,
    /** The digital joystick's port the stick drives ([com.rainbowdev.pocket.core.MachineUi.stickPort]); null when it's unplugged. */
    private val stickPort: () -> Int? = { 0 },
    /**
     * Called once for each touch press that should buzz: an on-screen key, a
     * new D-pad direction, a fire button, or the touch joystick leaving its
     * dead zone. Never for a physical keyboard.
     */
    private val touchHaptic: () -> Unit = {},
    /** The clock a TURBO fire button pulses by ([TurboFire]). */
    ticker: Ticker
) {
    val heldModifierTokens = mutableStateMapOf<Long, String>()
    var capsLockActive: Boolean by mutableStateOf(true)
        private set

    /**
     * Letters go to the machine as capitals with the keyboard as it is [now]:
     * when its unshifted letters are capitals (an Apple II / II+, a C64 in upper
     * case and graphics), or while CAPS LOCK is on, on a keyboard with one. A
     * WORDS command follows this, as typing would, and the WORDS bar shows the
     * line in that case before it's sent. With nothing running ([now] null)
     * nothing is typed, and the line is as written.
     */
    fun typesCapitals(now: KeyboardNow?): Boolean = when {
        now == null -> false
        now.unshiftedLetters == LetterCase.CAPITALS -> true
        else -> keyboard().let { it.hasLowerCase && it.actions.capsLock != null } && capsLockActive
    }

    /** This machine's keyboard has [action] (TAB, CAPS, ↑ … aren't on the II). */
    fun isSupported(action: String): Boolean = keyboard().has(action)

    /** What [action] is on this machine's keyboard; null when it has no such key. */
    fun metadata(action: String): KeyActionMetadata? = keyboard().actions.metadata(action)

    /** This machine's fire button [index]; null when its keyboard has no such button. */
    fun fireButton(index: Int): FireButton? = keyboard().fireButtons.getOrNull(index)

    /**
     * Goes up by one on every [cancelAll]. Touch controls use it as a
     * pointerInput key, so a gesture in progress is dropped when input is
     * cancelled (e.g. the app goes to the background).
     */
    var cancellationEpoch: Int by mutableStateOf(0)
        private set

    /** The running engine's keyboard: asked each time, as the engine changes with the model. */
    private val engineKeys: KeyboardPort? get() = engine.capabilities.keyboard

    private val fireButtons = HeldButtons(::fireChanged)
    private val turboFire = TurboFire(ticker) { mask, source, down -> fireButtons.update(mask, ButtonHolder.Control(source), down) }
    private val machineButtons = HeldButtons { engine.capabilities.machineButtons?.set(it) }

    /**
     * Who is holding the joystick, newest last. The newest holder's position
     * is sent; when it lets go, the next one takes over, so a touch joystick
     * and (later) a controller stick don't fight.
     */
    private val paddleAxesOwners = LinkedHashMap<String, StickHold>()

    /** The dial's PADDLE FIRE holds the analogue joystick's button 0 ([setDial]). */
    private var dialFiring = false

    /** Where a holder put the stick, and the directions that holds on a digital joystick (kept for its stay, [JoystickState.ofAxes]). */
    private data class StickHold(val x: Float, val y: Float, val directions: JoystickState) {
        val centred: Boolean get() = x == 0f && y == 0f
    }

    /** The fire buttons held, for a digital joystick's one. */
    private var fireMask = 0

    /** The digital joystick's port last sent to, and what; null since nothing was (or all was let go). */
    private var digitalSent: Pair<Int, JoystickState>? = null

    /** Physical keyboard keys held down: Android key code → what it pressed. */
    private val physicalKeysDown = mutableMapOf<Int, PhysicalPress>()

    /** Touch and controller keys held down: press token → what pressing it did, undone by its release. */
    private val keysDown = mutableMapOf<Long, KeyActionBehavior>()

    /**
     * Presses latched down, up only when unlocked: a locking key's
     * ([KeyActionBehavior.Lock]), or a modifier locked ([lock]). Action → its
     * press, in [keysDown] too, so [releaseKey] lets it up.
     */
    private val lockedKeys = mutableStateMapOf<String, Long>()

    private sealed interface PhysicalPress {
        data class Key(val token: Long) : PhysicalPress
        data class MachineButton(val button: Int) : PhysicalPress
        data object Swallowed : PhysicalPress
    }

    val ctrlActive: Boolean
        get() = heldModifierTokens.values.any { it == "CTRL" }

    val activeShiftKeys: Set<String>
        get() = heldModifierTokens.values
            .filterTo(mutableSetOf()) { it == "LSHIFT" || it == "RSHIFT" }

    /**
     * The keys lit as down: every modifier held or locked (CTRL, ⇧, C=…),
     * every locking key down, and the app's CAPS LOCK key while it's on (none
     * on a keyboard whose CAPS is the machine's own, [KeyActions.capsLock]).
     * The keys the machine lights itself are [KeyboardNow.lit].
     */
    val activeKeyboardActions: Set<String>
        get() = buildSet {
            addAll(heldModifierTokens.values)
            addAll(lockedKeys.keys)
            if (capsLockActive) keyboard().actions.capsLock?.let(::add)
        }

    /** The keys latched down ([lockedKeys]): a locking key down, a modifier locked. */
    val lockedActions: Set<String>
        get() = lockedKeys.keys

    /** [action] is a modifier that can be locked down ([lock]): CTRL, the SHIFTs, C=, not the II's REPT. */
    fun locks(action: String): Boolean = metadata(action)?.behavior == KeyActionBehavior.MomentaryModifier

    /** [haptic]: buzz as a touch key does; false for a controller. */
    fun pressKey(pressToken: Long, keyDef: KeyDef, haptic: Boolean = true) {
        val layout = keyboard()
        val action = keyDef.action
        val behavior = layout.actions.metadata(action)?.behavior ?: return
        if (haptic && behavior != KeyActionBehavior.None) touchHaptic()
        when (behavior) {
            KeyActionBehavior.None -> return
            KeyActionBehavior.ToggleModifier -> {
                capsLockActive = !capsLockActive
                engineKeys?.setCapsLock(capsLockActive)
                return
            }
            KeyActionBehavior.Lock -> {
                pressLock(action)
                return
            }
            is KeyActionBehavior.MachineButton -> {
                machineButtons.update(1 shl behavior.index, ButtonHolder.Key(pressToken), true)
                keysDown[pressToken] = behavior
                return
            }
            KeyActionBehavior.MomentaryModifier,
            KeyActionBehavior.Repeat,
            KeyActionBehavior.Character,
            KeyActionBehavior.Key,
            KeyActionBehavior.LitByMachine -> Unit
        }
        val modifiers = Modifiers(shift = activeShiftKeys.isNotEmpty(), ctrl = ctrlActive, capsLock = capsLockActive)
        val code = layout.encode(action, modifiers) ?: return
        if (behavior == KeyActionBehavior.MomentaryModifier) heldModifierTokens[pressToken] = action
        keysDown[pressToken] = behavior
        engineKeys?.keyDown(pressToken, code)
    }

    /** Undoes [pressKey]'s press [pressToken], whatever the keyboard is now (the model may have changed). */
    fun releaseKey(pressToken: Long) {
        when (val behavior = keysDown.remove(pressToken) ?: return) {
            is KeyActionBehavior.MachineButton -> machineButtons.update(1 shl behavior.index, ButtonHolder.Key(pressToken), false)
            else -> {
                heldModifierTokens.remove(pressToken)
                engineKeys?.keyUp(pressToken)
            }
        }
    }

    /**
     * The locking key [action] pressed, on the screen or a physical keyboard:
     * down if it was up, and it stays down when the finger lifts; up if it was down.
     */
    private fun pressLock(action: String) {
        if (unlock(action)) return
        val code = keyboard().encode(action, Modifiers.NONE) ?: return
        val token = PhysicalKeyTokens.next()
        keysDown[token] = KeyActionBehavior.Lock
        lockedKeys[action] = token
        engineKeys?.keyDown(token, code)
    }

    /**
     * The modifier press [pressToken] stays down, locked, instead of coming up
     * with its finger: up when [unlock]ed. Nothing if it's let go of already
     * (input was cancelled) or isn't a modifier's.
     */
    fun lock(pressToken: Long) {
        val action = heldModifierTokens[pressToken]?.takeIf(::locks) ?: return
        lockedKeys[action] = pressToken
    }

    /** Lets [action] up if it's latched down ([lockedActions]); false if it wasn't. */
    fun unlock(action: String): Boolean {
        val token = lockedKeys.remove(action) ?: return false
        releaseKey(token)
        return true
    }

    /**
     * A machine has just started: it holds no keys, so the latched ones are
     * forgotten, as up. Keys under a finger aren't: their release lets go of nothing.
     */
    fun machineStarted() {
        lockedKeys.values.forEach { token ->
            keysDown.remove(token)
            heldModifierTokens.remove(token)
        }
        lockedKeys.clear()
    }

    /**
     * A fire button (touch B0, B1, B0+B1, or a controller's) is pressed or let
     * go. With [turbo], while held its fire goes down and up at its rate
     * ([TurboFire]); the press buzzes once.
     */
    fun setPaddleButtonMaskSource(
        affectedMask: Int,
        source: String,
        pressed: Boolean,
        haptic: Boolean = true,
        turbo: Turbo? = null
    ) {
        if (pressed && haptic) touchHaptic()
        when {
            pressed && turbo != null -> turboFire.press(affectedMask, source, turbo)
            !pressed && turboFire.release(source) -> Unit
            else -> fireButtons.update(affectedMask, ButtonHolder.Control(source), pressed)
        }
    }

    /**
     * [source] (e.g. a touch joystick's control ID) moves the joystick to
     * [x], [y] in -1..1 (its dead zone already reads as exactly 0, 0). The
     * newest holder wins. The machine's [JoystickKind] says which it is, as
     * the touch stick is drawn: an analogue joystick goes there, buzzing once as
     * it leaves the centre; a digital one holds the directions that is,
     * each source's own ([JoystickState.ofAxes]), buzzing as each new one
     * closes, like a real stick's switches. Returns which, for the knob.
     */
    fun setPaddleAxesSource(source: String, x: Float, y: Float, haptic: Boolean = true): StickMove {
        val previous = paddleAxesOwners.remove(source)
        val was = previous?.directions ?: JoystickState.NONE
        val hold = StickHold(x, y, JoystickState.ofAxes(x, y, was))
        paddleAxesOwners[source] = hold
        return when (keyboard().joystick) {
            JoystickKind.ANALOGUE -> {
                if (haptic && (previous == null || previous.centred) && !hold.centred) touchHaptic()
                engine.capabilities.analogueJoystick?.setAxes(x, y)
                StickMove.AsPut
            }
            JoystickKind.DIGITAL -> {
                if (haptic && hold.directions != was && hold.directions != JoystickState.NONE) touchHaptic()
                sendDigital()
                StickMove.Holds(hold.directions)
            }
        }
    }

    /**
     * A DIAL turned to [turn] (0 to 1) with its PADDLE FIRE [firing]: to the
     * machine's own paddles where it has them ([com.rainbowdev.pocket.core.Capabilities.dial]).
     * On a machine whose paddles are its analogue joystick (the Apple's),
     * the dial is paddle 0, the stick's left and right, and PADDLE FIRE its
     * button 0: one more holder of the stick, the newest winning, where it
     * stays turned once the finger's off, as a paddle's knob does.
     */
    fun setDial(turn: Float, firing: Boolean) {
        engine.capabilities.dial?.let { return it.set(turn, firing) }
        if (keyboard().joystick != JoystickKind.ANALOGUE) return
        setPaddleAxesSource(DIAL_SOURCE, turn * 2f - 1f, 0f, haptic = false)
        if (firing == dialFiring) return
        dialFiring = firing
        fireButton(0)?.let { setPaddleButtonMaskSource(it.held, DIAL_SOURCE, firing, haptic = false) }
    }

    /** [source] lets go: the previous holder takes over, or the stick centres. */
    fun releasePaddleAxesSource(source: String) {
        if (paddleAxesOwners.remove(source) == null) return
        val now = paddleAxesOwners.values.lastOrNull()
        when (keyboard().joystick) {
            JoystickKind.ANALOGUE -> engine.capabilities.analogueJoystick?.setAxes(now?.x ?: 0f, now?.y ?: 0f)
            JoystickKind.DIGITAL -> sendDigital()
        }
    }

    private fun fireChanged(mask: Int) {
        fireMask = mask
        when (keyboard().joystick) {
            JoystickKind.ANALOGUE -> engine.capabilities.analogueJoystick?.setButtons(mask)
            JoystickKind.DIGITAL -> sendDigital()
        }
    }

    /** The stick and fire, as the digital joystick has them, to the port it's in (none when unplugged); a port it left is let go. */
    private fun sendDigital() {
        val sticks = engine.capabilities.digitalJoysticks ?: return
        val directions = paddleAxesOwners.values.lastOrNull()?.directions ?: JoystickState.NONE
        val fire = if (fireMask != 0) JoystickState.FIRE else JoystickState.NONE
        val now = stickPort()?.let { port -> port to directions + fire }
        val last = digitalSent
        if (now == last) return
        if (last != null && last.first != now?.first) sticks.set(last.first, JoystickState.NONE)
        now?.let { (port, held) -> sticks.set(port, held) }
        digitalSent = now
    }

    /**
     * A physical keyboard key went down. Returns true if the emulator took
     * it, false if Android should handle it (Back, volume, …). Repeats
     * while held are taken but ignored; the emulator repeats keys itself.
     */
    fun physicalKeyDown(keyCode: Int, typedChar: Int, ctrl: Boolean, isRepeat: Boolean): Boolean {
        if (keyCode in physicalKeysDown) return true
        if (isRepeat) return false
        val result = keyboard().physical(keyCode, typedChar, ctrl, capsLockActive)
        physicalKeysDown[keyCode] = when (result) {
            PhysicalKeyResult.PassThrough -> return false
            PhysicalKeyResult.Swallow -> PhysicalPress.Swallowed
            is PhysicalKeyResult.MachineButton -> {
                machineButtons.update(1 shl result.button, ButtonHolder.PhysicalKey(keyCode), true)
                PhysicalPress.MachineButton(result.button)
            }
            is PhysicalKeyResult.Lock -> {
                pressLock(result.action)
                PhysicalPress.Swallowed
            }
            is PhysicalKeyResult.Key -> {
                val token = PhysicalKeyTokens.next()
                engineKeys?.keyDown(token, result.code)
                PhysicalPress.Key(token)
            }
        }
        return true
    }

    /** A physical key came up. Returns true if its press went to the emulator. */
    fun physicalKeyUp(keyCode: Int): Boolean {
        when (val press = physicalKeysDown.remove(keyCode) ?: return false) {
            is PhysicalPress.Key -> engineKeys?.keyUp(press.token)
            is PhysicalPress.MachineButton ->
                machineButtons.update(1 shl press.button, ButtonHolder.PhysicalKey(keyCode), false)
            PhysicalPress.Swallowed -> Unit
        }
        return true
    }

    /** Lets go of every key, the locking keys too, and every button and stick. */
    fun cancelAll() {
        // A locked modifier's press is in both.
        (heldModifierTokens.keys + lockedKeys.values).forEach { token ->
            engineKeys?.keyUp(token)
        }
        heldModifierTokens.clear()
        lockedKeys.clear()
        keysDown.clear()
        // Keys still physically down stay "taken" so their key-up doesn't
        // leak to Android, but they no longer press anything.
        physicalKeysDown.replaceAll { _, _ -> PhysicalPress.Swallowed }
        turboFire.stopAll()
        fireButtons.clear()
        machineButtons.clear()
        paddleAxesOwners.clear()
        dialFiring = false
        fireMask = 0
        digitalSent = null
        engine.releaseAllInput()
        cancellationEpoch += 1
    }
}

/** The DIAL's hold on an analogue joystick ([KeyInputHandler.setDial]). */
private const val DIAL_SOURCE = "dial"
