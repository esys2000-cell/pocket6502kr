package com.pocket6502.input

/**
 * A machine's keyboard, as the shared input code sees it: which actions it
 * has and the key codes they send. The Apple keyboards are [AppleKeyboardFamily].
 */
interface KeyboardLayout {
    /** Stored in profiles, their folder names and setting keys: "APPLE_IIE" stays "APPLE_IIE". */
    val id: String
    /** Lower case and CAPS LOCK; without them letters are typed as capitals. */
    val hasLowerCase: Boolean

    /** The keyboard has [action] ([KeyActionRegistry] knows it, and this keyboard has the key). */
    fun has(action: String?): Boolean

    /** The engine key code [action] sends with [modifiers] held, or null if it sends none. */
    fun encode(action: String, modifiers: Modifiers): Int?

    /**
     * What a key on a physical (USB or Bluetooth) keyboard does.
     *
     * @param keyCode the Android key code
     * @param typedChar the character the key types with Shift applied but
     *   without Ctrl or Alt, or 0 if it types nothing
     * @param ctrl a Ctrl key is held
     */
    fun physical(keyCode: Int, typedChar: Int, ctrl: Boolean, capsLock: Boolean): PhysicalKeyResult

    /** How pasted text is typed. */
    val paste: PasteEncoder
}

/** The modifiers in effect when a key is pressed. */
data class Modifiers(val shift: Boolean, val ctrl: Boolean, val capsLock: Boolean) {
    companion object {
        val NONE = Modifiers(shift = false, ctrl = false, capsLock = false)
    }
}

/** What a physical keyboard key does in the emulator. */
sealed interface PhysicalKeyResult {
    /** Press this engine key code. */
    data class Key(val code: Int) : PhysicalKeyResult

    /** Hold one of the machine's buttons ([KeyActionMetadata.machineButton]). */
    data class MachineButton(val button: Int) : PhysicalKeyResult

    /** A key this keyboard doesn't have: swallow it, do nothing. */
    data object Swallow : PhysicalKeyResult

    /** Not for the machine (Back, volume, Caps Lock …): let Android handle it. */
    data object PassThrough : PhysicalKeyResult
}

/** Turns pasted text into the machine's key codes ([PasteText]). */
interface PasteEncoder {
    /** The longest line the machine's BASIC takes; longer ones are flagged. */
    val maxLineLength: Int
    /** The key code that ends a line. */
    val newline: Byte
    /** [c]'s key code, or null if the machine can't type it. */
    fun key(c: Char): Byte?
}
