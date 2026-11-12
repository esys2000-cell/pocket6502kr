package com.pocket6502.check

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.rainbowdev.pocket.commodore.C64Model
import com.rainbowdev.pocket.core.DeviceControlNames
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.input.InputSelection
import com.rainbowdev.pocket.ui.AppSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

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

    @Test
    fun saveStateLoadsBackWhatWasOnScreen() = app.check {
        startC64()
        typeOnHardwareKeyboard("PRINT 99")
        waitForScreenLine("99", ANSWER_MS)
        val save = saveState()
        if (save.name.isEmpty()) throw TourError("the C64's save has no name to find its card by")
        systemMenu("RESET")
        waitForScreen("the screen reset", BOOT_MS) { lines -> lines.none { it.trim() == "99" } }
        loadNewestSave(By.text(save.name), what = save.name)
        waitForScreenLine("99", ANSWER_MS)
    }

    /**
     * The C64 Mouse profile on the strips, then the IIgs and the IIe: each
     * runs without the C64's controls (the app crashed drawing the mouse's
     * RIGHT BUTTON with the IIgs's keyboard, 2026-11-12), and the profile
     * is back on the C64 between them.
     */
    @Test
    fun theStripsProfileStaysWithTheC64AcrossMachineChanges() = app.check {
        CheckRoms.assume(AppleModel.IIGS)
        CheckRoms.assume(AppleModel.IIE_ENHANCED)
        startC64 {
            input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
            controls.setActiveCustomProfileId(C64Model.C64.keyboard, MOUSE_PROFILE)
        }
        waitForControl(RIGHT_BUTTON)
        for (other in listOf(AppleModel.IIGS, AppleModel.IIE_ENHANCED)) {
            switchTo(other)
            if (showsControl(RIGHT_BUTTON, ABSENT_MS)) throw TourError("the C64's RIGHT BUTTON is on the ${other.label}'s strips")
            switchTo(C64Model.C64)
            waitForControl(RIGHT_BUTTON)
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
