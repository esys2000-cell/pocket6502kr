package com.pocket6502.check

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.rainbowdev.pocket.commodore.C64Model
import com.rainbowdev.pocket.commodore.C64Slots
import com.rainbowdev.pocket.core.DeviceControlNames
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.input.InputSelection
import com.rainbowdev.pocket.saves.GameBoot
import com.rainbowdev.pocket.ui.AppSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * The C64 in the app, on the phone (tools/check.bat app): BASIC answering
 * the hardware keyboard, a save state loading back, and its profile on
 * the strips through a change of machine. Like [AppCheck], each starts the
 * app afresh; check.bat backs up the app's data first and puts it back after.
 */
@RunWith(AndroidJUnit4::class)
class C64Check {

    @get:Rule
    val app = AppCheck.AppRule()

    @Test
    fun basicAnswersTheHardwareKeyboard() = app.check {
        startC64()
        typeOnHardwareKeyboard("PRINT 66")
        waitForScreenLine("66", ANSWER_MS)
    }

    /** [C64CheckProgram] booted and saved; a line typed after the save is gone once the save is loaded. */
    @Test
    fun saveStateLoadsBackWhatWasOnScreen() = app.check {
        startC64()
        val program = C64CheckProgram.write(checkDisk(C64CheckProgram.FILE_NAME))
        onEmulator { it.bootActions.bootGame(GameBoot(
            uri = Uri.fromFile(program).toString(), name = program.name, folderPath = program.parentFile!!.name,
            keepDrives = emptySet(), title = C64CheckProgram.FILE_NAME, gameDisks = setOf(program.name),
            group = C64Model.GROUP
        )) }
        waitForScreenLine(C64CheckProgram.SHOWN, BOOT_MS)
        saveState()
        typeOnHardwareKeyboard("PRINT 11")
        waitForScreenLine("11", ANSWER_MS)
        val picked = loadNewestSave(
            By.text(Pattern.compile(".*${Pattern.quote(C64CheckProgram.FILE_NAME)}.*", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)),
            what = C64CheckProgram.FILE_NAME
        )
        try {
            waitForScreen("the screen as it was saved", ANSWER_MS) { lines ->
                lines.any { it.trim() == C64CheckProgram.SHOWN } && lines.none { it.trim() == "11" }
            }
        } catch (e: TourError) {
            val program = state().drives.diskIn(C64Slots.PROGRAM.id)
            throw TourError("${e.message}\nthe card picked showed: $picked; the program slot holds: $program")
        }
    }

    /**
     * The C64 Mouse profile on the strips, then the IIgs, and again the IIe:
     * each runs without the C64's controls (the app crashed drawing the
     * mouse's RIGHT BUTTON with the IIgs's keyboard, 2026-11-12). Each
     * starts afresh: a change of family puts the input on SPLIT.
     */
    @Test
    fun theStripsProfileStaysWithTheC64AcrossMachineChanges() = app.check {
        for (other in listOf(AppleModel.IIGS, AppleModel.IIE_ENHANCED)) {
            CheckRoms.assume(other)
            startC64 {
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(C64Model.C64.keyboard, MOUSE_PROFILE)
            }
            waitForControl(RIGHT_BUTTON)
            switchTo(other)
            if (showsControl(RIGHT_BUTTON, ABSENT_MS)) throw TourError("the C64's RIGHT BUTTON is on the ${other.label}'s strips")
            close()
        }
    }

    // --- Steps ---

    /** The C64 at BASIC's READY prompt with its drives empty; on the split keyboard unless [setUp] says otherwise. */
    private fun TourDriver.startC64(setUp: AppSettings.() -> Unit = {}) {
        CheckRoms.assume(C64Model.C64)
        launch {
            machine.setModel(C64Model.C64)
            setUp()
        }
        ejectAll()
        // A tape, cartridge or program goes out only at the next start.
        systemMenu("RESET")
        waitForScreenText(READY, BOOT_MS)
    }

    /** SYS → MODEL → [model], running. */
    private fun TourDriver.switchTo(model: MachineModel) {
        systemMenu("MODEL")
        tap(model.label)
        waitForState("${model.label} running", BOOT_MS) { it.machine.model == model && it.machine.emuRunning }
    }

    /**
     * Whether a control labelled [label] shows on the strips within [timeoutMs].
     * A face's label lines are texts side by side, as the strip draws them.
     */
    private fun TourDriver.showsControl(label: String, timeoutMs: Long): Boolean {
        val lines = label.lines()
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            val shown = findAllNow(By.text(lines.first())).any { first ->
                first.parent?.children.orEmpty().map { it.text }.windowed(lines.size).contains(lines)
            }
            if (shown) return true
            if (System.currentTimeMillis() >= deadline) return false
            settle(POLL_MS)
        }
    }

    private fun TourDriver.waitForControl(label: String) {
        if (!showsControl(label, STATE_MS)) {
            throw TourError("no ${label.replace('\n', ' ')} on the strips (on screen: ${textsOnScreen()})")
        }
    }

    private companion object {
        const val MOUSE_PROFILE = "game-mouse-c64"
        const val READY = "READY."
        val RIGHT_BUTTON = DeviceControlNames.RIGHT_BUTTON
        /** A control that hasn't shown within this after a machine change won't. */
        const val ABSENT_MS = 2_000L
    }
}
