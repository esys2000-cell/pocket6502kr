package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The files going to the shared modules name no machine
 * (SHARED_MODULES_DESIGN.md section 5): every main file is shared unless
 * it's in [APPLE] (going to `:families:apple`) or [APP] (Pocket6502's
 * own). Stage B moves the files; until then, these lists say who owns them.
 *
 * Only code and its texts are read: a comment may give a machine as an
 * example. The flavours' folders (`src/asimov`, `src/offline`) are Apple's
 * or the app's, so only `src/main` is read.
 */
class NoMachineNamesTest {
    private val root = File("src/main/java/com/pocket6502")

    @Test
    fun noSharedFileNamesAMachine() {
        assertTrue("no sources at ${root.absolutePath}", root.isDirectory)
        val owned = (APPLE + APP).toSet()
        val found = root.walk().filter { it.extension == "kt" }
            .map { it.relativeTo(root).invariantSeparatorsPath to it }
            .filter { (path, _) -> path !in owned }
            .flatMap { (path, file) ->
                codeOf(file.readText()).lines().withIndex()
                    .filter { MACHINE.containsMatchIn(it.value) }
                    .map { "$path:${it.index + 1}: ${it.value.trim()}" }
            }
            .sorted().toList()
        assertEquals("Shared files that name a machine", emptyList<String>(), found)
    }

    @Test
    fun everyFileTheListsNameIsThere() {
        val gone = (APPLE + APP).filterNot { File(root, it).isFile }
        assertEquals("Files on the lists that aren't there (moved or renamed?)", emptyList<String>(), gone)
    }

    @Test
    fun aCommentIsNotCodeButAStringIs() {
        val code = codeOf(
            """
            val types = "*/*" // the Apple's own
            /* an Apple /* nested */ example */ val url = "https://apple${'$'}{ "/" + x }" // IIgs
            val raw = ${"\"\"\""}a "Kegs" ${'$'}{ "}" } b${"\"\"\""}; val c = '"'; val q = '\'' // ProDOS
            """.trimIndent()
        )
        assertEquals(
            listOf(
                "val types = \"*/*\"",
                "val url = \"https://apple\${ \"/\" + x }\"",
                "val raw = \"\"\"a \"Kegs\" \${ \"}\" } b\"\"\"; val c = '\"'; val q = '\\''"
            ),
            code.lines().map { it.trim() }
        )
    }

    private companion object {
        val MACHINE = Regex(
            """apple|iigs|kegs|prodos|mockingboard|commodore|c64|amiga|kickstart|\b(?:iie|vice|uae)\b|dos 3\.3""",
            RegexOption.IGNORE_CASE
        )

        /** The Apple family's files, from `src/main/java/com/pocket6502`. */
        val APPLE = listOf(
            "AppleFamily.kt", "AppleHints.kt", "AppleWordLists.kt",
            "core/AppSystemDiskStore.kt", "core/AppleDiskNaming.kt", "core/AppleEngines.kt",
            "core/AppleLibrary.kt", "core/AppleModel.kt", "core/AppleProgramStartStep.kt",
            "core/AppleRoms.kt", "core/AppleSaves.kt", "core/AppleSlots.kt", "core/AppleSpeeds.kt",
            "core/AppleStart.kt", "core/AppleTextScreen.kt", "core/AppleWinBridge.kt", "core/AutoStart.kt",
            "core/DiskDirectory.kt", "core/DiskImageDecoder.kt", "core/IigsDisk.kt", "core/IigsRom.kt",
            "core/IigsSystemDisk.kt", "core/IigsSystemDiskStarter.kt", "core/IigsSystemDiskStep.kt",
            "core/KegsBridge.kt", "core/KegsWriteProtect.kt", "core/ProdosImage.kt", "core/SystemDiskScreen.kt",
            "disk/DiskSetMatcher.kt", "disk/ProdosVolume.kt", "disk/TwoImgHeader.kt", "disk/library/DiskNames.kt",
            "input/AppleKeyboardFamily.kt", "input/AppleKeys.kt", "input/ApplePhysicalKeys.kt",
            "ui/AppleScreens.kt"
        )

        /** Pocket6502's own files: its Application, its hint catalogue and its settings' history. */
        val APP = listOf(
            "Pocket6502Application.kt", "Pocket6502Hints.kt", "core/settings/SettingsMigrationSteps.kt"
        )

        /**
         * [source] with its comments blanked out, lines kept where they were.
         * Strings, string templates and characters are code: a comment's
         * opening mark inside one doesn't start a comment.
         */
        fun codeOf(source: String): String {
            val out = StringBuilder(source.length)
            // What's open at this point: a string, a raw string, or code (a template's, if inside a string).
            val open = ArrayDeque<Open>().apply { addLast(Open.Code(template = false)) }
            var i = 0
            fun keep(n: Int) { out.append(source, i, i + n); i += n }
            fun blankTo(end: Int) {
                while (i < end) out.append(if (source[i++] == '\n') '\n' else ' ')
            }
            while (i < source.length) {
                when (val now = open.last()) {
                    is Open.Code -> when {
                        source.startsWith("//", i) -> blankTo(source.indexOf('\n', i).takeIf { it >= 0 } ?: source.length)
                        source.startsWith("/*", i) -> blankTo(blockCommentEnd(source, i))
                        source.startsWith("\"\"\"", i) -> { keep(3); open.addLast(Open.Raw) }
                        source[i] == '"' -> { keep(1); open.addLast(Open.Str) }
                        source[i] == '\'' -> keep(charLiteralLength(source, i))
                        source[i] == '{' -> { now.braces++; keep(1) }
                        source[i] == '}' && now.braces == 0 && now.template -> { open.removeLast(); keep(1) }
                        source[i] == '}' -> { now.braces--; keep(1) }
                        else -> keep(1)
                    }
                    Open.Str -> when {
                        source[i] == '\\' -> keep(minOf(2, source.length - i))
                        source.startsWith("\${", i) -> { keep(2); open.addLast(Open.Code(template = true)) }
                        source[i] == '"' -> { keep(1); open.removeLast() }
                        else -> keep(1)
                    }
                    Open.Raw -> when {
                        source.startsWith("\${", i) -> { keep(2); open.addLast(Open.Code(template = true)) }
                        source.startsWith("\"\"\"", i) -> { keep(3); open.removeLast() }
                        else -> keep(1)
                    }
                }
            }
            return out.toString()
        }

        /** Where the block comment at [start] ends (Kotlin's nest). */
        private fun blockCommentEnd(source: String, start: Int): Int {
            var depth = 0
            var i = start
            while (i < source.length) {
                when {
                    source.startsWith("/*", i) -> { depth++; i += 2 }
                    source.startsWith("*/", i) -> { depth--; i += 2; if (depth == 0) return i }
                    else -> i++
                }
            }
            return source.length
        }

        /** The length of the character literal at [start]: `'a'`, `'\''`, `'\u0041'`. */
        private fun charLiteralLength(source: String, start: Int): Int {
            var i = start + 1
            i += if (i < source.length && source[i] == '\\') 2 else 1
            while (i < source.length && source[i] != '\'') i++
            return minOf(i + 1, source.length) - start
        }
    }

    private sealed interface Open {
        class Code(val template: Boolean) : Open { var braces = 0 }
        object Str : Open
        object Raw : Open
    }
}
