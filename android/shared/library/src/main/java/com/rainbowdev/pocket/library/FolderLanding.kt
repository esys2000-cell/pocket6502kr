package com.rainbowdev.pocket.library

/**
 * Where a controller lands in a folder's list or grid after moving from one
 * folder to the next, since the row it pressed goes with the folder it was
 * in (without a place to go the focus is on nothing: no frame, the d-pad
 * dead): a folder opened, its first entry; one left by its way back ("..",
 * B), the folder it came out of, as a file manager does. The library's list
 * and grid and an online library's browser all land by it.
 */
sealed interface FolderLanding {
    /** A folder was opened: its first entry. */
    data object Inside : FolderLanding

    /** The folder [key] was left, up: its row in the folder above. */
    data class OutOf(val key: String) : FolderLanding

    /**
     * The entry it lands on, an index into [keys] (the folder's rows after
     * its way back, in order); null when the folder is empty: the way back.
     * A folder left that isn't there any more lands on the first entry.
     */
    fun pick(keys: List<String>): Int? {
        val first = 0.takeIf { keys.isNotEmpty() }
        return when (this) {
            Inside -> first
            is OutOf -> keys.indexOf(key).takeIf { it >= 0 } ?: first
        }
    }

    companion object {
        /**
         * From the folder at path [from] to the one at [to] (each from the
         * top): down into it, [Inside]; up out of it, [OutOf] the folder left
         * on the way; null for anything else (the same folder read again,
         * another folder chosen): the screen gives the focus then.
         */
        fun between(from: List<String>, to: List<String>): FolderLanding? = when {
            to.size > from.size && to.subList(0, from.size) == from -> Inside
            to.size < from.size && from.subList(0, to.size) == to -> OutOf(from[to.size])
            else -> null
        }
    }
}
