package com.pocket6502.split

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyActionBehavior
import com.pocket6502.input.KeyActionRegistry
import com.pocket6502.input.KeyDef
import com.pocket6502.input.KeyInputHandler
import com.pocket6502.input.PhysicalKeyTokens
import com.pocket6502.input.strips.LEFT_DIGITS
import com.pocket6502.input.strips.LEFT_LETTERS
import com.pocket6502.input.strips.NONE
import com.pocket6502.input.strips.RARE_CHARACTERS
import com.pocket6502.input.strips.RIGHT_DIGITS
import com.pocket6502.input.strips.RIGHT_LETTERS
import com.pocket6502.input.strips.StripLayer
import com.pocket6502.input.strips.characters

/**
 * The keys of one SPLIT strip on [layer] for [family], as [KeyActionRegistry] actions;
 * a key the machine lacks is [NONE] (an empty cell).
 *
 * - LETTERS: A–L and N–Y, then the bottom rows, by the thumbs: M CTRL ESC on the left,
 *   Z ⇧ CAPS on the right. ⇧ types a capital with CAPS LOCK off. A II / II+ has no
 *   lower case: ' instead of ⇧, REPT instead of CAPS. (. , ? ' are on DIGITS.)
 * - DIGITS: as WORDS.
 * - KEYS, left: RESET (with CTRL from the letters), TAB ^C ^S (break and pause have
 *   their own keys), OA SA DEL, then the arrows as an upside-down T, nearest the
 *   thumb. Right: the 12 rarer characters, in the lower rows.
 */
fun splitKeys(layer: StripLayer, left: Boolean, family: AppleKeyboardFamily): List<String> {
    val keys = when (layer) {
        StripLayer.LETTERS -> if (left) characters(LEFT_LETTERS) + listOf("CTRL", "ESC")
            else characters(RIGHT_LETTERS) + if (family.hasLowerCase) listOf(SHIFT, "CAPS") else listOf("'", "REPT")
        StripLayer.DIGITS -> characters(if (left) LEFT_DIGITS else RIGHT_DIGITS)
        StripLayer.KEYS -> if (left) listOf(
            NONE, NONE, "RESET",
            "TAB", KeyActionRegistry.ctrlAction('C'), KeyActionRegistry.ctrlAction('S'),
            "OPEN_APPLE", "SOLID_APPLE", "DEL",
            NONE, "↑", NONE,
            "←", "↓", "→"
        ) else List(3) { NONE } + characters(RARE_CHARACTERS)
    }
    return keys.map { if (it == NONE || KeyActionRegistry.isSupported(it, family)) it else NONE }
}

/** SPLIT's ⇧. */
const val SHIFT = "LSHIFT"

/** How a SPLIT key is labelled on [family]'s keyboard: the Apple's names, short enough for a cell. */
fun splitLabel(action: String, family: AppleKeyboardFamily): String = when (action) {
    "SPC" -> "SPACE"
    "RET" -> "RETURN"
    SHIFT -> "⇧"
    "OPEN_APPLE" -> "OA"
    "SOLID_APPLE" -> family.solidAppleLabel
    else -> KeyActionRegistry.displayLabel(action)
}

/**
 * INPUT → SPLIT, the state of its strips: the layer showing, and the keys that stay
 * down for the next one. Every key is pressed on the Apple's keyboard through [keys],
 * down on touch and up on lift, as the Full keyboard's are, so keys can be held.
 *
 * A key that goes with another (CTRL, ⇧, REPT: [holdsForNext]) can be held, as on a
 * real keyboard: up when let go. Or tapped: let go with no other key pressed meanwhile,
 * it stays down until the next key is let go, then comes up (CTRL, then C: Ctrl-C).
 * Tapped again while it waits, it comes up. All of them are on the letters, with the
 * keys they go with.
 */
class SplitKeys(private val keys: KeyInputHandler) {

    var layer by mutableStateOf(StripLayer.LETTERS)
        private set

    /** Keys tapped and waiting for the next: action → its press. */
    private val waiting = mutableStateMapOf<String, Press>()

    /** Presses of [holdsForNext] keys still under a finger → another key was pressed meanwhile. */
    private val held = mutableMapOf<Long, Boolean>()

    /** [epoch]: [KeyInputHandler.cancellationEpoch] when pressed; cancelling input let go of it since. */
    private class Press(val token: Long, val key: KeyDef, val epoch: Int)

    private fun Press.live() = epoch == keys.cancellationEpoch

    /** The layer key: letters → digits and symbols → the rest → letters. */
    fun nextLayer() { layer = layer.next }

    /** [action] pressed now; returns how to let go of it. */
    fun press(action: String): () -> Unit {
        // Cancelling input (the app left) let go of every key: forget those still waiting.
        waiting.values.removeAll { !it.live() }
        val press = Press(PhysicalKeyTokens.next(), KeyDef(id = action, text = action, action = action), keys.cancellationEpoch)
        if (holdsForNext(action)) {
            waiting.remove(action)?.let { tapped ->
                keys.releaseKey(tapped.token, tapped.key)
                return {}
            }
            keys.pressKey(press.token, press.key)
            held[press.token] = false
            return {
                if (held.remove(press.token) == true) keys.releaseKey(press.token, press.key)
                else waiting[action] = press
            }
        }
        held.replaceAll { _, _ -> true }
        keys.pressKey(press.token, press.key)
        return {
            keys.releaseKey(press.token, press.key)
            waiting.values.forEach { keys.releaseKey(it.token, it.key) }
            waiting.clear()
        }
    }

    /** [action] is down now: held, or tapped and waiting (it shows lit). */
    fun isDown(action: String) = action in keys.activeKeyboardActions || waiting[action]?.live() == true

    companion object {
        /** Keys pressed with another: the modifiers, and the II's REPT. */
        fun holdsForNext(action: String): Boolean = KeyActionRegistry.metadata(action)?.behavior in
            setOf(KeyActionBehavior.MOMENTARY_MODIFIER, KeyActionBehavior.REPEAT)
    }
}
