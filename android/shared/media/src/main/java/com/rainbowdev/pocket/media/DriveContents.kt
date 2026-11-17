package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId

/** A drive as the library and browser show it: its slot, and the name of the disk in it (null when empty). */
data class DriveContents(val slot: MediaSlot, val diskName: String?) {
    companion object {
        /** Each of [slots], in order, with the disk [diskIn] says it holds. */
        fun of(slots: List<MediaSlot>, diskIn: (SlotId) -> String?): List<DriveContents> =
            slots.map { DriveContents(it, diskIn(it.id)) }
    }
}

/** A drive holds the disk named [name]. */
fun List<DriveContents>.holds(name: String): Boolean = any { it.diskName == name }

/** The first drive holding one of [names]; null when none does. */
fun List<DriveContents>.holding(names: Set<String>): DriveContents? = firstOrNull { it.diskName in names }

/** The drives that take the disk named [fileName] ([MediaSlot.takes]); a zip's is the disk inside it. */
fun List<DriveContents>.taking(fileName: String): List<DriveContents> = filter { it.slot.takes(fileName) }

/** Where a picked disk goes: [picked] when this machine has that drive, else its first. */
fun List<DriveContents>.target(picked: SlotId?): SlotId =
    picked?.takeIf { id -> any { it.slot.id == id } } ?: first().slot.id
