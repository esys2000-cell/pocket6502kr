package com.rainbowdev.pocket.core

/**
 * What an engine can do besides [Engine]'s core. Each is null when the
 * engine hasn't got it, so "has it?" is a null check, not a magic result.
 */
class Capabilities(
    val keyboard: KeyboardPort? = null,
    val machineButtons: MachineButtons? = null,
    val analogueJoystick: AnalogueJoystick? = null,
    val digitalJoysticks: DigitalJoysticks? = null,
    val mouse: MousePort? = null,
    val dial: DialPort? = null,
    val controlPortWiring: ControlPortWiring? = null,
    val paste: PastePort? = null,
    /** The keyboard as it is now: its keys' fronts, how a paste is typed. */
    val keyboardNow: KeyboardNowPort? = null,
    val textScreen: TextScreenPort? = null,
    val mediaActivity: MediaActivity? = null,
    val writeProtect: WriteProtect? = null,
    /** The tape's deck, in the TAPE light's menu. */
    val tapeDeck: TapeDeck? = null,
    val border: BorderPort? = null,
    val videoModes: VideoModePort? = null,
    val soundCard: SoundCardPort? = null,
    val soundCardSwitch: SoundCardSwitch? = null,
    val programStart: ProgramStartPort? = null,
    val fastLoading: FastLoadingPort? = null,
    /**
     * A reset starts what's in the drives (AppleWin). False on the IIgs:
     * KEGS's reset is the IIgs's Ctrl-Reset, which goes back to what's running.
     */
    val resetStartsMedia: Boolean = true
)

interface KeyboardPort {
    /** [code] (the keyboard's, [com.rainbowdev.pocket.core.KeyboardLayout.encode]) goes down; [pressToken] lets it up. */
    fun keyDown(pressToken: Long, code: Int)
    fun keyUp(pressToken: Long)
    fun releaseAll()
    fun setCapsLock(on: Boolean)
}

/**
 * The machine's buttons apart from its joystick's, held as a mask (bit 0 is
 * button 0). The Apple's Open and Solid Apple: the IIe wires them to its
 * fire-button inputs, the IIgs has them as its Command and Option keys.
 */
fun interface MachineButtons {
    fun set(mask: Int)
}

/** The Apple's paddles: two axes and their buttons. */
interface AnalogueJoystick {
    /** Each axis from -1 to 1. */
    fun setAxes(x: Float, y: Float)
    /** Fire buttons held, as a mask (bit 0 is button 0). */
    fun setButtons(mask: Int)
}

/** Joysticks that are switches: four directions and fire, one or more ports. */
interface DigitalJoysticks {
    /** How many ports there are, numbered from 0. */
    val ports: Int
    /** [port] now has [held] down, and nothing else. */
    fun set(port: Int, held: JoystickState)
}

interface MousePort {
    /** How many buttons it has (the IIgs's: 1). */
    val buttons: Int
    /** Moves the pointer by [dx], [dy] (the machine's pixels) with [held] down. */
    fun move(dx: Int, dy: Int, held: MouseButtons)
    /** A finger touched the touchpad: the pointer starts from where the machine shows it. */
    fun sync()
}

/**
 * What takes the dial ([PortInput.Dial]): a machine's paddles where they're
 * devices of their own (the C64's, the Atari's). A machine whose paddles are
 * its analogue joystick (the Apple's) has none: the dial turns that.
 */
fun interface DialPort {
    /** Turned to [turn], from 0 (what's in reads its lowest) to 1 (its highest), with its fire [firing]. */
    fun set(turn: Float, firing: Boolean)

    companion object {
        /** Where a dial is until it's turned: the middle, so neither end is favoured. */
        const val MIDDLE = 0.5f
    }
}

/** SYS → CONTROL PORTS ([MachineModel.controlPorts]): what's plugged into each port. */
fun interface ControlPortWiring {
    /** [ports] are what's in from now on, in place of what was. False when the running machine didn't take them. */
    fun wire(ports: ControlPorts): Boolean
}

interface PastePort {
    /** Starts typing [keys] (the codes its [KeyboardNow.paste] gives). The count, or < 0. */
    fun start(keys: ByteArray): Int
    fun cancel()
    /** Characters not yet taken by the program, or -1 when no paste is running. */
    fun remaining(): Int
}

/** WORDS: the text on the screen. */
fun interface TextScreenPort {
    /** The text on screen now, placed where it sits in this engine's frame; null when there's none (graphics). */
    fun read(): TextGrid?
}

/** The drive pill's lights. */
fun interface MediaActivity {
    /** The drives' lights now; null when nothing is running. */
    fun snapshot(): DriveActivity?
}

/** WRITE PROTECT for a disk until it's ejected or swapped. */
fun interface WriteProtect {
    fun set(slot: SlotId, on: Boolean): WriteProtectResult
}

/** How [WriteProtect.set] went. */
sealed interface WriteProtectResult {
    data object Set : WriteProtectResult
    /** The disk stays protected whatever was asked (one the engine can't write back); [reason] is what the user is told. */
    data class StaysOn(val reason: String) : WriteProtectResult
    /** Nothing changed, for the engine's [code] (an empty drive, say): for the log. */
    data class Failed(val code: Int) : WriteProtectResult
}

/** VIEW → BORDER: frames from now on show the screen's border, or only the screen. */
fun interface BorderPort {
    fun show(on: Boolean): SettingResult
}

/** The engine's CRT colour modes (`VideoMode`): VIEW → VIDEO. */
fun interface VideoModePort {
    /** The mode now shown, or < 0 if refused. */
    fun set(index: Int): Int
}

/** A sound card beside the machine's own sound (the Apple's Mockingboard). */
fun interface SoundCardPort {
    fun setVolume(percent: Int): Int
}

/** A sound card that can be switched in or out (the IIgs's slot 4). */
interface SoundCardSwitch {
    /** In, out, or null while it isn't known (no machine with it has run yet). */
    fun isOn(): Boolean?
    /** From the next power-on (not a reset). 0, or < 0 if it can't be switched now. */
    fun set(on: Boolean): Int
}

/** SYS → FAST LOADING ([MachineModel.loadsFast]): loads run fast from now on, or at the machine's own speed. */
fun interface FastLoadingPort {
    fun set(on: Boolean): SettingResult
}

/** How a setting given to the running machine went ([FastLoadingPort], [BorderPort]). */
sealed interface SettingResult {
    data object Set : SettingResult
    /** The machine goes on as it was, for the engine's [code] (its core refused, say): for the message. */
    data class Failed(val code: Int) : SettingResult
}

/** START A PROGRAM's progress for the running boot. */
fun interface ProgramStartPort {
    fun outcome(): ProgramStartOutcome
}

sealed interface ProgramStartOutcome {
    /** Still trying. */
    data object Waiting : ProgramStartOutcome
    /** Over: how it ended, for the log ("STARTED"). */
    data class Ended(val description: String) : ProgramStartOutcome
}
