package com.rainbowdev.pocket.core

/**
 * A machine's keyboard, as the shared input code sees it: which actions it
 * has, the key codes they send, and what its profiles are called. Each
 * keyboard is one object, so == tells keyboards apart. The Apple keyboards
 * are `AppleKeyboardFamily`.
 */
interface KeyboardLayout {
    /** Stored in profiles, their folder names and setting keys: "APPLE_IIE" stays "APPLE_IIE". */
    val id: String
    /** Lower case and CAPS LOCK; without them letters are typed as capitals. */
    val hasLowerCase: Boolean
    /**
     * Its profiles' controls for its models' devices, the touchpad and the
     * dial among them: those for each input the models' devices take
     * ([MachineModel.deviceInputs]), even when the device isn't always in.
     * Null when they have none.
     */
    val deviceControls: DeviceControls?
    /** "Apple IIe": in messages about its profiles. */
    val title: String
    /** "APPLE IIe": its PROFILES tab and headings. */
    val tabLabel: String
    /** The built-in Gamepad profile for this keyboard (empty strips, the default buttons). */
    val gamepadProfileId: String
    /** The key a game controller's START presses by default: RETURN, or the Atari's START. */
    val padStartKey: String
    /** The key a game controller's SELECT presses by default: one that stops a program (ESC, RUN/STOP), or the Atari's SELECT. */
    val padSelectKey: String
    /** The fire buttons its profiles place and its controller maps press: the Apple's B0, B1 and B0+B1, the C64's FIRE. */
    val fireButtons: FireButtons
    /** The joystick its profiles and controller maps drive: the Apple's analogue one, the C64's and Atari's digital. */
    val joystick: JoystickKind
    /** The Full keyboard's key its hint points at (the IIgs's RESET, for Ctrl-Reset), or null. */
    val hintedKey: String?

    /** The actions it has keys for: the shared ones it has, and its family's own. */
    val actions: KeyActions

    /** Its keys as the screen shows them: the Full keyboard, SPLIT and the editor's palette. */
    val keys: KeyboardKeys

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
}

/**
 * The keyboard has a key for [action]: one of its named keys
 * ([KeyboardLayout.actions]), or a character it can type
 * ([KeyboardLayout.encode] sends something for it). A character it has no
 * key for, such as `~` on a keyboard without one, is no key of this
 * keyboard. One rule for every keyboard, so none can answer otherwise.
 */
fun KeyboardLayout.has(action: String?): Boolean {
    val key = actions.metadata(action) ?: return false
    return key.category != KeyActionCategory.CHARACTER || encode(key.action, Modifiers.NONE) != null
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

    /** Hold one of the machine's buttons ([KeyActionBehavior.MachineButton]). */
    data class MachineButton(val button: Int) : PhysicalKeyResult

    /** Press the keyboard's locking key [action] ([KeyActionBehavior.Lock]), as its on-screen key does. */
    data class Lock(val action: String) : PhysicalKeyResult

    /** A key this keyboard doesn't have: swallow it, do nothing. */
    data object Swallow : PhysicalKeyResult

    /** Not for the machine (Back, volume, Caps Lock …): let Android handle it. */
    data object PassThrough : PhysicalKeyResult
}
