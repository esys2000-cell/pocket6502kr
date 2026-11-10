package com.rainbowdev.pocket.library

/** A new name typed for a folder (RENAME in the plain list). */
object FolderName {

    /** Characters a memory card's FAT file system won't take in a name. */
    private const val NOT_ALLOWED = "/\\:*?\"<>|"

    /** The most bytes (UTF-8) a name can have on Android's file systems. */
    private const val MAX_BYTES = 255

    /**
     * Why [name] (trimmed) can't be a folder's new name among [others], the
     * names of everything else in its folder; null when it can.
     */
    fun problem(name: String, others: Collection<String>): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Type a name"
            trimmed == "." || trimmed == ".." -> "That name can't be used"
            trimmed.any { it in NOT_ALLOWED || it.isISOControl() } -> "A name can't have $NOT_ALLOWED in it"
            trimmed.toByteArray(Charsets.UTF_8).size > MAX_BYTES -> "That name is too long"
            others.any { it.equals(trimmed, ignoreCase = true) } -> "Something here is already called $trimmed"
            else -> null
        }
    }
}
