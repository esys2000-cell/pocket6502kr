package com.pocket6502

import com.pocket6502.ModulePlan.Module
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * No file uses one from a module its own may not use
 * ([ModulePlan.Module.reach]), so stage B can move the files as they are:
 * a main file uses main files, and a test file main and test files (its
 * modules' test fixtures). Until the modules exist the compiler can't hold
 * the boundaries; this test does, by name: a file uses another's top-level
 * declaration when it names it and shares its package or imports it. It
 * reads the app's folders and the shared modules moved out so far. Once
 * Gradle holds every boundary, stage B deletes this test.
 */
class ModulePlanTest {
    /** A source folder, and the app's own files in it. */
    private class Root(val dir: File, val app: List<String>, val test: Boolean)

    private val roots = listOf(
        Root(File("src/main/java"), ModulePlan.APP, test = false),
        Root(File("src/test/java"), ModulePlan.APP_TESTS, test = true)
    ) + ModulePlan.sharedSourceFolders().map { Root(it, emptyList(), test = it.parentFile.name != "main") }

    private class Source(val path: String, code: String, val root: Root) {
        val module: Module? = ModulePlan.moduleOf(path, root.app)
        val pkg = KotlinCode.packageOf(code)
        val imports = KotlinCode.importsOf(code)
        val declares = KotlinCode.topLevelNamesOf(code)
        val names = KotlinCode.namesIn(code)

        /** Where it is: "test:" before a test file's path. */
        val label = if (root.test) "test:$path" else path

        /** This file can see [name] from [other] without qualifying it. */
        fun sees(other: Source, name: String) = other.pkg == pkg || "${other.pkg}.$name" in imports
    }

    private val sources: List<Source> by lazy {
        roots.flatMap { root ->
            root.dir.walk().filter { it.extension == "kt" }
                .map { Source(it.relativeTo(root.dir).invariantSeparatorsPath, KotlinCode.codeOf(it.readText()), root) }
                .toList()
        }
    }

    @Test
    fun everyFileHasAModule() {
        assertEquals("Files the plan doesn't place", emptyList<String>(), sources.filter { it.module == null }.map { it.label })
    }

    @Test
    fun noFileUsesOneItsModuleMayNot() {
        val declaring = sources.flatMap { s -> s.declares.map { it to s } }.groupBy({ it.first }, { it.second })
        val found = sources.flatMap { user ->
            val from = user.module ?: return@flatMap emptyList()
            user.names.flatMap { name ->
                declaring[name].orEmpty()
                    .filter { it !== user && (user.root.test || !it.root.test) && user.sees(it, name) }
                    .map { it to name }
            }
                .filter { (used, _) -> used.module?.let { it !in from.reach } ?: false }
                .groupBy({ it.first }, { it.second })
                .map { (used, names) -> "${user.label} -> ${used.label}: ${names.sorted().joinToString()}" }
        }.sorted()
        assertEquals("Uses across the plan's boundaries", "", found.joinToString("\n"))
    }
}
