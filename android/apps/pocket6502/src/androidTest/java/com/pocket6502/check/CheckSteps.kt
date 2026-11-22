package com.pocket6502.check

import android.content.Context
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleSlots
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.pocket6502.screenshots.appSaves
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.media.DiskFolder
import com.rainbowdev.pocket.media.DiskFolderAccess
import com.rainbowdev.pocket.media.DocumentDiskFolder
import com.rainbowdev.pocket.media.child
import com.rainbowdev.pocket.saves.GameBookmark
import com.rainbowdev.pocket.ui.AppSettings
import com.rainbowdev.pocket.ui.EmulatorUiState
import java.io.File

// Steps the app checks (AppCheck, LibraryCheck, SystemDiskCheck) share.
// Each app check is `fun aCheck() = app.check { … }` (AppCheck.AppRule.check),
// never `= with(app.tour) { … }`: that returns its last line, and JUnit
// won't load a class with a test that returns something.

/** A machine started from its drives reaches what it shows within this. */
internal const val BOOT_MS = 45_000L
/** The screen state follows a tap within this. */
internal const val STATE_MS = 8_000L
internal const val POLL_MS = 250L
/** BASIC answers a line typed within this. */
internal const val ANSWER_MS = 10_000L
/** Between taps on the Apple's keys, so each is seen. */
internal const val KEY_MS = 300L

/** How Compose shows a slider to UiAutomator. */
internal const val SLIDER = "android.widget.SeekBar"
/** A 0–100% slider swiped end to end moves its value by at least this. */
internal const val SLIDER_TRAVEL = 50

internal val checkContext: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

/** Where the check's own disk [name] goes on the phone (not the disk folder). */
internal fun checkDisk(name: String): File = File(File(checkContext.cacheDir, "check").apply { mkdirs() }, name)

/** The phone's disk folder, which the check writes to. */
internal fun TourDriver.writableDiskFolder(): DiskFolder =
    when (val access = DocumentDiskFolder.open(checkContext, settings.diskFolder.diskFolderUri)) {
        is DiskFolderAccess.Ready -> access.folder
        else -> throw TourError("the check can't write to the disk folder ($access)")
    }

/** A file a check put in the disk folder, to delete after. */
internal class PlantedFile(private val disks: DiskFolder, private val documentId: String) {
    fun delete() {
        disks.delete(documentId)
    }
}

/**
 * [bytes] written into the phone's disk folder as [name], replacing one left
 * by a run that stopped halfway.
 */
internal fun TourDriver.plantDisk(name: String, bytes: ByteArray): PlantedFile {
    val disks = writableDiskFolder()
    disks.child(disks.rootId, name)?.let { left ->
        if (left.isDirectory) throw TourError("the disk folder has a folder called $name")
        disks.delete(left.documentId)
    }
    val id = disks.createFile(disks.rootId, name) ?: throw TourError("couldn't add $name to the disk folder")
    disks.openTruncating(id).use { it.write(bytes) }
    return PlantedFile(disks, id)
}

/**
 * The disk browser's file list: the biggest scrolling thing on screen but
 * the drive panel beside it (which scrolls too), told by [panelText] in it.
 */
internal fun TourDriver.browserFileList(panelText: String): UiObject2 =
    findAllNow(By.scrollable(true))
        .filterNot { it.hasObject(By.textStartsWith(panelText)) }
        .maxByOrNull { it.visibleBounds.width() * it.visibleBounds.height() }
        ?: throw TourError("the browser has no file list (on screen: ${textsOnScreen()})")

/**
 * The disk browser's row matching [row]: on screen already, or scrolled to in
 * [browserFileList]. A list too short to scroll isn't scrollable to UiAutomator,
 * so it's only looked for when the row isn't showing.
 */
internal fun TourDriver.fileListRow(row: BySelector, panelText: String): UiObject2? =
    findAllNow(row).firstOrNull() ?: scrollTo(row, browserFileList(panelText))

/** The IIe Enhanced at BASIC's prompt; on the split keyboard unless [setUp] says otherwise. */
internal fun TourDriver.startIIe(setUp: AppSettings.() -> Unit = {}) {
    CheckRoms.assume(AppleModel.IIE_ENHANCED)
    launch {
        machine.setModel(AppleModel.IIE_ENHANCED)
        setUp()
    }
    bootPromptDisk()
}

/** [PromptDisk] into D1 as a file picked from the phone, then SYS → RESET: BASIC's prompt. */
internal fun TourDriver.bootPromptDisk() {
    val disk = promptDisk()
    onEmulator { it.loadDiskFromUri(Uri.fromFile(disk), disk.name, AppleSlots.D1.id) }
    waitForState("${disk.name} in D1") { it.drives.diskIn(AppleSlots.D1.id) != null }
    systemMenu("RESET")
    waitForScreenLine(PromptDisk.PROMPT, BOOT_MS)
}

/** [PromptDisk] as a file on the phone. */
internal fun promptDisk(): File = PromptDisk.write(checkDisk(PromptDisk.FILE_NAME))

/** SYS, back on its first page if it opened on another, then [row]. */
internal fun TourDriver.systemMenu(row: String) {
    tap("SYS")
    if (has("<  SYSTEM")) tap("<  SYSTEM")
    tap(row)
}

/** SYS → MODEL → [model], which is chosen switched off, then SYS → RESET: [model] running. */
internal fun TourDriver.switchModelAndStart(model: MachineModel) {
    systemMenu("MODEL")
    tap(model.label)
    waitForState("${model.label} chosen, switched off") { it.machine.model == model && !it.machine.emuRunning }
    systemMenu("RESET")
    waitForState("${model.label} running", BOOT_MS) { it.machine.model == model && it.machine.emuRunning }
}

/** [slider] swiped to its right end, then its left: the [value] it sets follows it, by [minTravel] at least. */
internal fun TourDriver.sliderFollows(
    name: String,
    slider: UiObject2,
    minTravel: Int = SLIDER_TRAVEL,
    value: (EmulatorUiState) -> Int
) {
    slider.swipe(Direction.RIGHT, 1f)
    settle()
    val high = value(state())
    slider.swipe(Direction.LEFT, 1f)
    settle()
    val low = value(state())
    if (high - low < minTravel) throw TourError("$name only went from $high to $low across its slider")
}

internal fun TourDriver.state(): EmulatorUiState = onEmulator { it.state.value }

/** Whether the screen state satisfies [ready] within [timeoutMs]. */
internal fun TourDriver.stateBecomes(timeoutMs: Long, ready: (EmulatorUiState) -> Boolean): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        if (ready(state())) return true
        settle(POLL_MS)
    }
    return false
}

/**
 * Waits until [ready], for what the app keeps rather than shows (its settings, its files).
 * [seen]: what there was instead, for the failure's message.
 */
internal fun TourDriver.waitUntil(
    what: String,
    timeoutMs: Long = STATE_MS,
    seen: (() -> String)? = null,
    ready: () -> Boolean
) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (!ready()) {
        if (System.currentTimeMillis() >= deadline) {
            throw TourError("not $what within ${timeoutMs / 1000} s" + seen?.let { " (${it()})" }.orEmpty())
        }
        settle(POLL_MS)
    }
}

internal fun TourDriver.waitForState(what: String, timeoutMs: Long = STATE_MS, ready: (EmulatorUiState) -> Boolean) {
    if (!stateBecomes(timeoutMs, ready)) throw TourError("not $what within ${timeoutMs / 1000} s (on screen: ${textsOnScreen()})")
}

/** ★ SAVE's line over the last session's card in ▶ LOAD. */
internal const val AUTOSAVE_SESSION = "AUTOSAVE SESSION"
/** ★ SAVE has written its save within this. */
private const val SAVE_MS = 3_000L

/** SAVES → ★ SAVE: the save it made, as the app keeps it. */
internal fun TourDriver.saveState(): GameBookmark {
    val before = savedStates().mapTo(HashSet()) { it.id }
    tap("SAVES")
    tap("★ SAVE")
    settle(SAVE_MS)
    return savedStates().singleOrNull { it.id !in before } ?: throw TourError("★ SAVE made no save")
}

/** The saves in ▶ LOAD, as the app keeps them. */
internal fun savedStates(): List<GameBookmark> = appSaves(checkContext).getAll()

/**
 * SAVES → ▶ LOAD, the newest card holding [shown] that isn't the last
 * session's (an earlier check's session can show the same), then RESUME.
 * The texts on the card it picked, for a failure's message.
 */
internal fun TourDriver.loadNewestSave(shown: BySelector, what: String): String {
    tap("SAVES")
    tap("▶ LOAD")
    find(shown) ?: throw TourError("no save of $what in SAVE STATES (on screen: ${textsOnScreen()})")
    // Each text's card: its nearest clickable holder. The screen and CLOSE are clickable
    // holders of every card too, to UiAutomator, so "a clickable holding it" isn't one.
    val newest = findAllNow(shown).mapNotNull { it.clickableHolder() }
        .distinctBy { it.visibleBounds }
        .filter { it.findObject(By.text(AUTOSAVE_SESSION)) == null }
        .minByOrNull { it.visibleBounds.top }
        ?: throw TourError("only AUTOSAVE SESSION saves $what (on screen: ${textsOnScreen()})")
    val picked = newest.findObjects(By.textContains("")).mapNotNull { it.text }.joinToString(" | ")
    newest.click()
    settle()
    tap("RESUME")
    return picked
}

/** This node's nearest clickable holder, itself if it's clickable. */
private fun UiObject2.clickableHolder(): UiObject2? =
    generateSequence(this) { it.parent }.firstOrNull { it.isClickable }
