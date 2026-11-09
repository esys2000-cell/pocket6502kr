package com.rainbowdev.pocket.library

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

    override fun canRead(fileName: String) = false
    override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? = null
    override fun suggestions(names: List<String>) = names.map { name ->
        ProgramSuggestion(name.lowercase().split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }, name)
    }

    override fun canStart(type: FileType) = type.token.singleOrNull() in labels
    override fun typeLabel(type: FileType) = type.token.singleOrNull()?.let(labels::get) ?: type.token
    override fun startNote(type: FileType) = if (type == FileType("I")) "Old BASIC needs its language loaded first." else null
    override fun start(file: StartFile, program: String) = OrbStart(program)
}
