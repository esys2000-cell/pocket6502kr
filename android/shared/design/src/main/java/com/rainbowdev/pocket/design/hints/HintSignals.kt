package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.PortInput

/**
 * What the app is doing now, as far as hints care. The screen builds one from
 * state it already has; nothing else in the app knows hints exist. Plain
 * values, so the hints package depends on nothing in the app.
 */
data class HintSignals(
    /**
     * The screen in front, or null while something covers everything (a
     * toolbar menu, ROM setup, About, a dialog without a hint host). DIALOG is
     * worked out by [HintController] from the popups open.
     */
    val front: HintLayer? = null,
    /** INPUT → CONTROLLER. */
    val controllerMode: Boolean = false,
    /** At least one controller is connected. */
    val controllerConnected: Boolean = false,
    /** INPUT → SPLIT. */
    val splitMode: Boolean = false,
    /** FULL with its keys hidden. */
    val fullKeysHidden: Boolean = false,
    /** The Full keyboard's keys are over the picture. */
    val keysShowing: Boolean = false,
    /** INPUT → TOUCHSCREEN (a controller works at the same time). */
    val touchscreenMode: Boolean = false,
    /** A disk in D1 or D2 is write-protected. */
    val writeProtected: Boolean = false,
    /** A machine with a tape deck runs with a tape in it: its light's menu has the deck's keys. */
    val tapeInDeck: Boolean = false,
    /** The machine is running with a disk in its first drive with a light (D1). */
    val playingDisk: Boolean = false,
    /** The Apple II is running. */
    val running: Boolean = false,
    /** VIEW → VIEWPORT is unlocked: the picture can be pinched. */
    val viewportUnlocked: Boolean = false,
    /** INPUT → WORDS, with the machine running (before, WORDS is off). */
    val wordsTyping: Boolean = false,
    /** WORDS: the line is empty. */
    val wordsLineEmpty: Boolean = false,
    /** WORDS: the Apple's text screen has words to tap. */
    val wordsOnScreen: Boolean = false,
    /** WORDS: a command has been sent since the app started. */
    val wordsSent: Boolean = false,
    /** A real mouse is over the picture of a machine with a mouse, not captured. */
    val mouseOnPicture: Boolean = false,
    /**
     * The app's inputs the machine's control ports could take but nothing in
     * them does (SYS → CONTROL PORTS): a strip control that drives one does nothing.
     */
    val unplugged: Set<PortInput> = emptySet(),
    /** A modifier (CTRL, ⇧, C=) is tapped to wait for the next key again, on the screen's keys: it could lock instead. */
    val modifierWaiting: Boolean = false
)
