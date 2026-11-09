package com.rainbowdev.pocket.saves

/**
 * The save-state list's PICK rules: which saves a rule ticks for deleting.
 * Rules never pick the last session (AUTOSAVE SESSION): it goes only when
 * ticked by hand. Pure, so it's unit tested.
 *
 * A save's date is when it was saved; saves from before save times were
 * recorded use their last-played time, the date the list shows for them.
 */
object SaveStatePicks {
    const val DAY_MS = 24L * 60 * 60 * 1000

    /** The rules offered, in menu order. */
    sealed interface Rule {
        /** Saved more than [days] days ago. */
        data class OlderThan(val days: Int) : Rule
        /** All but the newest [count] saves of each game. */
        data class KeepNewest(val count: Int) : Rule
    }

    /** The date a save counts as. */
    fun savedAt(save: GameBookmark): Long = save.createdAt ?: save.lastPlayed

    /** The game a save belongs to, as the list names it. */
    fun gameOf(save: GameBookmark): String = save.gameDisplayName

    /** A rule never picks this one: the last session. */
    fun isSession(save: GameBookmark): Boolean =
        save.hidden || save.id.startsWith(GameBookmarkManager.SESSION_ID_PREFIX)

    /** The ids of the saves in [saves] that [rule] picks, at [now]. */
    fun pick(rule: Rule, saves: List<GameBookmark>, now: Long): Set<String> {
        val candidates = saves.filterNot(::isSession)
        val picked = when (rule) {
            is Rule.OlderThan -> candidates.filter { now - savedAt(it) > rule.days * DAY_MS }
            is Rule.KeepNewest -> candidates
                .groupBy(::gameOf)
                .values
                .flatMap { game -> game.sortedByDescending(::savedAt).drop(rule.count) }
        }
        return picked.mapTo(LinkedHashSet()) { it.id }
    }
}
