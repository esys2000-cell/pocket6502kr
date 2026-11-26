package com.rainbowdev.pocket.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rainbowdev.pocket.core.KeyActionBehavior
import com.rainbowdev.pocket.core.KeyDef

/**
 * The on-screen keyboards' keys (FULL's and SPLIT's), pressed on the machine
 * through [keys]: down on touch and up on lift, so keys can be held, and a key
 * that goes with another (CTRL, ⇧, C=, REPT: [goesWithNext]) more ways than a
 * real keyboard has:
 *
 * - Held while another key is pressed: up when let go, as on a real keyboard.
 * - Tapped (let go with no other key pressed meanwhile): it waits, down until the
 *   next key is let go (CTRL, then C: Ctrl-C). Tapped again while it waits, it comes up.
 * - Held the long-press time ([KeyPress.held]: it shows locked, and buzzes) and let go
 *   with no other key pressed: a modifier ([KeyInputHandler.locks]) locks, down for
 *   every key until it's tapped again. Another key pressed first, it's a hold after all.
 *
 * [buzz]: the lock's buzz, as the keys' ([HapticsSettings.keyPressed]: none with haptics off).
 */
class TouchKeys(private val keys: KeyInputHandler, private val buzz: () -> Unit) {

    /** Keys tapped and waiting for the next: action → its press. */
    private val waiting = mutableStateMapOf<String, Press>()

    /** The modifiers held until they buzzed, locking when let go (and lit as locked meanwhile). */
    private val locking = mutableStateMapOf<String, Press>()

    /** Presses of [goesWithNext] keys still under a finger → another key was pressed meanwhile. */
    private val withAnother = mutableMapOf<Long, Boolean>()

    /** The modifier that last waited for the next key, and how many times in a row it has. */
    private var lastWaited: String? by mutableStateOf(null)
    private var waitsInARow by mutableStateOf(0)

    /** [epoch]: [KeyInputHandler.cancellationEpoch] when pressed; cancelling input let go of it since. */
    private class Press(val token: Long, val action: String, val epoch: Int)

    private fun Press.live() = epoch == keys.cancellationEpoch

    /** [key] pressed now; [KeyPress.letGo] when its finger lifts. */
    fun press(key: KeyDef): KeyPress {
        val action = key.action
        // Cancelling input (the app left) let go of every key: forget those still waiting.
        waiting.values.removeAll { !it.live() }
        locking.values.removeAll { !it.live() }
        if (goesWithNext(action)) {
            // Tapped while locked or waiting: it comes up, and that's all.
            if (keys.unlock(action)) return KeyPress.NOTHING
            waiting.remove(action)?.let { tapped ->
                keys.releaseKey(tapped.token)
                return KeyPress.NOTHING
            }
        }
        val press = Press(PhysicalKeyTokens.next(), action, keys.cancellationEpoch)
        if (!goesWithNext(action)) return pressAlone(press, key)

        keys.pressKey(press.token, key)
        withAnother[press.token] = false
        return object : KeyPress {
            override fun held() {
                if (withAnother[press.token] == false && keys.locks(action) && press.live()) {
                    locking[action] = press
                    buzz()
                }
            }

            override fun letGo() {
                val pressedWithAnother = withAnother.remove(press.token) == true
                val locksNow = locking.remove(action) == press
                // Input was cancelled under the finger: the key is up already.
                if (!press.live()) return
                when {
                    pressedWithAnother -> keys.releaseKey(press.token)
                    locksNow -> keys.lock(press.token)
                    else -> {
                        waiting[action] = press
                        waitsInARow = if (action == lastWaited) waitsInARow + 1 else 1
                        lastWaited = action
                    }
                }
            }
        }
    }

    /** A key that doesn't go with the next: it takes the keys held or waiting with it. */
    private fun pressAlone(press: Press, key: KeyDef): KeyPress {
        withAnother.replaceAll { _, _ -> true }
        // Held with another key now: let go, it comes up instead of locking.
        locking.clear()
        keys.pressKey(press.token, key)
        return object : KeyPress {
            override fun letGo() {
                keys.releaseKey(press.token)
                waiting.values.forEach { keys.releaseKey(it.token) }
                waiting.clear()
            }
        }
    }

    /** A key pressed with another: the modifiers, and the II's REPT. */
    fun goesWithNext(action: String): Boolean = keys.metadata(action)?.behavior?.goesWithNext == true

    /**
     * [action] is a modifier tapped and waiting again, after waiting for the key
     * before too: it's being tapped for key after key, and could be locked instead.
     */
    fun waitsAgain(action: String): Boolean =
        action == lastWaited && waitsInARow >= WAITS_BEFORE_HINT && waiting[action]?.live() == true && keys.locks(action)

    /**
     * [action]'s key has a light: it stays down (CTRL, ⇧, C=, REPT, CAPS, SHIFT
     * LOCK), or the machine lights it (the Atari's CAPS, [KeyActionBehavior.LitByMachine]).
     */
    fun hasLight(action: String): Boolean = goesWithNext(action) || keys.metadata(action)?.behavior.let {
        it == KeyActionBehavior.ToggleModifier || it == KeyActionBehavior.Lock || it == KeyActionBehavior.LitByMachine
    }

    /** [action] is down now: held, tapped and waiting, or locked (it shows lit). */
    fun isDown(action: String) = action in keys.activeKeyboardActions || waiting[action]?.live() == true

    /** [action]'s key shows lit: [isDown], or among [machineLit], the keys the machine lights itself ([com.rainbowdev.pocket.core.KeyboardNow.lit]). */
    fun isLit(action: String, machineLit: Set<String>) = isDown(action) || action in machineLit

    /** [action] is locked down (a modifier, or a locking key: the C64's SHIFT LOCK), or locks when let go. */
    fun isLocked(action: String) = action in keys.lockedActions || locking[action]?.live() == true

    /** Some modifier [waitsAgain]: the hint that it can lock is due. */
    val anyWaitsAgain: Boolean
        get() = lastWaited?.let(::waitsAgain) == true

    private companion object {
        /** Waits in a row of one modifier before the hint that it can lock. */
        const val WAITS_BEFORE_HINT = 2
    }
}

/** A touch key's press, under its finger. */
interface KeyPress {
    /** The finger has stayed down the long-press time: a modifier locks when let go now. */
    fun held() {}

    /** The finger lifted (or the touch was cancelled). */
    fun letGo()

    companion object {
        /** A press that did all it does on touch (a waiting key tapped up). */
        val NOTHING = object : KeyPress {
            override fun letGo() {}
        }
    }
}
