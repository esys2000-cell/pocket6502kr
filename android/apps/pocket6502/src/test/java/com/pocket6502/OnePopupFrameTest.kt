package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every popup is built on the one frame, `PopupFrame` (shared/design): a
 * question on `ConfirmDialog`, something to read on `NoticeDialog`, a list
 * of choices on `DialogFrame`. So each fits any screen and scrolls the same
 * way. Only `PopupFrame` opens a window of its own; this reads the app's
 * Kotlin, every module's, for any other that does.
 */
class OnePopupFrameTest {
    /** The project's folder, from the app's (a unit test's working folder). */
    private val project = File("../..")

    private val mainKotlin: List<File> by lazy {
        listOf("shared", "families", "apps").flatMap { File(project, it).listFiles().orEmpty().sorted() }
            .map { module -> File(module, "src/main") }
            .flatMap { it.walk().filter { file -> file.extension == "kt" }.sorted().toList() }
    }

    @Test
    fun theModulesKotlinIsRead() {
        assertTrue("no Kotlin read under ${project.absolutePath}", mainKotlin.any { it.name == FRAME })
    }

    @Test
    fun onlyThePopupFrameOpensAWindow() {
        val found = mainKotlin.filter { it.name != FRAME }.flatMap { file ->
            val path = file.relativeTo(project).invariantSeparatorsPath
            file.readLines().withIndex()
                .filter { WINDOW.containsMatchIn(it.value) }
                .map { "$path:${it.index + 1}: ${it.value.trim()}" }
        }
        assertEquals("Popups not built on PopupFrame", emptyList<String>(), found)
    }

    private companion object {
        const val FRAME = "PopupFrame.kt"

        /** Compose's own popup windows. */
        val WINDOW = Regex("""^import androidx\.compose\.(?:ui\.window\.Dialog|material3\.(?:Basic)?AlertDialog)\b""")
    }
}
