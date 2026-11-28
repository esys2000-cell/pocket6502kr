package com.rainbowdev.pocket.library

/**
 * Where a controller's focus goes in PROGRAMS after an edit takes away the
 * row it was on, or moves it: the button pressed goes with its row, and
 * without a place to go the focus is on nothing at all (no frame, the d-pad
 * dead). Each answer is a list of [Spot]s, the first one still there taking
 * the focus.
 */
internal object ProgramsFocus {
    /** A place the focus can go. */
    sealed interface Spot {
        /** The disk's file [name], in the left pane. */
        data class DiskFile(val name: String) : Spot

        /** Program [index]'s [button], in the right pane. */
        data class Program(val index: Int, val button: ProgramButton) : Spot

        /** "Add a program…". */
        data object AddBox : Spot
    }

    /** A button on a program's row, left to right: its file icon (when the disk has files to start), its name, ▲, ▼, ✕. */
    enum class ProgramButton { FILE, NAME, UP, DOWN, REMOVE }

    /**
     * A disk file [added] across (A on it): the file that took its place in
     * the left pane ([leftBefore] → [leftAfter]), else the one before it;
     * the left pane emptied, the program it became ([programs] now, the new
     * one last).
     */
    fun afterAdd(leftBefore: List<String>, added: String, leftAfter: List<String>, programs: Int): List<Spot> {
        val at = leftBefore.indexOf(added).coerceAtLeast(0)
        val stay = leftAfter.getOrNull(at) ?: leftAfter.lastOrNull()
        // The new program's first button: its file icon when it has one, else its name.
        val program = if (programs > 0) listOf(ProgramButton.FILE, ProgramButton.NAME).map { Spot.Program(programs - 1, it) } else emptyList()
        return listOfNotNull(stay?.let(Spot::DiskFile)) + program
    }

    /** ✕ on program [index], [programs] left: the ✕ of the one that took its place, else the one before; none left, the add box. */
    fun afterRemove(index: Int, programs: Int): List<Spot> =
        if (programs == 0) listOf(Spot.AddBox)
        else listOf(Spot.Program(minOf(index, programs - 1), ProgramButton.REMOVE), Spot.AddBox)

    /**
     * ▲ or ▼ ([up]) moved a program to [to]: the same button on its new row,
     * so pressing again moves it on; at the top or bottom that one's greyed,
     * so the other.
     */
    fun afterMove(to: Int, up: Boolean): List<Spot> {
        val same = if (up) ProgramButton.UP else ProgramButton.DOWN
        val other = if (up) ProgramButton.DOWN else ProgramButton.UP
        return listOf(Spot.Program(to, same), Spot.Program(to, other))
    }
}
