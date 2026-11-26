package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.library.DiskFile
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.ProgramReader
import com.rainbowdev.pocket.library.ProgramSuggestion
import com.rainbowdev.pocket.library.StartFile
import com.rainbowdev.pocket.media.LhaArchive
import java.io.IOException

/**
 * A WHDLoad game's programs (WHDLOAD_DESIGN.md, WH-c): its slaves. BOOT
 * starts the main one ([AmigaWhdloadGame.main]); START A PROGRAM starts any.
 * An archive with more than one (an ECS and an AGA version) offers them all
 * as its programs, the main one first, so its card lists every version and
 * START A PROGRAM (shown for two or more) reaches each.
 */
object AmigaWhdloadPrograms : ProgramReader {
    /** A slave: WHDLoad starts the game with it. */
    private val SLAVE = FileType("SLAVE")

    /** A WHDLoad game read for its slaves is held whole; a bigger one (some CD32 conversions) lists none. */
    override val maxBytes = 64 * 1024 * 1024
    override val maxNameLength = 255
    override val formats = "WHDLoad"
    override val directStartNote: String? = null
    override val extensions = AmigaSlots.WHDLOAD_GAMES

    override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? = try {
        LhaArchive.of(bytes).entries.filter { !it.isFolder }.map { entry ->
            DiskFile(entry.path, SLAVE.takeIf { entry.name.endsWith(".slave", ignoreCase = true) })
        }
    } catch (e: IOException) {
        null
    }

    /** Every slave when there's more than one, the main one first, each named without ".slave"; none for one, which BOOT starts. */
    override fun suggestions(files: List<DiskFile>): List<ProgramSuggestion> {
        val slaves = slavesOf(files)
        if (slaves.size < 2) return emptyList()
        val main = AmigaWhdloadGame.main(slaves)
        return slaves.sortedBy { it != main }.map(::named)
    }

    override fun canStart(type: FileType) = type == SLAVE

    override fun typeLabel(type: FileType) = if (canStart(type)) "WHDLoad slave" else type.token

    override fun startNote(type: FileType): String? = null

    override fun start(file: StartFile, program: String) = AmigaSlaveStart(file.file, program)

    /** BOOT asks which slave of an archive with several and no main one ([AmigaWhdloadGame.main]); one with a main one it starts as it is. */
    override fun bootChoices(files: List<DiskFile>): List<ProgramSuggestion>? {
        val slaves = slavesOf(files)
        return slaves.takeIf { it.size > 1 && AmigaWhdloadGame.main(it) == null }?.map(::named)
    }

    private fun slavesOf(files: List<DiskFile>): List<String> = files.filter { it.startType == SLAVE }.map { it.name }

    /** A slave as a program: named as its file, without its folder or ".slave". */
    private fun named(slave: String) = ProgramSuggestion(slave.substringAfterLast('/').substringBeforeLast('.'), slave)
}

/** START A PROGRAM's start of a WHDLoad game: WHDLoad with the slave at [slave] in the archive. */
data class AmigaSlaveStart(val slave: String, override val title: String) : FamilyStart {
    companion object {
        /** [start] as the Amiga's: shared code only hands back what the Amiga's reader built. */
        fun of(start: FamilyStart?): AmigaSlaveStart? = when (start) {
            null -> null
            is AmigaSlaveStart -> start
            else -> throw IllegalArgumentException("Not an Amiga start: $start")
        }
    }
}
