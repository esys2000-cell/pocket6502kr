package com.rainbowdev.pocket.library

/**
 * The badges on a card's strip, under its picture: the drive it's in, the
 * machine, and the count. Each comes in three lengths (decided 2026-11-05);
 * the card shows the longest set that fits ([longestThatFits]), so a card
 * in a drive with many disks never has its count cut.
 *
 * | Length | Drive | Machine | Count |
 * |---|---|---|---|
 * | Full | `IN D1` | its group's badge | `10 DISKS`, `12 PROGRAMS`, `HD` |
 * | Short | `D1` | its group's badge | `10 DSKS`, `12 PROG`, `HD` |
 * | Shortest | `D1` | its group's badge | `10`, `12`, `HD` |
 *
 * A game off floppies shows its kind's badge ([com.rainbowdev.pocket.core.MediaKind.badge]:
 * `HD`, `TAPE`, `CART`) in place of its disk count.
 */
internal data class CardBadges(
    val drive: String?,
    val machine: String?,
    val count: String?,
    /** The count is of programs on the disk (a compilation), not of disks. */
    val countsPrograms: Boolean
) {
    /** The badges shown, in order. */
    val labels: List<String> get() = listOfNotNull(drive, machine, count)

    enum class Length { FULL, SHORT, SHORTEST }

    companion object {
        /**
         * [game]'s badges at each [Length], longest first (lengths that come
         * out the same are left out). [drive] is the drive holding one of its
         * disks ("D1", "D2", "HD"), or null.
         */
        fun lengths(game: LibraryGame, drive: String?): List<CardBadges> =
            Length.entries.map { of(game, drive, it) }.distinct()

        fun of(game: LibraryGame, drive: String?, length: Length): CardBadges {
            val programs = game.contains.size > 1
            return CardBadges(
                drive = drive?.let { if (length == Length.FULL) "IN $it" else it },
                machine = game.group.badge,
                count = count(game, programs, length),
                countsPrograms = programs
            )
        }

        private fun count(game: LibraryGame, programs: Boolean, length: Length): String? {
            // "PROGRAMS": what's on the disk; the card itself is a title.
            if (programs) return game.contains.size.let { n ->
                when (length) {
                    Length.FULL -> "$n PROGRAMS"
                    Length.SHORT -> "$n PROG"
                    Length.SHORTEST -> "$n"
                }
            }
            game.bootKind?.badge?.let { return it }
            val n = game.presentDisks.size
            if (n < 2) return null
            return when (length) {
                Length.FULL -> "$n DISKS"
                Length.SHORT -> "$n DSKS"
                Length.SHORTEST -> "$n"
            }
        }
    }
}

/**
 * The first of these (longest first) whose [width] is at most [room]; the
 * last, the shortest, when none is.
 */
internal fun <T> List<T>.longestThatFits(room: Int, width: (T) -> Int): T =
    firstOrNull { width(it) <= room } ?: last()
