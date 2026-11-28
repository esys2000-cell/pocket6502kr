package com.rainbowdev.pocket.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rainbowdev.pocket.controls.ControllerInput

/**
 * The bottom bar's buttons a controller lands on, in the bar's order, each
 * with its [menu] if it has one. The ones up to HELP are the walk ◀ ▶ make
 * from an open menu ([walks]); ⌨ is reached on the bar alone.
 */
internal enum class BarButton(val menu: ToolbarMenu?, val walks: Boolean = true) {
    SYS(ToolbarMenu.SYS), SAVES(ToolbarMenu.SAVES), LIBRARY(null), INPUT(ToolbarMenu.INPUT),
    VIEW(ToolbarMenu.VIEW), HELP(ToolbarMenu.HELP), KEYBOARD(null, walks = false);

    /** The walk's next button that way; null at either end of it (it stops there, never going round). */
    fun step(right: Boolean): BarButton? {
        val walk = entries.filter { it.walks }
        return walk.getOrNull(walk.indexOf(this) + if (right) 1 else -1)
    }

    companion object {
        fun of(menu: ToolbarMenu): BarButton = entries.first { it.menu == menu }
    }
}

/**
 * The bottom bar and a controller (CONTROLLER_MENUS_DESIGN.md decisions 9,
 * 10; JVM-tested): when the bar has the controller ([held], START + SELECT,
 * the game paused), where the d-pad was last on it ([last], where START +
 * SELECT goes back to), and the walk ◀ ▶ make from an open menu
 * ([walkingAt]: on LIBRARY no menu is open, but the walk goes on). The
 * toolbar draws it and moves the focus as it says; which menu is open stays
 * the toolbar's, as touch opens them too.
 */
@Stable
internal class BarFocus {
    /** START + SELECT gave the bar the controller, until B, a choice or a touch. */
    var held by mutableStateOf(false)
        private set

    /** The button the d-pad was last on: START + SELECT goes back there (SYS the first time). */
    var last by mutableStateOf(BarButton.SYS)
        private set

    /** The button the walk is on, while a controller walks the bar from an open menu. */
    var walkingAt by mutableStateOf<BarButton?>(null)
        private set

    /** What START + SELECT do now. */
    enum class Chord { TAKE_THE_BAR, BACK_TO_THE_GAME, NOTHING }

    /**
     * START + SELECT ([ControllerInput.menuChords]): from the game, the bar
     * takes the controller, back on [last]; on the bar or in one of its menus
     * ([menuOpen], a drive's quick swap too), everything there closes and the
     * game has it back, as a menu button closes the menu it opened; on a
     * screen over the game ([screenOver]: the library, PROGRAMS…) nothing,
     * as it may hold work not saved: B goes back through it.
     */
    fun chord(menuOpen: Boolean, screenOver: Boolean): Chord = when {
        held || menuOpen -> Chord.BACK_TO_THE_GAME.also { done() }
        screenOver -> Chord.NOTHING
        else -> Chord.TAKE_THE_BAR.also { held = true }
    }

    /**
     * [button] took the focus: the d-pad's last place, when the d-pad has the
     * bar ([held], or the [startScreen] where the app has the controller).
     * Otherwise it's Android's own pick (the first button, as a screen over
     * the game closes), not the d-pad's.
     */
    fun focused(button: BarButton, startScreen: Boolean) {
        if (held || startScreen) last = button
    }

    /** ◀ ▶ from [from] in an open menu or on the walk: the button it goes to, or null at an end (nothing moves). */
    fun walk(from: BarButton, right: Boolean): BarButton? {
        val to = from.step(right) ?: return null
        walkingAt = to
        return to
    }

    /** A menu's choice or a button's job done: the bar lets go (the game resumes, unless a screen opened over it). */
    fun done() {
        held = false
        walkingAt = null
    }

    /** B or a tap outside closed a menu: the walk ends; true when the bar still has the controller (its button takes the focus). */
    fun dismissed(): Boolean {
        walkingAt = null
        return held
    }

    /** B with no menu open is the bar's when it walks or has the controller. */
    fun takesBack(menuOpen: Boolean): Boolean = !menuOpen && (walkingAt != null || held)

    /** B on the bar: the walk ends first, on the bar; then the bar lets go, back to the game. */
    fun back() {
        if (walkingAt != null) walkingAt = null else held = false
    }

    /** A touch: the bar's turn is over, as a tap leaves the game going. */
    fun touched() {
        held = false
        walkingAt = null
    }
}
