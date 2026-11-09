package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The files going to the shared modules name no machine
 * (SHARED_MODULES_DESIGN.md section 5): every main file whose module in
 * [ModulePlan] is shared, which its package says.
 *
 * Only code and its texts are read: a comment may give a machine as an
 * example. The flavours' folders (`src/asimov`, `src/offline`) are Apple's
 * or the app's, so only `src/main` is read.
 */
class NoMachineNamesTest {
    private val root = File("src/main/java")

    @Test
    fun noSharedFileNamesAMachine() {
        assertTrue("no sources at ${root.absolutePath}", root.isDirectory)
        val found = root.walk().filter { it.extension == "kt" }
            .map { it.relativeTo(root).invariantSeparatorsPath to it }
            .filter { (path, _) -> ModulePlan.moduleOf(path)?.shared ?: true }
            .flatMap { (path, file) ->
                KotlinCode.codeOf(file.readText()).lines().withIndex()
                    .filter { MACHINE.containsMatchIn(it.value) }
                    .map { "$path:${it.index + 1}: ${it.value.trim()}" }
            }
            .sorted().toList()
        assertEquals("Shared files that name a machine", emptyList<String>(), found)
    }

    @Test
    fun everyFileTheAppListsIsThere() {
        val gone = ModulePlan.APP.filterNot { File(root, ModulePlan.OWN + it).isFile }
        assertEquals("Files on the app's list that aren't there (moved or renamed?)", emptyList<String>(), gone)
    }

    private companion object {
        val MACHINE = Regex(
            """apple|iigs|kegs|prodos|mockingboard|commodore|c64|amiga|kickstart|\b(?:iie|vice|uae)\b|dos 3\.3""",
            RegexOption.IGNORE_CASE
        )
    }
}
