package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbStart

/** The Kit's program reader, on its `.kit` cartridges: programs (P) start; it lists no files. */
object KitPrograms : ProgramReader {
    override val maxBytes = 1 shl 16
    override val maxNameLength = 8
    override val formats = "KIT ROM"
    override val extensions = setOf("kit")

    override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? = null
    override fun suggestions(files: List<DiskFile>) = files.map { ProgramSuggestion(it.name, it.name) }

    override fun canStart(type: FileType) = type == FileType("P")
    override fun typeLabel(type: FileType) = if (type == FileType("P")) "Program" else type.token
    override fun startNote(type: FileType): String? = null
    override fun start(file: StartFile, program: String) = OrbStart("Kit: $program")
}

/** The Kit family's readers: its `.kit` cartridges. */
val KIT_READERS = ProgramReaders(listOf(ProgramReaders.Family(KitModel.CATALOG.groups, listOf(KitPrograms))))
