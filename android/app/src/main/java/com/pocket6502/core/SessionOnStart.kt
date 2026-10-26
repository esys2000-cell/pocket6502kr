package com.pocket6502.core

/**
 * GAME → ON START: what the last session (saved by itself when the app
 * leaves the screen) is used for when the app starts again.
 *
 * Every choice but [OFF] keeps saving it; they only differ in how it's
 * offered. With [OFF] nothing is saved, and there's no session to offer:
 * turning it off asks whether to keep the session as a normal save or
 * delete it, so an old one is never offered later.
 */
enum class SessionOnStart(
    /** Stored in the settings; never change. */
    val id: String,
    /** The GAME menu's line for it. */
    val label: String,
    /** Shown next to ON START. */
    val shortLabel: String
) {
    /** A CONTINUE panel on the start screen: tap it, or ignore it. */
    CONTINUE("continue", "SHOW CONTINUE", "CONTINUE"),
    /** Goes straight back into the game. */
    RESUME_AT_ONCE("resume", "RESUME AT ONCE", "RESUME"),
    /** Nothing on start; it's in ▶ LOAD as LAST SESSION. */
    DONT_OFFER("quiet", "DON'T OFFER IT", "DON'T OFFER"),
    /** Not saved at all. */
    OFF("off", "OFF (DON'T SAVE)", "OFF");

    val saves: Boolean get() = this != OFF

    companion object {
        val DEFAULT = CONTINUE

        /** Unknown ids (e.g. from a newer version) read as [DEFAULT]. */
        fun fromId(id: String?): SessionOnStart = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
