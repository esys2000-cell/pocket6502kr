package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The shared modules' files name no machine (SHARED_MODULES_DESIGN.md
 * section 5): every Kotlin and C file in a shared module's source sets,
 * main, test and test fixtures. The tests' machine is the Orb, which no app
 * has.
 *
 * Only code and its texts are read: a comment may give a machine as an
 * example.
 */
class NoMachineNamesTest {
    /** The shared modules' folders, from the app's (a unit test's working folder). */
    private val sharedModules = File("../../shared")

    /** Each shared source file, with the reader for its language. */
    private val sourceFiles: List<Pair<File, (String) -> String>> by lazy {
        sharedModules.listFiles().orEmpty().sorted()
            .flatMap { module -> File(module, "src").listFiles().orEmpty().sorted() }
            .flatMap { sourceSet -> sourceSet.walk().sorted().toList() }
            .mapNotNull { file -> READERS[file.extension]?.let { file to it } }
    }

    @Test
    fun theSharedModulesKotlinAndCAreRead() {
        assertTrue("no shared modules at ${sharedModules.absolutePath}", sourceFiles.isNotEmpty())
        assertTrue("no shared C files read", sourceFiles.any { (file, _) -> file.extension == "c" })
    }

    @Test
    fun noSharedFileNamesAMachine() {
        val found = sourceFiles.flatMap { (file, codeOf) ->
            val path = file.relativeTo(sharedModules).invariantSeparatorsPath
            codeOf(file.readText()).lines().withIndex()
                .filter { MACHINE.containsMatchIn(it.value) }
                .map { "$path:${it.index + 1}: ${it.value.trim()}" }
        }
        assertEquals("Shared files that name a machine", emptyList<String>(), found.sorted())
    }

    private companion object {
        val READERS: Map<String, (String) -> String> = mapOf(
            "kt" to KotlinCode::codeOf,
            "c" to CCode::codeOf,
            "h" to CCode::codeOf
        )

        val MACHINE = Regex(
            """apple|iigs|kegs|prodos|mockingboard|commodore|c64|amiga|amiberry|puae|kickstart|whdload|atari|altirra|atascii|\b(?:iie|vice|uae|aros|antic|pokey|gtia)\b|dos 3\.3""",
            RegexOption.IGNORE_CASE
        )
    }
}
