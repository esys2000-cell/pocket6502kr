package com.rainbowdev.pocket.online

import com.rainbowdev.pocket.core.ModelFamily
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.fileExtension

/**
 * One online archive a family downloads from (SHARED_MODULES_DESIGN.md
 * 9.13): its names, what it saves, and how its places list. [P] is what a
 * place is to this archive (a folder's address, a letter, a search), so
 * [list] is only ever given its own places. [OnlineBrowser] makes it the
 * app's [com.rainbowdev.pocket.library.OnlineLibrary].
 */
interface OnlineSource<P : Any> {
    /** The machine its files are for: ONLINE LIBRARIES lists it by its name, the running machine's first. */
    val family: ModelFamily

    /** The sites it downloads from, credited on its row in ONLINE LIBRARIES and named in messages ("No connection to …"). */
    val sites: List<String>

    /** The browser's corner, in capitals. */
    val title: String

    /** The family's files: which downloads are listed, unpacked and saved. */
    val media: OnlineMedia

    /** Where the browser opens. */
    val top: P

    /** What's at [place]: places to open and files to download. Throws when the archive can't be read. */
    suspend fun list(place: P): List<OnlineEntry<P>>
}

/** A row in a listing. */
sealed interface OnlineEntry<out P> {
    val name: String

    /** Opens another listing. */
    data class Place<P>(override val name: String, val place: P) : OnlineEntry<P>

    /**
     * Downloads from [url] into the folder as [name], the file's own name
     * (a zip by its `.zip`), shown on its row as [shown]: the name without
     * its extension, unless the source has a better one (a game's title).
     */
    data class File(
        override val name: String,
        val url: String,
        val shown: String = name.substringBeforeLast('.')
    ) : OnlineEntry<Nothing>
}

/**
 * A family's files, as its online library sees them: the [formats] its
 * drives take (by extension), the [largestBytes] any of them holds, and
 * formats it [cantOpen] (by extension, naming the format) that a zip may
 * hold instead.
 */
class OnlineMedia(
    private val formats: Set<String>,
    val largestBytes: Long,
    private val cantOpen: Map<String, String> = emptyMap()
) {
    /** A file the family's drives take. */
    fun isMedia(fileName: String): Boolean = fileExtension(fileName) in formats

    /** A file worth listing: media, or packed media (`.zip`, `.gz`). */
    fun isListed(fileName: String): Boolean = isMedia(fileName) || Packing.isPacked(fileName)

    /** The format's name when it's one the family knows but can't open, else null. */
    fun cantOpen(fileName: String): String? = cantOpen[fileExtension(fileName)]
}
