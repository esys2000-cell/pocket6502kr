package com.pocket6502.disk

import com.pocket6502.core.SlotId

/** What one of the machine's slots held when a save was made. */
data class SavedMedium(
    val slot: SlotId,
    /** Its file name; null in saves from before names were kept. */
    val name: String?,
    /** The user's file it came from (a document URI); null when there's none. */
    val uri: String?,
    /**
     * SHA-256 of its bytes then: the save's own copy is kept under it
     * ([GameBookmarkManager.diskSnapshotFile]). Null in saves from before
     * copies were kept.
     */
    val hash: String?,
    /** Where it sits in the user's disk folder ("Games/Lode Runner.dsk"), or null. */
    val path: String?,
    /** WRITE PROTECT was on (engines' own save states don't keep it). */
    val writeProtected: Boolean = false
) {
    /** For lists: the file name without its extension, underscores as spaces. */
    val displayName: String?
        get() = name?.substringBeforeLast('.')?.replace('_', ' ')
}
