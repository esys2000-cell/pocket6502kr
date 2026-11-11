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

/**
 * What a slot takes. A game card names a kind other than a floppy with its
 * [badge], so a hard disk, tape or cartridge game stands out.
 */
enum class MediaKind(val badge: String?) {
    FLOPPY(null),
    HARD_DISK("HD"),
    TAPE("TAPE"),
    CARTRIDGE("CART"),
    /** A program the machine puts straight into its memory, with no drive. */
    PROGRAM("PRG")
}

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
    /** It takes the file named [fileName]: its disk's extension is one of [formats] ([Packing.diskName]). */
    fun takes(fileName: String): Boolean = Packing.diskName(fileName)?.let { fileExtension(it) in formats } == true

    /**
     * It takes [fileName], or may: a zip, whose disk is checked when it's
     * copied in. For files listed but not read.
     */
    fun mayTake(fileName: String): Boolean = takes(fileName) || Packing.isZip(fileName)
}

/** The extension of the file [path] names, lowercase and without its dot; empty when it has none. */
fun fileExtension(path: String): String = path.substringAfterLast('/').substringAfterLast('.', "").lowercase()

/** One of these slots takes [fileName]: for an app's slots, it's one of the app's game files. */
fun List<MediaSlot>.anyTakes(fileName: String): Boolean = any { it.takes(fileName) }

/** One of these slots may take [fileName] ([MediaSlot.mayTake]). */
fun List<MediaSlot>.anyMayTake(fileName: String): Boolean = any { it.mayTake(fileName) }

/**
 * The booting slot of these that takes [fileName]: where BOOT puts that
 * disk, and so what kind of game it is. Null when no booting slot takes it.
 */
fun List<MediaSlot>.bootSlotFor(fileName: String): MediaSlot? = firstOrNull { it.boots && it.takes(fileName) }

/** No two booting slots take the same format, so [bootSlotFor] has one answer for every file. */
fun requireOneBootSlotPerFormat(slots: List<MediaSlot>) {
    val shared = slots.filter { it.boots }.flatMap { s -> s.formats.map { it to s.label } }
        .groupBy({ it.first }, { it.second }).filterValues { it.size > 1 }
    require(shared.isEmpty()) { "Booting slots that take the same formats: $shared" }
}
