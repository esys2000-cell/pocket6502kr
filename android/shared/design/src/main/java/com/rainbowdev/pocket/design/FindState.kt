package com.rainbowdev.pocket.design


/**
 * One search box's state, the same on every screen that has FIND (disk
 * library, profiles, online libraries): FIND opens the box, the list follows what's
 * typed, CLEAR empties and closes it. Each screen keeps it where it keeps
 * its other state and says which texts of a row to look at ([matches]).
 *
 * No Android code, so it's unit tested.
 */
data class FindState(
    /** The box is showing. */
    val open: Boolean = false,
    /** What's typed, at most [MAX_LENGTH] characters. */
    val query: String = ""
) {
    /** The typed text without spaces at the ends: what's matched. */
    val needle: String get() = query.trim()

    /** The list is filtered (something other than spaces is typed). */
    val filtering: Boolean get() = needle.isNotEmpty()

    /** FIND: show the box, keeping what was typed. */
    fun opened(): FindState = copy(open = true)

    /** The box's text changed; longer text is cut to the limit. */
    fun typed(text: String): FindState =
        copy(query = text.take(MAX_LENGTH))

    /** CLEAR: empty and close the box. */
    fun cleared(): FindState = FindState()

    /**
     * A row matches when any of [texts] contains what's typed, ignoring
     * case. With nothing typed every row matches.
     */
    fun matches(vararg texts: String?): Boolean = matches(texts.asIterable())

    fun matches(texts: Iterable<String?>): Boolean {
        val n = needle
        if (n.isEmpty()) return true
        return texts.any { it != null && it.contains(n, ignoreCase = true) }
    }

    companion object {
        /** The longest text the box takes. */
        const val MAX_LENGTH = 80
    }
}
