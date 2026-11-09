package com.pocket6502.check

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleSaves
import com.pocket6502.core.AppleSlots
import com.pocket6502.core.AppleSoundCards
import com.pocket6502.core.IigsRom
import com.pocket6502.core.VideoMode
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.rainbowdev.pocket.core.MachineSpeeds
import com.rainbowdev.pocket.input.InputSelection
import com.rainbowdev.pocket.saves.GameBookmark
import com.rainbowdev.pocket.saves.GameBookmarkManager
import com.rainbowdev.pocket.saves.GameBoot
import com.rainbowdev.pocket.saves.SessionOnStart
import org.junit.Assume.assumeTrue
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
    fun iieBootsFromResetAndTakesTheFullKeyboard() = app.check {
        CheckRoms.assume(AppleModel.IIE_ENHANCED)
        launch {
            machine.setModel(AppleModel.IIE_ENHANCED)
            input.inputSelection = InputSelection.FIRST_LAUNCH.chooseFull()
        }
        bootPromptDisk()
        "PRINT66".forEach { tap(it.toString(), settleMs = KEY_MS) }
        tap("RET")
        waitForAppleLine("66", ANSWER_MS)
    }

    @Test
    fun hardwareKeyboardReachesTheMachine() = app.check {
        startIIe()
        typeOnHardwareKeyboard("PRINT 66")
        waitForAppleLine("66", ANSWER_MS)
    }

    @Test
    fun pasteFromTheClipboard() = app.check {
        startIIe()
        setClipboard("PRINT 7*11\n")
        tap("INPUT")
        // Below HAPTICS: off the bottom of a short screen.
        scrollToAndTap("PASTE", inList = "SPLIT")
        tapButton("PASTE")
        waitForAppleLine("77", ANSWER_MS)
    }

    @Test
    fun sysSpeedAndViewVideoChangeTheMachine() = app.check {
        startIIe()
        val model = AppleModel.IIE_ENHANCED
        val fastest = state().machine.speedPresets.max()
        systemMenu("SPEED")
        tap(model.speeds.label(fastest))
        waitForState("speed ${model.speeds.label(fastest)}") { it.machine.speedPercent == fastest }
        back()
        systemMenu("SPEED")
        tap(model.speeds.label(MachineSpeeds.STOCK_PERCENT))
        waitForState("stock speed") { it.machine.speedPercent == MachineSpeeds.STOCK_PERCENT }
        back()

        tap("VIEW")
        tap("VIDEO")
        tap(VideoMode.MON.label)
        waitForState("video ${VideoMode.MON.label}") { it.machine.videoMode == VideoMode.MON }
        typeOnHardwareKeyboard("PRINT 88")
        waitForAppleLine("88", ANSWER_MS)
    }

    /**
     * WRITE PROTECT reaches the drive pill. Set as the D1 menu does: that menu
     * only opens for a disk from the disk folder, and [PromptDisk] isn't one
     * (tapping D1 opens the library instead).
     */
    @Test
    fun writeProtectShowsOnTheDrivePill() = app.check {
        startIIe()
        onEmulator { it.setWriteProtect(AppleSlots.D1.id, true) }
        waitForState("D1 protected") { it.drives.diskActivity.isProtected(AppleSlots.D1.id) }
        onEmulator { it.setWriteProtect(AppleSlots.D1.id, false) }
        waitForState("D1 unprotected") { !it.drives.diskActivity.isProtected(AppleSlots.D1.id) }
    }

    /**
     * A menu row's first tap straight after typing on a hardware keyboard.
     * Android leaves touch mode on a key press; the IIgs BORDER check's tap
     * after typing did nothing on the phone (2026-11-07). Here on the IIe,
     * with a row that opens a page, to tell the two apart.
     */
    @Test
    fun aMenuTapWorksRightAfterHardwareKeys() = app.check {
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
        waitForState("video ${VideoMode.MON.label}") { it.machine.videoMode == VideoMode.MON }
    }

    @Test
    fun saveStateLoadsBackWhatWasOnScreen() = app.check {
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
        // The newest save of the disk: not AUTOSAVE SESSION, an earlier check's session of it at the top.
        val ofTheDisk = By.clickable(true)
            .hasDescendant(By.text(Pattern.compile(".*${PromptDisk.FILE_STEM}.*", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)))
        find(ofTheDisk) ?: throw TourError("no save of ${PromptDisk.FILE_STEM} in SAVE STATES (on screen: ${textsOnScreen()})")
        val card = findAllNow(ofTheDisk).filter { it.findObject(By.text(AUTOSAVE_SESSION)) == null }.minByOrNull { it.visibleBounds.top }
            ?: throw TourError("only AUTOSAVE SESSION saves ${PromptDisk.FILE_STEM} (on screen: ${textsOnScreen()})")
        card.click()
        settle()
        tap("RESUME")
        waitForAppleLine("99", ANSWER_MS)
    }

    @Test
    fun modelSwitchesToTheIIgsAndBack() = app.check {
        CheckRoms.assume(AppleModel.IIGS)
        startIIe()
        for (model in listOf(AppleModel.IIGS, AppleModel.IIE_ENHANCED)) {
            systemMenu("MODEL")
            tap(model.label)
            waitForState("${model.label} running", BOOT_MS) { it.machine.model == model && it.machine.emuRunning }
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
    fun romScreenListsEveryRomWithWhatItsFor() = app.check {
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
     * SYS → ROMS, a ROM folder picked: its ROMs are copied in. The picker is
     * the phone's own, so the check starts from what it returns: the phone's
     * ROM folder, which the app reads already, handed to the app as the
     * picker's answer is. One ROM the IIe needs is taken out first, so the
     * copy is seen; it's put back if the import doesn't.
     */
    @Test
    fun aRomFolderPickedCopiesItsRomsIn() = app.check {
        val model = AppleModel.IIE_ENHANCED
        CheckRoms.assume(model)
        val folder = settings.romFolder.romFolderUri
        assumeTrue("no ROM folder chosen on this phone", folder != null)
        val copy = File(CheckRoms.directory, CheckRoms.required(model).first().canonicalName)
        val kept = copy.readBytes()
        try {
            launch()
            copy.delete()
            systemMenu("ROMS")
            waitForModelRow(model, "MISSING")
            onEmulator { it.romFolderPicked(folder.toString()) }
            waitForModelRow(model, "READY")
            if (!copy.readBytes().contentEquals(kept)) throw TourError("the import didn't copy ${copy.name} back as it was")
            tap("CLOSE")
        } finally {
            if (!copy.exists()) copy.writeBytes(kept)
        }
    }

    /**
     * A game card's ROM 01 reaches the IIgs: a save made on it records ROM
     * 01, though AUTO would start ROM 03.
     */
    @Test
    fun aGameCardsRomChoiceReachesTheIigs() = app.check {
        CheckRoms.assumeEveryChoice(AppleModel.IIGS)
        startIIe()
        val disk = promptDisk()
        onEmulator { it.bootDisk(GameBoot(
            uri = Uri.fromFile(disk).toString(), name = disk.name, folderPath = disk.parentFile!!.name,
            hardDisk = false, keepDrives = emptySet(), title = PromptDisk.FILE_STEM, gameDisks = setOf(disk.name),
            group = AppleModel.IIGS_GROUP, romChoice = IigsRom.ROM_01
        )) }
        waitForState("the IIgs running", BOOT_MS) { it.machine.model == AppleModel.IIGS && it.machine.emuRunning }
        waitForAppleLine(PromptDisk.PROMPT, BOOT_MS)
        val save = saveState()
        if (save.romChoice != IigsRom.ROM_01.label) throw TourError("the save is on IIgs ROM ${save.romChoice}, not ${IigsRom.ROM_01.label}")
    }

    /** A save made by 0.9.0 (its drives in the fields it had) loads from ▶ LOAD, each disk back in its drive. */
    @Test
    fun aSaveFrom090LoadsIntoItsDrives() = app.check {
        startOnTwoDisks()
        val save = saveState()
        close()
        Saved090.rewriteSaves(checkContext, setOf(save.id))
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
    fun aSessionFrom090ContinuesIntoItsDrives() = app.check {
        startOnTwoDisks()
        leaveKeepingSession()
        close()
        val lastSession = GameBookmarkManager(checkContext, AppleSaves.codec).getSession() ?: throw TourError("no last session")
        Saved090.rewriteSaves(checkContext, setOf(lastSession.id))
        launch { session.mode = SessionOnStart.CONTINUE }
        waitFor("▶ CONTINUE")
        if (!has(SECOND_DISK)) throw TourError("CONTINUE doesn't name D2's $SECOND_DISK (on screen: ${textsOnScreen()})")
        tap("▶ CONTINUE")
        waitForAppleLine("99", ANSWER_MS)
        waitForBothDisks()
    }

    /** SYS → AUDIO: MUTE, the speaker's and the Mockingboard's sliders, and the AUDIO row's summary of them. */
    @Test
    fun audioMutesAndSetsTheSpeakerAndCardVolumes() = app.check {
        startIIe()
        val card = AppleSoundCards.MOCKINGBOARD
        systemMenu("AUDIO")
        if (state().machine.audioMuted) setMuted(false)
        setMuted(true)
        tap("<  SYSTEM")
        find(By.text("MUTED")) ?: throw TourError("the AUDIO row doesn't say MUTED (on screen: ${textsOnScreen()})")
        tap("AUDIO")
        setMuted(false)
        if (!has("SPEAKER") || !has(card.name.uppercase())) throw TourError("AUDIO has no SPEAKER and ${card.name.uppercase()} (on screen: ${textsOnScreen()})")
        val sliders = findAllNow(By.clazz(SLIDER)).sortedBy { it.visibleBounds.top }
        if (sliders.size != 2) throw TourError("AUDIO has ${sliders.size} sliders, not the speaker's and the ${card.name}'s")
        sliderFollows("SPEAKER", sliders[0]) { it.machine.speakerVolumePercent }
        sliderFollows(card.name.uppercase(), sliders[1]) { it.machine.soundCard.volumePercent }
        val now = state()
        tap("<  SYSTEM")
        val summary = "S ${now.machine.speakerVolumePercent}%  ${card.shortName} ${now.machine.soundCard.volumePercent}%"
        find(By.text(summary)) ?: throw TourError("the AUDIO row doesn't say \"$summary\" (on screen: ${textsOnScreen()})")
    }

    /**
     * The IIgs's Mockingboard row: switched on after its warning, the IIgs
     * restarts with it and its volume slider shows; switched off, no warning.
     */
    @Test
    fun theIigsMockingboardSwitchesOnAfterItsWarningAndRestarts() = app.check {
        CheckRoms.assume(AppleModel.IIGS)
        launch { machine.setModel(AppleModel.IIGS) }
        bootPromptDisk()
        val card = AppleSoundCards.IIGS_MOCKINGBOARD
        val row = card.name.uppercase()
        audioPage()
        waitForState("the ${card.name}'s switch read") { it.machine.soundCard.on != null }
        if (state().machine.soundCard.on == true) {
            tap(row)
            waitForState("the ${card.name} off", BOOT_MS) { it.machine.soundCard.on == false && it.machine.emuRunning }
        }
        // Closed for the keyboard; with nothing open, back would leave the app.
        if (has("MUTE", timeoutMs = 0)) back()
        typeOnHardwareKeyboard("PRINT 12")
        waitForAppleLine("12", ANSWER_MS)

        audioPage()
        tap(row)
        find(By.text("$row ON?")) ?: throw TourError("no \"$row ON?\" question (on screen: ${textsOnScreen()})")
        find(By.text(card.switch!!.warning)) ?: throw TourError("the question doesn't give the ${card.name}'s warning (on screen: ${textsOnScreen()})")
        tapButton("SWITCH ON")
        waitForState("the ${card.name} on") { it.machine.soundCard.on == true }
        waitForAppleScreen("the IIgs restarted", BOOT_MS) { lines ->
            lines.none { it.trim() == "12" } && lines.any { it.trim() == PromptDisk.PROMPT }
        }
        audioPage()
        if (!has("${card.shortName} VOLUME")) throw TourError("no ${card.shortName} VOLUME slider with the ${card.name} on (on screen: ${textsOnScreen()})")

        tap(row)
        if (has("$row ON?", timeoutMs = 0)) throw TourError("switching the ${card.name} off asked first")
        waitForState("the ${card.name} off", BOOT_MS) { it.machine.soundCard.on == false }
    }

    /** The CONTINUE panel names the model the last session ran on, in full. */
    @Test
    fun continueNamesTheModelTheSessionRanOn() = app.check {
        startIIe()
        leaveKeepingSession()
        close()
        launch { session.mode = SessionOnStart.CONTINUE }
        waitFor("▶ CONTINUE")
        val model = AppleModel.IIE_ENHANCED.fullName.uppercase()
        find(By.textStartsWith("$model · ")) ?: throw TourError("CONTINUE doesn't name the $model (on screen: ${textsOnScreen()})")
    }

    // --- Steps ---

    /** [startIIe], with a copy of [PromptDisk] in D2 and 99 printed: a screen and drives to get back. */
    private fun TourDriver.startOnTwoDisks() {
        startIIe()
        val second = PromptDisk.write(checkDisk(SECOND_DISK))
        onEmulator { it.loadDiskFromUri(Uri.fromFile(second), second.name, AppleSlots.D2.id) }
        waitForState("${second.name} in D2") { it.drives.diskIn(AppleSlots.D2.id) != null }
        typeOnHardwareKeyboard("PRINT 99")
        waitForAppleLine("99", ANSWER_MS)
    }

    /** [startOnTwoDisks]' disks back in their drives. */
    private fun TourDriver.waitForBothDisks() =
        waitForState("${PromptDisk.FILE_NAME} in D1 and $SECOND_DISK in D2") {
            it.drives.diskIn(AppleSlots.D1.id) == PromptDisk.FILE_NAME && it.drives.diskIn(AppleSlots.D2.id) == SECOND_DISK
        }

    /** GAME → ★ SAVE: the save it made. */
    private fun TourDriver.saveState(): GameBookmark {
        val before = saves().mapTo(HashSet()) { it.id }
        tap("GAME")
        tap("★ SAVE")
        settle(SAVE_MS)
        return saves().singleOrNull { it.id !in before } ?: throw TourError("★ SAVE made no save")
    }

    /** The saves in ▶ LOAD, as the app keeps them. */
    private fun saves(): List<GameBookmark> = GameBookmarkManager(checkContext, AppleSaves.codec).getAll()

    /** ROM SETUP's MODEL AVAILABILITY says [model] is [status] (READY or MISSING) within [STATE_MS]. */
    private fun TourDriver.waitForModelRow(model: AppleModel, status: String) {
        val deadline = System.currentTimeMillis() + STATE_MS
        while (true) {
            val row = find(By.text(model.label))?.visibleBounds
                ?: throw TourError("ROM SETUP has no ${model.label} row (on screen: ${textsOnScreen()})")
            val shown = findAllNow(By.text(Pattern.compile("READY|MISSING")))
                .firstOrNull { it.visibleBounds.centerY() in row.top..row.bottom }?.text
            if (shown == status) return
            if (System.currentTimeMillis() >= deadline) throw TourError("ROM SETUP says ${model.label} is $shown, not $status")
            settle(POLL_MS)
        }
    }

    /** SYS → AUDIO, unless its page is open already (a switch's restart leaves it open). */
    private fun TourDriver.audioPage() {
        if (!has("MUTE", timeoutMs = 0)) systemMenu("AUDIO")
    }

    /** AUDIO's MUTE tapped until the machine is [muted]. */
    private fun TourDriver.setMuted(muted: Boolean) {
        tap("MUTE")
        waitForState(if (muted) "muted" else "not muted") { it.machine.audioMuted == muted }
    }

    /**
     * VIEW → BORDER (the menu open) until it's [shown]. A first tap that does
     * nothing is reported with whether a second one worked, and the screen
     * right after it (DIAG-border-first-tap): the 2026-11-07 run's didn't.
     */
    private fun TourDriver.toggleBorder(shown: Boolean) {
        val what = if (shown) "border shown" else "border hidden"
        if (state().machine.showBorder == shown) throw TourError("BORDER was already ${if (shown) "SHOW" else "HIDE"} before the tap")
        tap("BORDER", settleMs = 0)
        if (stateBecomes(STATE_MS) { it.machine.showBorder == shown }) return
        shot("DIAG-border-first-tap", settleMs = 0)
        tap("BORDER", settleMs = 0)
        val second = stateBecomes(STATE_MS) { it.machine.showBorder == shown }
        throw TourError("BORDER's first tap did nothing ($what wanted); a second tap ${if (second) "worked" else "did nothing too"}")
    }

    private fun setClipboard(text: String) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            checkContext.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("check", text))
        }
    }

    /** Starts each test's [TourDriver]; on a failure saves the screen before the app closes. */
    class AppRule : TestWatcher() {
        lateinit var tour: TourDriver
            private set

        override fun starting(description: Description) {
            val dir = File(checkContext.getExternalFilesDir(null), CHECK_DIR)
            tour = TourDriver(dir.apply { mkdirs() })
        }

        override fun failed(e: Throwable, description: Description) {
            val name = "FAILED-${description.methodName}"
            runCatching { tour.shot(name, settleMs = 0) }
            runCatching { tour.dumpScreen(name) }
        }

        override fun finished(description: Description) = tour.close()

        /**
         * Runs a check's [steps] on this test's [tour]. Every check is
         * `fun aCheck() = app.check { … }`: JUnit won't load a class with a
         * test that returns something, and [steps] returns nothing whatever
         * its last line is.
         */
        fun check(steps: TourDriver.() -> Unit) {
            tour.steps()
        }
    }

    private companion object {
        /** Under the app's external files: check.bat takes it off the phone. */
        const val CHECK_DIR = "check"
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
