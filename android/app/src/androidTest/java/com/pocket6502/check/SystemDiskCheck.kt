package com.pocket6502.check

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleSlots
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * The IIgs System disk as the user meets it, on the phone (tools/check.bat
 * app): the question a game that needs GS/OS asks, choosing the disk from
 * the disk browser, and the browser's GS/OS row. The games and System disk
 * are the check's own ([NeedsGsosGame], [CheckSystemDisk]); the System disk
 * is added to the disk folder while a check runs (the browser lists only
 * that folder) and deleted after. check.bat backs up the app's data first
 * and puts it back after, as for [AppCheck].
 */
@RunWith(AndroidJUnit4::class)
class SystemDiskCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    /** CHOOSE DISK on the question, then the disk: the game starts again from it, in D2 under it. */
    @Test
    fun aGameThatNeedsGsosAsksForTheSystemDiskAndStartsFromIt() = with(app.tour) {
        val planted = plantDisk(CheckSystemDisk.FILE_NAME, CheckSystemDisk.bytes())
        try {
            startTheGameThatNeedsGsos()
            tap("CHOOSE DISK")
            chooseTheCheckSystemDisk()
            waitForState("the System disk in D1 and the game in D2, running", BOOT_MS) {
                it.emuRunning && it.diskIn(AppleSlots.D1.id) == CheckSystemDisk.FILE_NAME &&
                    it.diskIn(AppleSlots.D2.id) == NeedsGsosGame.FILE_NAME
            }
            val chosen = prefs.iigsSystemDisk?.name
            if (chosen != CheckSystemDisk.FILE_NAME) throw TourError("the System disk kept is $chosen, not ${CheckSystemDisk.FILE_NAME}")
        } finally {
            planted.delete()
        }
    }

    /** START WITHOUT: the game goes on as it started, alone, and no System disk is chosen. */
    @Test
    fun startWithoutLeavesTheGameAsItStarted() = with(app.tour) {
        startTheGameThatNeedsGsos()
        tap("START WITHOUT")
        if (has(QUESTION_TITLE, timeoutMs = 0)) throw TourError("the question stayed after START WITHOUT")
        val now = state()
        if (!now.emuRunning || now.diskIn(AppleSlots.D1.id) != NeedsGsosGame.FILE_NAME || now.diskIn(AppleSlots.D2.id) != null) {
            throw TourError("not the game alone in D1, running (D1 ${now.diskIn(AppleSlots.D1.id)}, D2 ${now.diskIn(AppleSlots.D2.id)})")
        }
        tapDesc("Disk library")
        gsosRowSays(NONE_CHOSEN)
    }

    /**
     * The GS/OS row chooses the disk itself; once the disk has gone from the
     * folder the row says so, and its eject leaves none chosen.
     */
    @Test
    fun theGsosRowChoosesSaysWhenTheDiskHasGoneAndEjects() = with(app.tour) {
        val planted = plantDisk(CheckSystemDisk.FILE_NAME, CheckSystemDisk.bytes())
        try {
            launchTheIigs(chooseNone = true)
            tapDesc("Disk library")
            gsosRowSays(NONE_CHOSEN).click()
            chooseTheCheckSystemDisk()
            // Chosen from the row, the browser goes back to its drives.
            gsosRowSays(CheckSystemDisk.FILE_NAME)
        } finally {
            planted.delete()
        }
        // The row looks for the disk each time the browser opens: next time the app starts.
        launchTheIigs(chooseNone = false)
        tapDesc("Disk library")
        val row = gsosRowSays("${CheckSystemDisk.FILE_NAME} (missing)")
        val eject = row.findObject(By.text(EJECT)) ?: throw TourError("the GS/OS row has no $EJECT")
        eject.click()
        settle()
        gsosRowSays(NONE_CHOSEN)
        prefs.iigsSystemDisk?.let { throw TourError("${it.name} is still the System disk after $EJECT") }
    }

    // --- Steps ---

    /** The app afresh on the IIgs, its drives empty; with [chooseNone], no System disk chosen either. */
    private fun TourDriver.launchTheIigs(chooseNone: Boolean) {
        CheckRoms.assume(AppleModel.IIGS)
        launch {
            setModel(AppleModel.IIGS)
            if (chooseNone) iigsSystemDisk = null
        }
        ejectAll()
    }

    /** [NeedsGsosGame] into D1 as a file picked from the phone, then SYS → RESET: its question. */
    private fun TourDriver.startTheGameThatNeedsGsos() {
        launchTheIigs(chooseNone = true)
        val game = checkDisk(NeedsGsosGame.FILE_NAME).apply { writeBytes(NeedsGsosGame.bytes()) }
        onEmulator { it.loadDiskFromUri(Uri.fromFile(game), game.name, AppleSlots.D1.id) }
        waitForState("${game.name} in D1") { it.diskIn(AppleSlots.D1.id) == game.name }
        systemMenu("RESET")
        find(By.text(QUESTION_TITLE), BOOT_MS) ?: throw TourError("no System disk question (on screen: ${textsOnScreen()})")
        find(By.textContains("${game.name} needs GS/OS to start"))
            ?: throw TourError("the question doesn't say ${game.name} needs GS/OS (on screen: ${textsOnScreen()})")
    }

    /** The disk browser, open to choose the System disk: taps [CheckSystemDisk] in its file list. */
    private fun TourDriver.chooseTheCheckSystemDisk() {
        find(By.textStartsWith(CHOOSE_PROMPT)) ?: throw TourError("the browser isn't asking for the System disk (on screen: ${textsOnScreen()})")
        // The file list, not the panel beside it (it scrolls too, and holds the prompt).
        val list = findAllNow(By.scrollable(true))
            .filterNot { it.hasObject(By.textStartsWith(CHOOSE_PROMPT)) }
            .maxByOrNull { it.visibleBounds.width() * it.visibleBounds.height() }
            ?: throw TourError("the browser has no file list (on screen: ${textsOnScreen()})")
        // The list shows names without their extension.
        val disk = scrollTo(By.clickable(true).hasDescendant(By.text(CheckSystemDisk.FILE_STEM)), list)
            ?: throw TourError("no ${CheckSystemDisk.FILE_STEM} in the disk folder's list (on screen: ${textsOnScreen()})")
        disk.click()
        settle()
    }

    /** The disk browser's GS/OS row, once it says [text]. */
    private fun TourDriver.gsosRowSays(text: String): UiObject2 {
        val deadline = System.currentTimeMillis() + STATE_MS
        while (true) {
            val row = findAllNow(By.clickable(true).hasDescendant(By.text(GSOS_LABEL)))
                .minByOrNull { it.visibleBounds.width() * it.visibleBounds.height() }
            if (row != null && rowTexts(row).any { text in it }) return row
            if (System.currentTimeMillis() >= deadline) {
                throw TourError("the GS/OS row doesn't say \"$text\" (it says ${row?.let(::rowTexts)}; on screen: ${textsOnScreen()})")
            }
            settle(POLL_MS)
        }
    }

    private fun rowTexts(row: UiObject2): List<String> =
        row.findObjects(By.text(Pattern.compile(".+", Pattern.DOTALL))).mapNotNull { runCatching { it.text }.getOrNull() }

    private companion object {
        const val QUESTION_TITLE = "IIgs SYSTEM DISK"
        const val CHOOSE_PROMPT = "CHOOSE THE IIgs SYSTEM DISK"
        const val GSOS_LABEL = "GS/OS"
        /** The GS/OS row with no System disk chosen. */
        const val NONE_CHOSEN = "tap to choose"
        const val EJECT = "⏏"
    }
}
