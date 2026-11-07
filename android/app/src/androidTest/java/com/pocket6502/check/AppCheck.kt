package com.pocket6502.check

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleSlots
import com.pocket6502.core.EmulatorUiState
import com.pocket6502.core.InputSelection
import com.pocket6502.core.MachineSpeeds
import com.pocket6502.core.VideoMode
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
 * needs a game from the library.
 *
 * It changes settings and adds a save state; check.bat backs up the app's
 * data first and puts it back after. A failed test leaves FAILED-<test>.jpg
 * and .xml (the screen and what could be found on it) in [CHECK_DIR].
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
        setClipboard("PRINT 7*11")
        tap("INPUT")
        tap("PASTE")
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

    @Test
    fun drivePillWriteProtectsAndUnprotects() = with(app.tour) {
        startIIe()
        tap("D1")
        tap("WRITE PROTECT")
        waitForState("D1 protected") { it.diskActivity.isProtected(AppleSlots.D1.id) }
        tap("WRITE PROTECT")
        waitForState("D1 unprotected") { !it.diskActivity.isProtected(AppleSlots.D1.id) }
        back()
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
                tap("BORDER")
                waitForState("border hidden") { !it.showBorder }
                tap("BORDER")
                waitForState("border shown") { it.showBorder }
                back()
            }
        }
    }

    // --- Steps ---

    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** The IIe Enhanced at BASIC's prompt, on the split keyboard. */
    private fun TourDriver.startIIe() {
        CheckRoms.assume(AppleModel.IIE_ENHANCED)
        launch { appleModelId = AppleModel.IIE_ENHANCED.nativeId }
        bootPromptDisk()
    }

    /** [PromptDisk] into D1 as a file picked from the phone, then SYS → RESET: BASIC's prompt. */
    private fun TourDriver.bootPromptDisk() {
        val disk = PromptDisk.write(File(File(context.cacheDir, "check").apply { mkdirs() }, PromptDisk.FILE_NAME))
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

    private fun TourDriver.state(): EmulatorUiState = onEmulator { it.state.value }

    private fun TourDriver.waitForState(what: String, timeoutMs: Long = STATE_MS, ready: (EmulatorUiState) -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (ready(state())) return
            settle(POLL_MS)
        }
        throw TourError("not $what within ${timeoutMs / 1000} s")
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
    }
}
