package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbStart

/**
 * The Orb's program reader, for tests that hand it disks' files: its types
 * are one letter, Orb BASIC (A), binary (B), text (T) and Old BASIC (I),
 * which won't start directly; sound (S) never starts. It reads no disk's
 * bytes, so it lists no files; it suggests each file under its own name in
 * title case ("OIL BARON" is "Oil Baron").
 */
object OrbPrograms : ProgramReader {
    private val labels = mapOf('A' to "Orb BASIC", 'B' to "Binary", 'T' to "Text", 'I' to "Old BASIC")

    override val maxBytes = 1 shl 20
    override val maxNameLength = 30
    override val formats = "ORB DOS"
    override val directStartNote: String? = ProgramReader.SKIPS_THE_MENU
    override val extensions = setOf("dsk")

    override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? = null
    override fun suggestions(files: List<DiskFile>) = files.map { it.name }.map { name ->
        ProgramSuggestion(name.lowercase().split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }, name)
    }

    override fun canStart(type: FileType) = type.token.singleOrNull() in labels
    override fun typeLabel(type: FileType) = type.token.singleOrNull()?.let(labels::get) ?: type.token
    override fun startNote(type: FileType) = if (type == FileType("I")) "Old BASIC needs its language loaded first." else null
    override fun start(file: StartFile, program: String) = OrbStart(program)
}

/**
 * The Grand's own disk system, on `.gdk` disks: whole-word types, programs
 * (PRG) that start and data (SEQ) that doesn't; names of 16 characters at
 * most. It suggests files under their own names, as they are.
 */
object GrandPrograms : ProgramReader {
    override val maxBytes = 1 shl 20
    override val maxNameLength = 16
    override val formats = "GRAND DOS"
    override val directStartNote: String? = ProgramReader.SKIPS_THE_MENU
    override val extensions = setOf("gdk")

    override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? = null
    override fun suggestions(files: List<DiskFile>) = files.map { ProgramSuggestion(it.name, it.name) }

    override fun canStart(type: FileType) = type == FileType("PRG")
    override fun typeLabel(type: FileType) = if (type == FileType("PRG")) "Program" else type.token
    override fun startNote(type: FileType): String? = null
    override fun start(file: StartFile, program: String) = OrbStart("Grand: $program")
}

/** The Orb family's readers: ORB DOS's `.dsk` and GRAND DOS's `.gdk`. */
val ORB_READERS = ProgramReaders(listOf(OrbPrograms, GrandPrograms))

/** The library's readers with the Orb's only: its games read with [ORB_READERS]. */
val ORB_MACHINE_READERS = MachineReaders(listOf(MachineReaders.Family(OrbModel.CATALOG.groups, ORB_READERS)))
