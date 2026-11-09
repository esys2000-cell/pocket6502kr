package com.rainbowdev.pocket.controls

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The "Controller found" dialog: when it shows (CONTROLLER_INPUT_DESIGN.md,
 * Part 3). No Android code, so it's unit tested; the app keeps one per run
 * (in the ViewModel, which outlives rotations), so NO lasts until the app
 * restarts.
 *
 * Asks about each controller once, ever (decided 2026-10-28): a handheld's
 * built-in controls are always connected, so asking on every launch would
 * ask the same question every day. There's no setting (decided 2026-10-28):
 * after the one question the app never switches by itself, and the chosen
 * input (INPUT → CONTROLLER or TOUCHSCREEN) is saved across launches.
 */
class ControllerPrompt(
    /** The controllers asked about before, by [ConnectedPad.identity] (saved). */
    private val loadAsked: () -> Set<String>,
    private val saveAsked: (Set<String>) -> Unit
) {
    /** The dialog is showing. */
    var showing by mutableStateOf(false)
        private set

    /** NO answered in this run of the app. */
    private var declined = false

    /** The [ControllerInput.foundCount] already handled, so a rebuilt screen doesn't ask again. */
    private var handled = 0

    /**
     * Controllers were found: [found] is [ControllerInput.foundCount] now,
     * [connected] the identities of those connected. [inController]: the
     * input is CONTROLLER already.
     */
    fun onFound(found: Int, connected: Collection<String>, inController: Boolean) {
        if (found <= handled) return
        handled = found
        if (inController || declined || showing) return
        val asked = loadAsked()
        if (connected.all { it in asked }) return
        // Asked once per controller: these won't be asked about again.
        saveAsked(asked + connected)
        showing = true
    }

    /** The dialog was answered. */
    fun answer(yes: Boolean) {
        showing = false
        if (!yes) declined = true
    }
}
