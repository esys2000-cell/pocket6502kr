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
 * A WHDLoad game's programs (WHDLOAD_DESIGN.md, WH-c): its icons that run
 * WHDLoad, as on Workbench, or with none, its slaves ([AmigaWhdloadGame]).
 * One program: BOOT starts it. Several: BOOT asks which, and they're the
 * game's programs for PROGRAMS and START A PROGRAM.
 */
object AmigaWhdloadPrograms : ProgramReader {
    /** A WHDLoad game read for its programs is held whole; a bigger one (some CD32 conversions) lists none. */
    override val maxBytes = 64 * 1024 * 1024
    override val maxNameLength = 255
    override val formats = "WHDLoad"
    override val directStartNote: String? = null
    override val extensions = AmigaSlots.WHDLOAD_GAMES

    override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? = try {
        AmigaWhdloadGame.files(LhaArchive.of(bytes))
    } catch (e: IOException) {
        null
    }

    /** Its programs when it has more than one, each named as its icon or slave; none for one, which BOOT starts. */
    override fun suggestions(files: List<DiskFile>): List<ProgramSuggestion> = bootChoices(files).orEmpty()

    override fun canStart(type: FileType) = type == AmigaWhdloadGame.ICON || type == AmigaWhdloadGame.SLAVE

    override fun typeLabel(type: FileType) = when (type) {
        AmigaWhdloadGame.ICON -> "WHDLoad icon"
        AmigaWhdloadGame.SLAVE -> "WHDLoad slave"
        else -> type.token
    }

    override fun startNote(type: FileType): String? = null

    override fun start(file: StartFile, program: String) = AmigaWhdloadStart(file.file, program)

    /** BOOT asks which program of a game with several; one it starts as it is. */
    override fun bootChoices(files: List<DiskFile>): List<ProgramSuggestion>? =
        AmigaWhdloadGame.programPaths(files).takeIf { it.size > 1 }?.map { ProgramSuggestion(AmigaWhdloadGame.title(it), it) }
}

/** A WHDLoad game started with its [program]: an icon or a slave in its archive ([AmigaWhdloadGame.program]). */
data class AmigaWhdloadStart(val program: String, override val title: String) : FamilyStart {
    companion object {
        /** [start] as the Amiga's: shared code only hands back what the Amiga's reader built. */
        fun of(start: FamilyStart?): AmigaWhdloadStart? = when (start) {
            null -> null
            is AmigaWhdloadStart -> start
            else -> throw IllegalArgumentException("Not an Amiga start: $start")
        }
    }
}
