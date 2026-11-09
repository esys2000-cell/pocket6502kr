package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The shared modules' files name no machine (SHARED_MODULES_DESIGN.md
 * section 5): every Kotlin file in a shared module's source folders, main,
 * test and test fixtures. The tests' machine is the Orb, which no app has.
 *
 * Only code and its texts are read: a comment may give a machine as an
 * example.
 */
class NoMachineNamesTest {
    /** The shared modules' folders, from the app's (a unit test's working folder). */
    private val sharedModules = File("../../shared")

    private val sourceFolders: List<File> by lazy {
        sharedModules.listFiles().orEmpty().sorted()
            .flatMap { module -> File(module, "src").listFiles().orEmpty().sorted().map { File(it, "java") } }
            .filter { it.isDirectory }
    }

    @Test
    fun theSharedModulesAreRead() {
        assertTrue("no shared modules at ${sharedModules.absolutePath}", sourceFolders.isNotEmpty())
    }

    @Test
    fun noSharedFileNamesAMachine() {
        val found = sourceFolders.flatMap { folder ->
            folder.walk().filter { it.extension == "kt" }.flatMap { file ->
                val path = file.relativeTo(sharedModules).invariantSeparatorsPath
                KotlinCode.codeOf(file.readText()).lines().withIndex()
                    .filter { MACHINE.containsMatchIn(it.value) }
                    .map { "$path:${it.index + 1}: ${it.value.trim()}" }
            }.toList()
        }
        assertEquals("Shared files that name a machine", emptyList<String>(), found.sorted())
    }

    private companion object {
        val MACHINE = Regex(
            """apple|iigs|kegs|prodos|mockingboard|commodore|c64|amiga|kickstart|\b(?:iie|vice|uae)\b|dos 3\.3""",
            RegexOption.IGNORE_CASE
        )
    }
}
