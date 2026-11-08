package com.pocket6502.check

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import com.pocket6502.core.AppleSaves
import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleSlots
import com.pocket6502.core.EmulatorUiState
import com.pocket6502.core.GameBoot
import com.pocket6502.core.IigsRom
import com.pocket6502.core.InputSelection
import com.pocket6502.core.MachineSpeeds
import com.pocket6502.core.SessionOnStart
import com.pocket6502.core.VideoMode
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.GameBookmarkManager
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import java.io.File
import java.util.regex.Pattern

/**
 * The app as the user drives it, on the phone (see tools/check.bat): taps
 * the real buttons ([TourDriver]) and checks what the machine does by what
 * BASIC prints. Every test starts the app afresh on [PromptDisk], so none
 * needs a game from the library ([LibraryCheck] does).
 *
 * It changes settings and adds save states; check.bat backs up the app's
 * data first and puts it back after. A failed test leaves FAILED-<test>.jpg
 * and .xml (the screen and what could be found on it) in [CHECK_DIR], and
 * some leave a DIAG-<what>.jpg from the moment it went wrong.
 */
@RunWith(AndroidJUnit4::class)
class AppCheck {

    @get:Rule
    val app = AppRule()

    @Test
    fun iieBootsFromResetAndTakesTheFullKeyboard() = with(app.tour) {
        CheckRoms.assume(AppleModel.IIE_ENHANCED)
        launch {
            appleModelId = AppleModel.IIE_ENHANCED.nativeId
            inputSelection = InputSelection.FIRST_LAUNCH.chooseFull()
        }
        bootPromptDisk()
        "PRINT66".forEach { tap(it.toString(), settleMs = KEY_MS) }
        tap("RET")
        waitForAppleLine("66", ANSWER_MS)
    }

    @Test
    fun hardwareKeyboardReachesTheMachine() = with(app.tour) {
        startIIe()
        typeOnHardwareKeyboard("PRINT 66")
        waitForAppleLine("66", ANSWER_MS)
    }

    @Test
    fun pasteFromTheClipboard() = with(app.tour) {
        startIIe()
        setClipboard("PRINT 7*11\n")
        tap("INPUT")
        // Below HAPTICS: off the bottom of a short screen.
        scrollToAndTap("PASTE", inList = "SPLIT")
        tapButton("PASTE")
        waitForAppleLine("77", ANSWER_MS)
    }

    @Test
    fun sysSpeedAndViewVideoChangeTheMachine() = with(app.tour) {
        startIIe()
        val model = AppleModel.IIE_ENHANCED
        val fastest = state().speedPresets.max()
        systemMenu("SPEED")
        tap(model.speeds.label(fastest))
        waitForState("speed ${model.speeds.label(fastest)}") { it.speedPercent == fastest }
        back()
        systemMenu("SPEED")
        tap(model.speeds.label(MachineSpeeds.STOCK_PERCENT))
        waitForState("stock speed") { it.speedPercent == MachineSpeeds.STOCK_PERCENT }
        back()

        tap("VIEW")
        tap("VIDEO")
        tap(VideoMode.MON.label)
        waitForState("video ${VideoMode.MON.label}") { it.videoMode == VideoMode.MON }
        typeOnHardwareKeyboard("PRINT 88")
        waitForAppleLine("88", ANSWER_MS)
    }

    /**
     * WRITE PROTECT reaches the drive pill. Set as the D1 menu does: that menu
     * only opens for a disk from the disk folder, and [PromptDisk] isn't one
     * (tapping D1 opens the library instead).
     */
    @Test
    fun writeProtectShowsOnTheDrivePill() = with(app.tour) {
        startIIe()
        onEmulator { it.setWriteProtect(AppleSlots.D1.id, true) }
        waitForState("D1 protected") { it.diskActivity.isProtected(AppleSlots.D1.id) }
        onEmulator { it.setWriteProtect(AppleSlots.D1.id, false) }
        waitForState("D1 unprotected") { !it.diskActivity.isProtected(AppleSlots.D1.id) }
    }

    /**
     * A menu row's first tap straight after typing on a hardware keyboard.
     * Android leaves touch mode on a key press; the IIgs BORDER check's tap
     * after typing did nothing on the phone (2026-11-07). Here on the IIe,
     * with a row that opens a page, to tell the two apart.
     */
    @Test
    fun aMenuTapWorksRightAfterHardwareKeys() = with(app.tour) {
        startIIe()
        typeOnHardwareKeyboard("PRINT 11")
        waitForAppleLine("11", ANSWER_MS)
        tap("VIEW")
        tap("VIDEO")
        if (!has("<  VIEW")) {
            shot("DIAG-video-first-tap", settleMs = 0)
            throw TourError("VIDEO's first tap after hardware keys did nothing (on screen: ${textsOnScreen()})")
        }
        tap(VideoMode.MON.label)
        waitForState("video ${VideoMode.MON.label}") { it.videoMode == VideoMode.MON }
    }

    @Test
    fun saveStateLoadsBackWhatWasOnScreen() = with(app.tour) {
        startIIe()
        typeOnHardwareKeyboard("PRINT 99")
        waitForAppleLine("99", ANSWER_MS)
        tap("GAME")
        tap("★ SAVE")
        settle(SAVE_MS)
        typeOnHardwareKeyboard("HOME")
        waitForAppleScreen("cleared screen", ANSWER_MS) { lines -> lines.none { it.trim() == "99" } }
        tap("GAME")
        tap("▶ LOAD")
        val card = find(By.text(Pattern.compile(".*${PromptDisk.FILE_STEM}.*", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)))
            ?: throw TourError("no save of ${PromptDisk.FILE_STEM} in SAVE STATES (on screen: ${textsOnScreen()})")
        card.click()
        settle()
        tap("RESUME")
        waitForAppleLine("99", ANSWER_MS)
    }

    @Test
    fun modelSwitchesToTheIIgsAndBack() = with(app.tour) {
        CheckRoms.assume(AppleModel.IIGS)
        startIIe()
        for (model in listOf(AppleModel.IIGS, AppleModel.IIE_ENHANCED)) {
            systemMenu("MODEL")
            tap(model.label)
            waitForState("${model.label} running", BOOT_MS) { it.appleModel == model && it.emuRunning }
            waitForAppleLine("]", BOOT_MS)
            val answer = if (model == AppleModel.IIGS) "55" else "44"
            typeOnHardwareKeyboard("PRINT $answer")
            waitForAppleLine(answer, ANSWER_MS)
            if (model.hasBorder) {
                tap("VIEW")
                toggleBorder(shown = false)
                toggleBorder(shown = true)
                back()
            }
        }
    }

    /** SYS → ROMS lists every ROM in its section with what it's for, as 0.9.0 did. */
    @Test
    fun romScreenListsEveryRomWithWhatItsFor() = with(app.tour) {
        startIIe()
        systemMenu("ROMS")
        val list = listHolding(ROM_SCREEN.first().first)
        for ((section, roms) in ROM_SCREEN) {
            scrollTo(section, list) ?: throw TourError("no section $section (on screen: ${textsOnScreen()})")
            for ((name, detail) in roms) {
                // Its name with its line under it: a row at the screen's edge may show only the name.
                scrollTo(By.hasChild(By.text(name)).hasChild(By.text(detail)), list)
                    ?: throw TourError("no $name saying \"$detail\" under $section (on screen: ${textsOnScreen()})")
            }
        }
    }

    /**
     * A game card's ROM 01 reaches the IIgs: a save made on it records ROM
     * 01, though AUTO would start ROM 03.
     */
    @Test
    fun aGameCardsRomChoiceReachesTheIigs() = with(app.tour) {
        CheckRoms.assumeEveryChoice(AppleModel.IIGS)
        startIIe()
        val disk = promptDisk()
        onEmulator { it.bootDisk(GameBoot(
            uri = Uri.fromFile(disk).toString(), name = disk.name, folderPath = disk.parentFile!!.name,
            hardDisk = false, keepDrives = emptySet(), title = PromptDisk.FILE_STEM, gameDisks = setOf(disk.name),
            group = AppleModel.IIGS_GROUP, romChoice = IigsRom.ROM_01
        )) }
        waitForState("the IIgs running", BOOT_MS) { it.appleModel == AppleModel.IIGS && it.emuRunning }
        waitForAppleLine(PromptDisk.PROMPT, BOOT_MS)
        val save = saveState()
        if (save.iigsRom != IigsRom.ROM_01.label) throw TourError("the save is on IIgs ROM ${save.iigsRom}, not ${IigsRom.ROM_01.label}")
    }

    /** A save made by 0.9.0 (its drives in the fields it had) loads from ▶ LOAD, each disk back in its drive. */
    @Test
    fun aSaveFrom090LoadsIntoItsDrives() = with(app.tour) {
        startOnTwoDisks()
        val save = saveState()
        close()
        Saved090.rewriteSaves(context, setOf(save.id))
        launch()
        tap("GAME")
        tap("▶ LOAD")
        // Its card names both drives' disks; the last session's (AUTOSAVE SESSION) can too.
        find(By.text(SECOND_DISK)) ?: throw TourError("no save with $SECOND_DISK in ▶ LOAD (on screen: ${textsOnScreen()})")
        val card = findAllNow(By.clickable(true).hasDescendant(By.text(SECOND_DISK)).hasDescendant(By.text(PromptDisk.FILE_NAME)))
            .firstOrNull { !it.hasObject(By.text(AUTOSAVE_SESSION)) }
            ?: throw TourError("the save doesn't name $SECOND_DISK and ${PromptDisk.FILE_NAME} (on screen: ${textsOnScreen()})")
        card.click()
        settle()
        tap("RESUME")
        waitForAppleLine("99", ANSWER_MS)
        waitForBothDisks()
    }

    /** A last session left by 0.9.0 is offered by CONTINUE with its drives' disks, and goes on with them. */
    @Test
    fun aSessionFrom090ContinuesIntoItsDrives() = with(app.tour) {
        startOnTwoDisks()
        leaveKeepingSession()
        close()
        val session = GameBookmarkManager(context, AppleSaves.codec).getSession() ?: throw TourError("no last session")
        Saved090.rewriteSaves(context, setOf(session.id))
        launch { sessionOnStart = SessionOnStart.CONTINUE }
        waitFor("▶ CONTINUE")
        if (!has(SECOND_DISK)) throw TourError("CONTINUE doesn't name D2's $SECOND_DISK (on screen: ${textsOnScreen()})")
        tap("▶ CONTINUE")
        waitForAppleLine("99", ANSWER_MS)
        waitForBothDisks()
    }

    // --- Steps ---

    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** The IIe Enhanced at BASIC's prompt, on the split keyboard. */
    private fun TourDriver.startIIe() {
        CheckRoms.assume(AppleModel.IIE_ENHANCED)
        launch { appleModelId = AppleModel.IIE_ENHANCED.nativeId }
        bootPromptDisk()
    }

    /** [startIIe], with a copy of [PromptDisk] in D2 and 99 printed: a screen and drives to get back. */
    private fun TourDriver.startOnTwoDisks() {
        startIIe()
        val second = PromptDisk.write(checkDisk(SECOND_DISK))
        onEmulator { it.loadDiskFromUri(Uri.fromFile(second), second.name, AppleSlots.D2.id) }
        waitForState("${second.name} in D2") { it.diskIn(AppleSlots.D2.id) != null }
        typeOnHardwareKeyboard("PRINT 99")
        waitForAppleLine("99", ANSWER_MS)
    }

    /** [startOnTwoDisks]' disks back in their drives. */
    private fun TourDriver.waitForBothDisks() =
        waitForState("${PromptDisk.FILE_NAME} in D1 and $SECOND_DISK in D2") {
            it.diskIn(AppleSlots.D1.id) == PromptDisk.FILE_NAME && it.diskIn(AppleSlots.D2.id) == SECOND_DISK
        }

    /** GAME → ★ SAVE: the save it made. */
    private fun TourDriver.saveState(): GameBookmark {
        val before = saves().mapTo(HashSet()) { it.id }
        tap("GAME")
        tap("★ SAVE")
        settle(SAVE_MS)
        return saves().singleOrNull { it.id !in before } ?: throw TourError("★ SAVE made no save")
    }

    /** [PromptDisk] as a file on the phone. */
    private fun promptDisk(): File = PromptDisk.write(checkDisk(PromptDisk.FILE_NAME))

    /** Where the check's own disk [name] goes on the phone. */
    private fun checkDisk(name: String): File = File(File(context.cacheDir, "check").apply { mkdirs() }, name)

    /** The saves in ▶ LOAD, as the app keeps them. */
    private fun saves(): List<GameBookmark> = GameBookmarkManager(context, AppleSaves.codec).getAll()

    /** [PromptDisk] into D1 as a file picked from the phone, then SYS → RESET: BASIC's prompt. */
    private fun TourDriver.bootPromptDisk() {
        val disk = promptDisk()
        onEmulator { it.loadDiskFromUri(Uri.fromFile(disk), disk.name, AppleSlots.D1.id) }
        waitForState("${disk.name} in D1") { it.diskIn(AppleSlots.D1.id) != null }
        systemMenu("RESET")
        waitForAppleLine(PromptDisk.PROMPT, BOOT_MS)
    }

    /** SYS, back on its first page if it opened on another, then [row]. */
    private fun TourDriver.systemMenu(row: String) {
        tap("SYS")
        if (has("<  SYSTEM")) tap("<  SYSTEM")
        tap(row)
    }

    /**
     * VIEW → BORDER (the menu open) until it's [shown]. A first tap that does
     * nothing is reported with whether a second one worked, and the screen
     * right after it (DIAG-border-first-tap): the 2026-11-07 run's didn't.
     */
    private fun TourDriver.toggleBorder(shown: Boolean) {
        val what = if (shown) "border shown" else "border hidden"
        if (state().showBorder == shown) throw TourError("BORDER was already ${if (shown) "SHOW" else "HIDE"} before the tap")
        tap("BORDER", settleMs = 0)
        if (stateBecomes(STATE_MS) { it.showBorder == shown }) return
        shot("DIAG-border-first-tap", settleMs = 0)
        tap("BORDER", settleMs = 0)
        val second = stateBecomes(STATE_MS) { it.showBorder == shown }
        throw TourError("BORDER's first tap did nothing ($what wanted); a second tap ${if (second) "worked" else "did nothing too"}")
    }

    private fun TourDriver.state(): EmulatorUiState = onEmulator { it.state.value }

    /** Whether the screen state satisfies [ready] within [timeoutMs]. */
    private fun TourDriver.stateBecomes(timeoutMs: Long, ready: (EmulatorUiState) -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (ready(state())) return true
            settle(POLL_MS)
        }
        return false
    }

    private fun TourDriver.waitForState(what: String, timeoutMs: Long = STATE_MS, ready: (EmulatorUiState) -> Boolean) {
        if (!stateBecomes(timeoutMs, ready)) throw TourError("not $what within ${timeoutMs / 1000} s (on screen: ${textsOnScreen()})")
    }

    private fun setClipboard(text: String) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("check", text))
        }
    }

    /** Starts each test's [TourDriver]; on a failure saves the screen before the app closes. */
    class AppRule : TestWatcher() {
        lateinit var tour: TourDriver
            private set

        override fun starting(description: Description) {
            val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), CHECK_DIR)
            tour = TourDriver(dir.apply { mkdirs() })
        }

        override fun failed(e: Throwable, description: Description) {
            val name = "FAILED-${description.methodName}"
            runCatching { tour.shot(name, settleMs = 0) }
            runCatching { tour.dumpScreen(name) }
        }

        override fun finished(description: Description) = tour.close()
    }

    private companion object {
        /** Under the app's external files: check.bat takes it off the phone. */
        const val CHECK_DIR = "check"
        const val BOOT_MS = 45_000L
        const val ANSWER_MS = 10_000L
        const val STATE_MS = 8_000L
        const val POLL_MS = 250L
        const val KEY_MS = 300L
        const val SAVE_MS = 3_000L
        /** A second check disk, for D2. */
        const val SECOND_DISK = "${PromptDisk.FILE_STEM}-d2.dsk"
        /** ▶ LOAD's line over the last session. */
        const val AUTOSAVE_SESSION = "AUTOSAVE SESSION"

        /** SYS → ROMS in 0.9.0: each section's ROMs, in order, with the line under each name. */
        val ROM_SCREEN = listOf(
            "MACHINE ROMS" to listOf(
                "Apple2.rom" to "12288 bytes · APPLE II",
                "Apple2_Plus.rom" to "12288 bytes · APPLE II PLUS",
                "Apple2e.rom" to "16384 bytes · IIe ORIGINAL",
                "Apple2e_Enhanced.rom" to "16384 bytes · IIe ENHANCED",
                "AppleIIgs_ROM03.rom" to "262144 bytes · APPLE IIgs · ROM 03",
                "AppleIIgs_ROM01.rom" to "131072 bytes · APPLE IIgs · ROM 01"
            ),
            "CHARACTER ROMS" to listOf(
                "Apple2_Video.rom" to "2048 bytes · APPLE II / II PLUS",
                "Apple2e_Enhanced_Video.rom" to "4096 bytes · IIe ORIGINAL / IIe ENHANCED"
            ),
            "CONTROLLER FIRMWARE" to listOf(
                "DISK2.rom" to "256 bytes · II AND IIe · FLOPPY",
                "DISK2-13sector.rom" to "256 bytes · II AND IIe · FLOPPY",
                "HDC-SmartPort.bin" to "256 bytes · II AND IIe · HARD DISK"
            )
        )
    }
}
