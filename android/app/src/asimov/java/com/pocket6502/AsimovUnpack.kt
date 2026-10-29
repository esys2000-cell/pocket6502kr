package com.pocket6502

/**
 * A `.zip` from Asimov is unpacked: the disks in it are saved into the
 * folder as their own files, and the zip itself isn't kept. AppleWin can
 * only use the first disk of a zip and locks any zip with more than one
 * entry (so nothing on it is ever saved), so a zip of a 2-disk game was
 * stuck on disk A and read-only.
 *
 * No Android code, so it's unit tested.
 */
object ZipUnpack {
    /** Entries saved as disks; anything else (notes, pictures, folders) is left out. */
    val DISK_EXTENSIONS = setOf("dsk", "do", "po", "nib", "woz", "2mg", "2img")

    /** Largest entry unpacked (a 32 MB 2mg hard disk fits; a zip bomb doesn't). */
    const val MAX_DISK_BYTES = 40L * 1024 * 1024

    fun isZip(fileName: String): Boolean = fileName.substringAfterLast('.', "").equals("zip", ignoreCase = true)

    /**
     * The disks to save from a zip's [entryNames] (paths inside the zip, folders
     * ending in `/`), as file names without the zip's folders, in zip order.
     * A name that comes twice is saved once (the first).
     */
    fun diskNames(entryNames: List<String>): List<String> {
        val seen = HashSet<String>()
        return entryNames.asSequence()
            .filterNot { it.endsWith("/") }
            .map { it.substringAfterLast('/').substringAfterLast('\\') }
            .filter { it.substringAfterLast('.', "").lowercase() in DISK_EXTENSIONS }
            .filter { !it.startsWith(".") && seen.add(it.lowercase()) }
            .toList()
    }

    /** The disks already in the folder ([inFolder]: its file names), ignoring case. */
    fun clashes(disks: List<String>, inFolder: Collection<String>): List<String> {
        val have = inFolder.mapTo(HashSet()) { it.lowercase() }
        return disks.filter { it.lowercase() in have }
    }

    /**
     * A disk's name on the finished row: without the part it shares with the
     * zip, e.g. "A Question of Scruples (4am crack) - Disk A (Program Disk).dsk"
     * from "A Question of Scruples (4am crack).zip" is "Disk A (Program Disk).dsk".
     * The whole name when that would leave nothing but the extension.
     */
    fun shortName(disk: String, zipName: String): String {
        val stem = zipName.substringBeforeLast('.')
        if (stem.isEmpty() || !disk.startsWith(stem, ignoreCase = true)) return disk
        val rest = disk.substring(stem.length).trimStart(' ', '-', '_', '.', '–', ',')
        return if (rest.isEmpty() || rest.startsWith(".") || !rest.contains('.') ||
            rest.substringBeforeLast('.').isBlank()
        ) disk else rest
    }
}

/** One disk a zip was unpacked into. [kept]: it was already there and SKIP kept the user's. */
data class UnpackedDisk(val name: String, val kept: Boolean = false)

/** The answer to REPLACE DISK FILES? */
enum class ClashChoice { REPLACE, SKIP, CANCEL }
