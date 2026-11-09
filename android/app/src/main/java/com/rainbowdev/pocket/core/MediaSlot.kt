package com.rainbowdev.pocket.core

import kotlinx.serialization.Serializable

/**
 * A place on the machine that takes media (a drive), by its number. The
 * number is what saves record and what the engines are given, so a slot
 * keeps it for good.
 */
@Serializable
@JvmInline
value class SlotId(val number: Int)

enum class MediaKind { FLOPPY, HARD_DISK }

/** One of the machine's slots and what it takes. */
data class MediaSlot(
    val id: SlotId,
    val kind: MediaKind,
    /** What the screens call it: "D1", "HD". */
    val label: String,
    /** The file extensions it takes (lowercase, no dot). */
    val formats: Set<String>,
    /** BOOT on a game card puts the game in the booting slot of the game's kind. */
    val boots: Boolean,
    /** Media put in while the machine runs only takes effect at the next power on. */
    val onlyAtStart: Boolean = false,
    /** It has a light on the drive pill (tap it for the quick swap menu). */
    val hasLight: Boolean,
    /** The user can WRITE PROTECT the disk in it. */
    val takesWriteProtect: Boolean,
    /** The largest file it takes, packed or unpacked: anything bigger can't be its disk (or is a zip bomb). */
    val maxBytes: Long,
    /**
     * Its working copy's name begins with this ("_d1" → `_d1_cache.dsk`).
     * Copies already on the phone have it, so it never changes.
     */
    val filePrefix: String,
    /** The name a disk in it goes by when nothing recorded one (saves from before names were kept). */
    val unnamedFile: String
) {
    /** It takes the disk named [fileName]: its extension is one of [formats]. */
    fun takes(fileName: String): Boolean = fileName.substringAfterLast('.', "").lowercase() in formats
}
