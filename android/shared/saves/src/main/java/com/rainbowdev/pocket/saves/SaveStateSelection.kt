package com.rainbowdev.pocket.saves

/**
 * What SAVES → SAVE STATES has chosen: one save, for RESUME, EXPORT FILES
 * and DELETE ([Single]), or, while selecting, the saves ticked for
 * DELETE (n) ([Several]). Selecting starts with SELECT, or with a long
 * press on a save, which ticks it, as a card's does in the library.
 *
 * Only the saves shown count (FIND hides the rest): a save chosen that's
 * gone, deleted or filtered away, isn't chosen, so nothing hidden is ever
 * deleted.
 */
sealed interface SaveStateSelection {
    /** One save picked, or none. */
    data class Single(val picked: String? = null) : SaveStateSelection
    /** Selecting: the saves ticked. */
    data class Several(val ticked: Set<String> = emptySet()) : SaveStateSelection {
        /** [id] ticked, or unticked if it was. */
        fun toggle(id: String) = Several(if (id in ticked) ticked - id else ticked + id)
    }

    /** Selecting: the saves show tick boxes, and the buttons are PICK…, ALL, DELETE (n) and DONE. */
    val selecting: Boolean get() = this is Several

    /** [save] is picked, or ticked: its row shows lit. */
    fun isChosen(save: GameBookmark): Boolean = when (this) {
        is Single -> picked == save.id
        is Several -> save.id in ticked
    }

    /** A tap on [save]: picks it (or unpicks it); while selecting, ticks it (or unticks it). */
    fun tap(save: GameBookmark): SaveStateSelection = when (this) {
        is Single -> Single(if (picked == save.id) null else save.id)
        is Several -> toggle(save.id)
    }

    /** A long press on [save]: selecting starts with it ticked; while selecting, it's a tap. */
    fun hold(save: GameBookmark): SaveStateSelection = when (this) {
        is Single -> Several(setOf(save.id))
        is Several -> toggle(save.id)
    }

    /** The one save picked, of those [shown]; null when none is. */
    fun picked(shown: List<GameBookmark>): GameBookmark? =
        (this as? Single)?.picked?.let { id -> shown.firstOrNull { it.id == id } }

    /** The saves ticked, of those [shown]. */
    fun ticked(shown: List<GameBookmark>): List<GameBookmark> =
        (this as? Several)?.let { several -> shown.filter { it.id in several.ticked } }.orEmpty()

    /** ALL is NONE: every save ALL ticks in [shown] is ticked. */
    fun allTicked(shown: List<GameBookmark>): Boolean {
        val all = everySave(shown)
        return all.isNotEmpty() && this is Several && ticked.containsAll(all)
    }

    /** ALL, or NONE when [allTicked]: every save of [shown] but AUTOSAVE SESSION, or none. */
    fun allOrNone(shown: List<GameBookmark>): SaveStateSelection =
        Several(if (allTicked(shown)) emptySet() else everySave(shown))

    companion object {
        /** SELECT: selecting, nothing ticked yet. */
        val SELECTING: SaveStateSelection = Several()
        /** DONE, or a start: nothing chosen. */
        val NONE: SaveStateSelection = Single()

        /** PICK…: the saves of [shown] that [rule] ticks at [now] ([SaveStatePicks]), and no others. */
        fun picked(rule: SaveStatePicks.Rule, shown: List<GameBookmark>, now: Long): Several =
            Several(SaveStatePicks.pick(rule, shown, now))

        /** What ALL ticks: every save of [shown] but AUTOSAVE SESSION, as PICK…'s rules skip it; tick that by hand. */
        fun everySave(shown: List<GameBookmark>): Set<String> =
            shown.filterNot(SaveStatePicks::isSession).mapTo(LinkedHashSet()) { it.id }
    }
}
