package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The shared modules' files name no machine (SHARED_MODULES_DESIGN.md
 * section 5): every file in a shared module's folder ([ModulePlan.sharedSourceFolders]),
 * and every main and test file still in the app whose module in
 * [ModulePlan] is shared, which its package says. The tests' machine is
 * the Orb, which no app has.
 *
 * Only code and its texts are read: a comment may give a machine as an
 * example. The flavours' folders (`src/asimov`, `src/offline`,
 * `src/testAsimov`) are Apple's or the app's, so only `src/main` and
 * `src/test` are read there.
 */
class NoMachineNamesTest {
    private val main = File("src/main/java")
    private val test = File("src/test/java")

    @Test
    fun noSharedFileNamesAMachine() {
        val found = names(main, ModulePlan.APP, "") + names(test, ModulePlan.APP_TESTS, "test:") +
            ModulePlan.sharedSourceFolders().flatMap { names(it, emptyList(), "${it.relativeTo(ModulePlan.SHARED_MODULES).invariantSeparatorsPath}:") }
        assertEquals("Shared files that name a machine", emptyList<String>(), found.sorted())
    }

    @Test
    fun theSharedModulesAreRead() {
        assertTrue("no shared modules at ${ModulePlan.SHARED_MODULES.absolutePath}", ModulePlan.sharedSourceFolders().isNotEmpty())
    }

    @Test
    fun everyFileTheAppListsIsThere() {
        val gone = ModulePlan.APP.filterNot { File(main, ModulePlan.OWN + it).isFile } +
            ModulePlan.APP_TESTS.filterNot { File(test, ModulePlan.OWN + it).isFile }.map { "test:$it" }
        assertEquals("Files on the app's lists that aren't there (moved or renamed?)", emptyList<String>(), gone)
    }

    /** Each line in [root]'s shared files that names a machine, as "path:line: code" after [label]. */
    private fun names(root: File, app: List<String>, label: String): List<String> {
        assertTrue("no sources at ${root.absolutePath}", root.isDirectory)
        return root.walk().filter { it.extension == "kt" }
            .map { it.relativeTo(root).invariantSeparatorsPath to it }
            .filter { (path, _) -> ModulePlan.moduleOf(path, app)?.shared ?: true }
            .flatMap { (path, file) ->
                KotlinCode.codeOf(file.readText()).lines().withIndex()
                    .filter { MACHINE.containsMatchIn(it.value) }
                    .map { "$label$path:${it.index + 1}: ${it.value.trim()}" }
            }
            .toList()
    }

    private companion object {
        val MACHINE = Regex(
            """apple|iigs|kegs|prodos|mockingboard|commodore|c64|amiga|kickstart|\b(?:iie|vice|uae)\b|dos 3\.3""",
            RegexOption.IGNORE_CASE
        )
    }
}
