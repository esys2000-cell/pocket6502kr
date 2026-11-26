package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.library.DiskFile
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.ProgramReader
import com.rainbowdev.pocket.library.ProgramSuggestion
import com.rainbowdev.pocket.library.StartFile

/**
 * The C64's disk reader (SHARED_MODULES_DESIGN.md 9.11): a `.d64`'s
 * directory ([D64Directory]), whose closed programs (PRG) START A PROGRAM
 * starts by name ([C64Start]). `.g64`, `.d71` and `.d81` aren't read.
 */
object C64Programs : ProgramReader {
    private val PRG = FileType(D64Directory.Type.PRG.name)

    override val maxBytes = D64Directory.MAX_BYTES
    override val maxNameLength = D64Directory.MAX_NAME
    override val formats = "1541 DOS"
    override val directStartNote: String? = ProgramReader.SKIPS_THE_MENU
    override val extensions = setOf("d64")

    override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? =
        D64Directory.entries(bytes)?.map { e ->
            DiskFile(e.name, PRG.takeIf { e.type == D64Directory.Type.PRG && e.closed && e.name.isNotEmpty() })
        }

    /**
     * Each program (not a data file: SEQ, USR, REL) whose name has a letter
     * or a digit in it (not a directory's ruled lines), cleaned
     * ("SPY VS SPY" → "Spy Vs Spy"), once per title.
     */
    override fun suggestions(files: List<DiskFile>): List<ProgramSuggestion> =
        files.filter { it.startType == PRG }.map { it.name }
            .filter { name -> name.any { it.isLetterOrDigit() } }
            .map { ProgramSuggestion(clean(it), it) }
            .filter { it.title.length > 1 }
            .distinctBy { it.title.lowercase() }

    override fun canStart(type: FileType) = type == PRG

    override fun typeLabel(type: FileType) = if (type == PRG) "Program" else type.token

    override fun startNote(type: FileType): String? = null

    override fun start(file: StartFile, program: String) = C64Start(file.file, program)

    /** Words in capitals, as the C64 shows names, made title case; runs of spaces and dots one space. */
    private fun clean(name: String): String =
        name.replace(Regex("""[\s.]+"""), " ").trim()
            .split(" ").joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }
}
