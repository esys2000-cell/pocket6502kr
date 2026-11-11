package com.rainbowdev.pocket.saves

/**
 * SAVES → AUTOSAVE SESSION: what the last session (saved by itself when the app
 * leaves the screen) is used for when the app starts again.
 *
 * Every choice but [OFF] keeps saving it; they only differ in how it's
 * offered. [OFF] stops saving and offers nothing on start; a session already
 * saved stays in ▶ LOAD as AUTOSAVE SESSION, to resume or delete there.
 */
enum class SessionOnStart(
    /** Stored in the settings; never change. */
    val id: String,
    /** The SAVES menu's line for it. */
    val label: String,
    /** Shown next to AUTOSAVE SESSION. */
    val shortLabel: String
) {
    /** A CONTINUE panel on the start screen: tap it, or ignore it. */
    CONTINUE("continue", "OFFER ON START", "OFFER"),
    /** Goes straight back into the game. */
    RESUME_AT_ONCE("resume", "AUTO RESUME", "AUTO RESUME"),
    /** Saved, but nothing on start; it's in ▶ LOAD as AUTOSAVE SESSION. */
    DONT_OFFER("quiet", "SAVE ONLY", "SAVE ONLY"),
    /** Not saved at all. */
    OFF("off", "OFF", "OFF");

    val saves: Boolean get() = this != OFF

    /** The session is offered when the app starts (a CONTINUE panel, or straight back in). */
    val offers: Boolean get() = this == CONTINUE || this == RESUME_AT_ONCE

    companion object {
        val DEFAULT = CONTINUE

        /** Unknown ids (e.g. from a newer version) read as [DEFAULT]. */
        fun fromId(id: String?): SessionOnStart = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
