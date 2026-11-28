package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The mistakes that broke a controller's navigation once each, caught as the
 * code is written rather than on the phone (CONTROLLER_NAVIGATION_GUIDE.md,
 * sections 3 and 9). Reads every module's main Kotlin, comments left out
 * ([KotlinCode]). A file in an allowed list says why it may.
 */
class ControllerGuardsTest {
    /** The project's folder, from the app's (a unit test's working folder). */
    private val project = File("../..")

    /** Each main Kotlin file, by its path in the project, and its code's lines. */
    private val code: Map<String, List<String>> by lazy {
        listOf("shared", "families", "apps").flatMap { File(project, it).listFiles().orEmpty().sorted() }
            .map { module -> File(module, "src/main") }
            .flatMap { it.walk().filter { file -> file.extension == "kt" }.sorted().toList() }
            .associate { it.relativeTo(project).invariantSeparatorsPath to KotlinCode.codeOf(it.readText()).lines() }
    }

    /** The lines of every file but [allowed] (by the end of its path, with why) where [rule] holds, as "path:line: code". */
    private fun found(allowed: Map<String, String>, rule: (lines: List<String>, i: Int) -> Boolean): List<String> =
        code.filterKeys { path -> allowed.keys.none { path.endsWith(it) } }.flatMap { (path, lines) ->
            lines.indices.filter { rule(lines, it) }.map { "$path:${it + 1}: ${lines[it].trim()}" }
        }

    @Test
    fun theModulesKotlinIsRead() {
        assertTrue("no Kotlin read under ${project.absolutePath}", code.keys.any { it.endsWith("FocusLandings.kt") })
    }

    /**
     * A tappable thing is `phosphorClickable` (it draws the focus frame and
     * joins its ButtonRow), and taps on a panel's empty space are
     * `onTapOnEmptySpot` / `blockTouchesBehind`: a plain `clickable` draws no
     * frame (the focus "vanishes"), and one covering the screen is an
     * invisible button the d-pad lands on, every real button out of reach.
     */
    @Test
    fun everyTappableThingIsOneAControllerCanSee() {
        val found = found(TAPPABLE_ALLOWED) { lines, i -> PLAIN_CLICKABLE.containsMatchIn(lines[i]) }
        assertEquals("Plain clickables: use phosphorClickable or onTapOnEmptySpot", emptyList<String>(), found)
    }

    /**
     * Every text field is in a `TypingBox`: a bare one pops the keyboard up
     * when the d-pad passes over it, keeps ▲ ▼ for its cursor, and its Done
     * clears the focus onto the screen's first item.
     */
    @Test
    fun everyTextFieldIsInATypingBox() {
        val found = found(TEXT_FIELD_ALLOWED) { lines, i ->
            TEXT_FIELD.containsMatchIn(lines[i]) &&
                (maxOf(0, i - TYPING_BOX_REACH)..i).none { lines[it].contains("TypingBox(") }
        }
        assertEquals("Text fields outside a TypingBox", emptyList<String>(), found)
    }

    /**
     * A screen never waits for frames and then moves the focus itself: that
     * guesses at timing. A landing is asked of `FocusLandings`, the one place
     * that waits, by the order of Compose's frame.
     */
    @Test
    fun noScreenWaitsForAFrameToMoveTheFocus() {
        val found = found(FRAME_WAIT_ALLOWED) { lines, i ->
            FRAME_WAIT.containsMatchIn(lines[i]) &&
                (i..minOf(lines.lastIndex, i + FOCUS_REACH)).any { FOCUS_MOVE.containsMatchIn(lines[it]) }
        }
        assertEquals("Focus moved after a frame wait: ask FocusLandings.land { }", emptyList<String>(), found)
    }

    /**
     * Buttons side by side are a `ButtonRow`, whose buttons join it by
     * themselves; a FocusRow put together by hand, item by item, can forget
     * one. Only where the row itself is a button too (a drive's row and its
     * 🔒 ⏏) is it put together so.
     */
    @Test
    fun buttonRowsArentPutTogetherByHand() {
        val found = found(HAND_ROW_ALLOWED) { lines, i -> lines[i].contains(".focusRow(") || lines[i].contains(".rowItem(") }
        assertEquals("FocusRows by hand: use ButtonRow", emptyList<String>(), found)
    }

    /**
     * Every drop-down menu is `MenuPopup`: a menu is a window of its own,
     * whose keys the activity never sees, so it has to hand START and SELECT
     * on, or Android turns a lone START into a press on what's framed.
     */
    @Test
    fun everyMenuPassesTheControllersKeysOn() {
        val found = found(MENU_ALLOWED) { lines, i -> RAW_MENU.containsMatchIn(lines[i]) }
        assertEquals("Drop-down menus not built on MenuPopup", emptyList<String>(), found)
    }

    private companion object {
        val RAW_MENU = Regex("""\bDropdownMenu\s*\(""")
        val MENU_ALLOWED = mapOf("design/components/MenuPopup.kt" to "MenuPopup itself")

        val PLAIN_CLICKABLE = Regex("""\.(clickable|combinedClickable|selectable|toggleable)\s*[({]""")
        val TEXT_FIELD = Regex("""\b(BasicTextField|TextField|OutlinedTextField)\(""")
        val FRAME_WAIT = Regex("""withFrameNanos\s*\{""")
        val FOCUS_MOVE = Regex("""requestFocus\(|focusFirst\(|\.focus\(|restore\(""")

        /** How far above a text field its TypingBox may open (its own modifier, a padding Box and a placeholder between). */
        const val TYPING_BOX_REACH = 12

        /** How far below a frame wait a focus move counts as following it. */
        const val FOCUS_REACH = 4

        val TAPPABLE_ALLOWED = mapOf(
            "design/theme/PocketTheme.kt" to "phosphorClickable itself",
            "design/components/ToolbarComponents.kt" to "the bar's buttons draw focusFrame themselves",
            "controls/ControllerButtonsView.kt" to "the game's own touch controls: a controller never moves over them",
            "controls/CustomInputCanvas.kt" to "the touch layout's canvas: placed by finger only",
            "words/WordsBar.kt" to "WORDS' bar, the game's touch input",
            "controls/CustomInputInspector.kt" to "the touch layout editor's inspector: placed by finger only"
        )

        val TEXT_FIELD_ALLOWED = mapOf(
            "controls/KeyLabelDialog.kt" to "the touch layout editor's key label: placed by finger only"
        )

        val FRAME_WAIT_ALLOWED = mapOf(
            "design/components/FocusLandings.kt" to "the one place that waits, by the order of Compose's frame",
            "controls/KeyLabelDialog.kt" to "the touch layout editor's key label: placed by finger only"
        )

        val HAND_ROW_ALLOWED = mapOf(
            "design/components/FocusRow.kt" to "FocusRow itself",
            "design/components/ButtonRow.kt" to "ButtonRow itself",
            "library/DrivePanel.kt" to "a drive's row is a button, its 🔒 ⏏ beside it",
            "ui/ContinuePanel.kt" to "CONTINUE is a button, its ✕ inside it",
            "roms/RomSetupUi.kt" to "a ROM's row is a stop to read, its GET beside it"
        )
    }
}
