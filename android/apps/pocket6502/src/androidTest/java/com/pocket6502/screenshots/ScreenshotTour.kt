package com.pocket6502.screenshots

import android.content.Context
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleSpeeds
import com.pocket6502.apple.input.AppleKeyboardFamily
import com.pocket6502.apple.input.AppleText
import com.rainbowdev.pocket.controls.BuiltInProfiles
import com.rainbowdev.pocket.controls.CustomInputProfile
import com.rainbowdev.pocket.controls.CustomInputProfileStore
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.input.InputSelection
import com.rainbowdev.pocket.input.PasteText
import com.rainbowdev.pocket.saves.SessionOnStart
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Takes the help page's screenshots (docs/help.html) on a phone with the
 * games in its library. Run by tools/screenshots.bat, which backs up the
 * app's data first and restores it after: the tour changes settings,
 * profiles and the library as it goes.
 *
 * Each [Scene] starts the app afresh and saves one or more shots, named as
 * in docs/screenshots (the plain versions: callouts are added by hand).
 * A scene that fails is reported and the tour goes on. To take only some:
 * `-e shots 05,16` (name prefixes).
 *
 * Game titles are matched against the library's cards (contains, any case).
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTour {

    private class Scene(val shots: List<String>, val run: TourDriver.() -> Unit)

    private fun scene(vararg shots: String, run: TourDriver.() -> Unit) = Scene(shots.toList(), run)

    private val scenes = listOf(
        // Wavy Navy's title with The Bard's Tale profile on the strips, at 2X.
        scene("01-main-screen", "02-toolbar", "32-input-menu", "34-use-controller", "03-disk-browser") {
            launch {
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(AppleKeyboardFamily.APPLE_IIE, "game-bards-tale")
                machine.setSpeedPercent(AppleSpeeds.II, 200)
            }
            boot("Wavy Navy", waitMs = 12_000)
            shot("01-main-screen")
            shot("02-toolbar", crop = toolbarBounds())
            tap("INPUT")
            shot("32-input-menu")
            back()
            onEmulator { it.controllerPrompt.onFound(Int.MAX_VALUE, listOf("screenshot-tour"), inController = false) }
            waitFor("YES")
            shot("34-use-controller")
            tap("NO")
            openLibrary()
            // A long file name scrolls sideways 1.2 s after the list shows
            // (basicMarquee's delay): shoot before, with every name at its start.
            tap("☰ LIST", settleMs = 0)
            waitFor("▦ GRID")
            shot("03-disk-browser", settleMs = MARQUEE_SAFE_SETTLE_MS)
        },
        scene("04-split-mode") {
            launch()
            boot("Wavy Navy", waitMs = 12_000)
            shot("04-split-mode")
        },
        scene("05-full-keyboard") {
            launch {
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseFull()
                input.fullKeyboardOpacityPercent = 45
            }
            // DOS lists the disk and BRUNs TAIPAN first.
            boot("Taipan", waitMs = 25_000)
            tap("◑ 45%")
            shot("05-full-keyboard")
        },
        scene("10-nox-archaist") {
            launch {
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(AppleKeyboardFamily.APPLE_IIE, "game-nox-archaist")
            }
            resumeOrBoot("Nox Archaist", bootWaitMs = 25_000)
            shot("10-nox-archaist")
        },
        scene("12-shader-curved-ultima") {
            launch { view.videoShaderId = "curved_crt" }
            // Origin's logo, then the intro (still drawing at 45 s, 2026-11-02):
            // SPACE skips it to the title's menu.
            boot("Ultima V", waitMs = 45_000)
            pressSpace()
            settle(5_000)
            shot("12-shader-curved-ultima")
        },
        scene("13-shader-curved-boulder-dash") {
            launch { view.videoShaderId = "curved_crt" }
            resumeOrBoot("Boulder Dash", bootWaitMs = 15_000)
            shot("13-shader-curved-boulder-dash")
        },
        scene("18-quick-swap") {
            launch()
            boot("Wasteland", waitMs = 15_000)
            tap("D1")
            shot("18-quick-swap")
        },
        // OFFER ON START so the AUTOSAVE SESSION page shows it ACTIVE.
        scene("21-game-menu", "30-autosave-session", "08-save-states") {
            launch { session.mode = SessionOnStart.CONTINUE }
            // Its crack screen (text) waits for a key, but not straight away: RETURN until
            // it goes (2026-11-02 one RETURN at 8 s was missed). Then the title picture loads.
            boot("Bard's Tale III", waitMs = 2_000)
            waitForAppleText("Thief of Fate", timeoutMs = 30_000)
            pressReturnUntilGone("Thief of Fate", timeoutMs = 20_000)
            settle(17_000)
            tap("SAVES")
            shot("21-game-menu")
            tap("AUTOSAVE SESSION")
            shot("30-autosave-session")
            back()
            tap("SAVES")
            tap("▶ LOAD")
            shot("08-save-states")
        },
        // WORDS at BASIC's ] prompt: CATALOG typed and sent, then R U: the bar's words, then the
        // wheel's, then the book's word lists with DOS 3.3 switched on beside English.
        scene("37-words", "38-word-wheel", "39-word-lists") {
            launch { input.inputSelection = InputSelection.FIRST_LAUNCH.chooseWords() }
            boot("Apple DOS 3.3", waitMs = 15_000)
            "CATALOG".forEach { tap(it.toString(), settleMs = WORDS_KEY_MS) }
            tap("RETURN", settleMs = 3_000)
            tap("R", settleMs = WORDS_KEY_MS)
            tap("U")
            shot("37-words")
            tapDesc("Word wheel")
            shot("38-word-wheel")
            tapDesc("Word wheel")
            tapDesc("Word lists")
            tap("DOS 3.3")
            shot("39-word-lists")
        },
        scene("15-haptics") {
            launch {
                haptics.enabled = true
                haptics.strengthPercent = 23
                haptics.lengthMs = 21
            }
            // What the main thread does on each screen. The close from the HAPTICS
            // page (the next scene's launch, or the tour's end) is timed: it hung
            // on Compose BOM 2024.01.00 until the 30 s limit in TourDriver.close();
            // going back to ‹ INPUT first closed in 251 ms (2026-10-29).
            logMainThreadWork("start screen, no menu")
            tap("INPUT")
            logMainThreadWork("INPUT menu")
            tap("HAPTICS")
            shot("15-haptics")
            logMainThreadWork("HAPTICS page")
        },
        // BASIC's ] prompt: the Apple DOS 3.3 disk boots to it.
        scene("16-paste-preview", "17-paste-progress") {
            launch()
            boot("Apple DOS 3.3", waitMs = 15_000)
            onEmulator { it.pastePreview = SHORT_PROGRAM }
            waitFor("CANCEL")
            shot("16-paste-preview")
            tap("CANCEL")
            val paste = PasteText.prepare(LONG_PROGRAM, uppercase = false, AppleText)
            assertTrue("paste didn't start", onEmulator { it.startPaste(paste) })
            waitForPaste(PASTE_SHOT_FRACTION)
            shot("17-paste-progress")
            onEmulator { it.cancelPaste() }
        },
        scene("03-library-grid", "20-title-page", "23-move-to-title-button") {
            launch()
            ejectAll()
            openLibrary()
            shot("03-library-grid")
            openTitle("Ultima V")
            shot("20-title-page")
            shot("23-move-to-title-button")
        },
        // Moves boulderdash_1.dsk to Bandits and puts it back (the backup covers it too).
        scene("22-move-to-title", "24-moved-disk", "25-put-back") {
            launch()
            ejectAll()
            openTitle("Boulder Dash")
            tapMoveToTitleOf("boulderdash_1.dsk")
            shot("22-move-to-title")
            scrollToAndTap("Bandits", inList = "New title")
            tap("< ALL TITLES")
            openTitle("Bandits")
            shot("24-moved-disk")
            tapMoveToTitleOf("boulderdash_1.dsk")
            shot("25-put-back")
            tap("Put back")
        },
        // The 4am crack of A Question of Scruples isn't in the catalog: with its
        // saved pick forgotten (the backup puts it back), BOOT asks.
        scene("31-boot-asks") {
            forgetBootPicks()
            launch()
            openTitle("Scruples")
            tap("▶ BOOT")
            if (!bootAsks()) throw TourError("BOOT didn't ask which disk")
            shot("31-boot-asks")
            tap("CANCEL")
        },
        // The SYS menu over a game, then D1's WRITE PROTECT on: the silver drive light.
        scene("35-sys-menu", "36-write-protect") {
            launch()
            // Its loading screen goes blank at about 15 s: shoot while it's up.
            boot("Scruples", waitMs = 12_000)
            tap("SYS")
            shot("35-sys-menu")
            back()
            tap("D1")
            tap("WRITE PROTECT")
            // The menu stays open after the change.
            back()
            shot("36-write-protect", crop = toolbarBounds())
            // Off again: leaving saves the session, and with it WRITE PROTECT.
            tap("D1")
            tap("WRITE PROTECT")
            back()
        },
        // Autobahn's compilation, playing now.
        scene("26-compilation-page", "27-programs-on-disk", "29-link-file", "28-start-which-program") {
            launch()
            boot("Autobahn", waitMs = 10_000)
            openTitle("Autobahn")
            shot("26-compilation-page")
            tap("PROGRAMS ON DISK")
            waitFor("ON THE CARD")
            shot("27-programs-on-disk")
            val link = find(By.descContains("Tap to")) ?: throw TourError("no file icons")
            link.click()
            settle()
            shot("29-link-file")
            tap("CANCEL")
            tap("CANCEL")
            tap("▶ START A PROGRAM")
            shot("28-start-which-program")
            tap("CANCEL")
        },
        // Its own session: Autobahn, left with Home, so CONTINUE has it whatever ran before.
        scene("19-continue") {
            launch()
            boot("Autobahn", waitMs = 10_000)
            leaveKeepingSession()
            launch { session.mode = SessionOnStart.CONTINUE }
            waitFor("▶ CONTINUE")
            shot("19-continue")
        },
        scene("09-rom-setup") {
            launch()
            tap("SYS")
            tap("ROMS")
            shot("09-rom-setup")
        },
        // The tour's own profile, among MY PROFILES: not one of the phone's, which may have gone.
        scene("11-profiles", "06-custom-editor", "07-move-mode") {
            val (family, profile) = storeEditorProfile()
            try {
                launch { input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen() }
                tap("INPUT")
                tap("PROFILES")
                tap(EDITOR_PROFILE)
                shot("11-profiles")
                tap("EDIT")
                waitFor("SAVE")
                shot("06-custom-editor")
                scrollToAndTap("RIGHT →", inList = "ADD")
                tap("MOVE")
                shot("07-move-mode")
            } finally {
                close()
                CustomInputProfileStore.delete(context, family, profile.id)
            }
        },
        // A copy of Nox Archaist (never saved): its D-pad's ⚙.
        scene("14-dpad-settings") {
            launch {
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(AppleKeyboardFamily.APPLE_IIE, "game-nox-archaist")
            }
            editActiveBuiltIn()
            tapDesc("D-pad settings")
            shot("14-dpad-settings")
        },
        // A copy of Gamepad (never saved) in the controller view, the L stick's settings open.
        scene("33-controller-editor") {
            launch {
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseController()
                controls.setActiveCustomProfileId(AppleKeyboardFamily.APPLE_IIE, "game-controller")
            }
            editActiveBuiltIn()
            tapDesc("L STICK settings")
            shot("33-controller-editor")
        },
        // The IIgs, from the IIgs subfolder of the disk folder. Arkanoid
        // with the built-in Mouse profile: a touchpad on the left strip, the button on
        // the right. Then DISK, whose drives have the GS/OS System disk row while the IIgs runs.
        // Started on the IIgs: booting it from a II or IIe changes the keyboard family,
        // which drops TOUCHSCREEN (that machine's profile isn't the IIgs's).
        scene("40-iigs-mouse-profile", "41-iigs-system-disk") {
            launch {
                machine.setModel(AppleModel.IIGS)
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(AppleKeyboardFamily.APPLE_IIGS, IIGS_MOUSE_PROFILE)
            }
            boot("Arkanoid", waitMs = IIGS_BOOT_MS, folder = IIGS_FOLDER)
            shot("40-iigs-mouse-profile")
            openLibrary()
            shot("41-iigs-system-disk")
        },
        // A IIgs game's page: its ROM row (AUTO, 03, 01). Alien Mind has all its disks here.
        scene("42-iigs-title-page") {
            launch()
            ejectAll()
            openTitle("Alien Mind", folder = IIGS_FOLDER)
            shot("42-iigs-title-page")
        },
        // The Full keyboard on the IIgs: CTL, RESET, OA and OPTION.
        scene("43-iigs-keyboard") {
            launch { input.inputSelection = InputSelection.FIRST_LAUNCH.chooseFull() }
            boot("Battle Chess", waitMs = IIGS_BOOT_MS, folder = IIGS_FOLDER)
            shot("43-iigs-keyboard")
        },
        // A copy of the Mouse profile (never saved): its touchpad's ⚙. PROFILES lists the
        // profiles of the model in use, so the IIgs is chosen first.
        scene("44-touchpad-settings") {
            launch {
                machine.setModel(AppleModel.IIGS)
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(AppleKeyboardFamily.APPLE_IIGS, IIGS_MOUSE_PROFILE)
            }
            editActiveBuiltIn()
            tapDesc("Touchpad settings")
            shot("44-touchpad-settings")
        }
    )

    /** PROFILES → EDIT on the active built-in profile → MAKE A COPY → OPEN EDITOR. */
    private fun TourDriver.editActiveBuiltIn() {
        tap("INPUT")
        tap("PROFILES")
        tap("EDIT")
        tap("MAKE A COPY")
        tap("OPEN EDITOR")
        waitFor("SAVE")
    }

    private fun TourDriver.waitForPaste(fraction: Double) {
        val deadline = System.currentTimeMillis() + PASTE_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            val paste = onEmulator { it.state.value.paste }
            if (paste != null && paste.typed >= paste.total * fraction) return
            settle(200)
        }
        throw TourError("the paste never got to ${(fraction * 100).toInt()}%")
    }

    @Test
    fun takeHelpScreenshots() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.getExternalFilesDir(null), "screenshots").apply {
            deleteRecursively()
            mkdirs()
        }
        val wanted = InstrumentationRegistry.getArguments().getString("shots")
            ?.split(",")?.map(String::trim)?.filter(String::isNotEmpty)
        val tour = TourDriver(dir)
        val report = mutableListOf<String>()
        for (scene in scenes) {
            if (wanted != null && scene.shots.none { shot -> wanted.any(shot::startsWith) }) continue
            val result = runCatching { tour.(scene.run)() }
            val missing = scene.shots.filterNot { File(dir, "$it.jpg").exists() }
            result.exceptionOrNull()?.let { error ->
                // What the screen showed when it went wrong, and what the tour could see of it.
                runCatching { tour.shot("FAILED-${scene.shots.first()}") }
                runCatching { tour.dumpScreen("FAILED-${scene.shots.first()}") }
                report += "FAILED ${missing.joinToString()}: ${error.message ?: error.javaClass.simpleName}"
                Log.e(TourDriver.TAG, "scene ${scene.shots.first()} failed", error)
            }
        }
        tour.close()
        val taken = dir.listFiles().orEmpty().map { it.name }.filterNot { it.startsWith("FAILED") }.sorted()
        File(dir, "report.txt").writeText(
            (listOf("${taken.size} screenshots:") + taken + listOf("") + report.ifEmpty { listOf("No failures.") })
                .joinToString("\n")
        )
        assertTrue(report.joinToString("\n"), report.isEmpty())
    }

    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** [EDITOR_PROFILE], a copy of the built-in [EDITOR_PROFILE_SOURCE], stored as the player's own. */
    private fun storeEditorProfile(): Pair<KeyboardLayout, CustomInputProfile> {
        val json = context.assets.open("${BuiltInProfiles.ASSET_DIRECTORY}/$EDITOR_PROFILE_SOURCE")
            .bufferedReader().use { it.readText() }
        val (family, builtIn) = BuiltInProfiles.parse(json, AppleModel.CATALOG.keyboards)
        val profile = builtIn.copy(id = EDITOR_PROFILE_ID, name = EDITOR_PROFILE)
        CustomInputProfileStore.save(context, family, profile).getOrThrow()
        return family to profile
    }

    private companion object {
        /** MY PROFILES entry for 06, 07 and 11. */
        const val EDITOR_PROFILE = "wasteland"
        /** Not a built-in's ID (those start with [BuiltInProfiles.ID_PREFIX]). */
        const val EDITOR_PROFILE_ID = "tour-wasteland"
        /** A IIe built-in of keys on both strips, as the help's editor shots show. */
        const val EDITOR_PROFILE_SOURCE = "ultima-iv.json"
        /** Pasting is quick at full speed: shoot early, or it's done before the screenshot. */
        const val PASTE_SHOT_FRACTION = 0.5
        const val PASTE_TIMEOUT_MS = 120_000L
        /** Long enough for the list to draw, short of the names' 1.2 s scroll delay. */
        const val MARQUEE_SAFE_SETTLE_MS = 300L
        /** Between WORDS keys: long enough for the bar to follow. */
        const val WORDS_KEY_MS = 300L
        /** The subfolder of the disk folder with the phone's IIgs disks. */
        const val IIGS_FOLDER = "IIgs"
        /** The built-in IIgs profile with a touchpad and a mouse button. */
        const val IIGS_MOUSE_PROFILE = "game-mouse-gs"
        /** A IIgs game from its 3.5" disk, at the stock 2.8 MHz. */
        const val IIGS_BOOT_MS = 40_000L

        /** Curly quotes, dashes and tabs on purpose: the preview counts what it changes. */
        val SHORT_PROGRAM = """
            10 REM “HELLO” DEMO — POCKET6502
            20 HOME
            30 PRINT “WHAT’S YOUR NAME?”;
            40 INPUT N$
            50 FOR I = 1 TO 10
            60 HTAB I * 2: PRINT “HELLO, ”;N$
            70${"\t"}NEXT I
            80${"\t"}PRINT
            90 PRINT “BYE!”
            100 END
        """.trimIndent()

        /** About 65 lines, so the bar has a while to show. */
        val LONG_PROGRAM = buildString {
            appendLine("10 REM --- POCKET6502 SAMPLER ---")
            appendLine("20 HOME : PRINT \"1) GREETING  2) TABLE  3) SQUARES\"")
            appendLine("30 INPUT \"CHOICE? \";C")
            appendLine("40 ON C GOSUB 1000,3000,4000")
            appendLine("50 GOTO 20")
            appendLine("1000 REM --- GREETING ---")
            appendLine("1010 HOME : INPUT \"WHAT'S YOUR NAME? \";N$")
            (1..8).forEach { appendLine("${1010 + it * 10} HTAB ${it * 2}: PRINT \"HELLO, \";N$;\"!\"") }
            appendLine("1100 GOSUB 5000 : RETURN")
            appendLine("2000 REM --- COUNTDOWN ---")
            appendLine("2010 FOR W = 10 TO 1 STEP -1")
            appendLine("2020 PRINT W;\"... \";")
            appendLine("2030 FOR D = 1 TO 200 : NEXT D")
            appendLine("2040 NEXT W")
            appendLine("2050 POKE -16368,0: TEXT : RETURN")
            appendLine("3000 REM --- MULTIPLICATION TABLE ---")
            appendLine("3010 HOME")
            appendLine("3020 INPUT \"WHICH TABLE (1-12)? \";M")
            appendLine("3030 IF M < 1 OR M > 12 THEN 3020")
            appendLine("3040 PRINT")
            appendLine("3050 FOR I = 1 TO 12")
            appendLine("3060 PRINT M;\" X \";I;\" = \";M * I")
            appendLine("3070 NEXT I")
            appendLine("3080 GOSUB 5000")
            appendLine("3090 RETURN")
            appendLine("4000 REM --- SQUARES AND CUBES ---")
            appendLine("4010 HOME : PRINT \"N\",\"N^2\",\"N^3\"")
            (1..12).forEach { appendLine("${4010 + it * 10} PRINT $it,${it * it},${it * it * it}") }
            appendLine("4140 GOSUB 5000 : RETURN")
            appendLine("5000 REM --- WAIT FOR A KEY ---")
            appendLine("5010 PRINT : PRINT \"PRESS ANY KEY\";")
            appendLine("5020 GET K$")
            appendLine("5030 RETURN")
            (1..10).forEach { appendLine("${6000 + it * 10} DATA ${(1..8).joinToString(",") { n -> (it * n).toString() }}") }
            appendLine("6200 REM --- END ---")
        }
    }
}
