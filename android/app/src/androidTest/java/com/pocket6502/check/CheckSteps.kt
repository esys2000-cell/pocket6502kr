package com.pocket6502.check

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import com.pocket6502.core.EmulatorUiState
import com.pocket6502.disk.DiskFolderAccess
import com.pocket6502.disk.DiskFolderEntry
import com.pocket6502.disk.DiskFolderFile
import com.pocket6502.disk.DocumentDiskFolder
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import java.io.File

// Steps the app checks (AppCheck, LibraryCheck, SystemDiskCheck) share.

/** A machine started from its drives reaches what it shows within this. */
internal const val BOOT_MS = 45_000L
/** The screen state follows a tap within this. */
internal const val STATE_MS = 8_000L
internal const val POLL_MS = 250L

internal val checkContext: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

/** Where the check's own disk [name] goes on the phone (not the disk folder). */
internal fun checkDisk(name: String): File = File(File(checkContext.cacheDir, "check").apply { mkdirs() }, name)

/**
 * [bytes] written into the phone's disk folder as [name], replacing one left
 * by a run that stopped halfway: the file, to delete after.
 */
internal fun TourDriver.plantDisk(name: String, bytes: ByteArray): DiskFolderFile {
    val folder = when (val access = DocumentDiskFolder.open(checkContext, prefs.diskFolderUri)) {
        is DiskFolderAccess.Ready -> access.folder
        else -> throw TourError("the check can't write to the disk folder ($access)")
    }
    when (val left = folder.find(name)) {
        is DiskFolderEntry.File -> left.file.delete()
        is DiskFolderEntry.Folder -> throw TourError("the disk folder has a folder called $name")
        null -> {}
    }
    val file = folder.createFile(name) ?: throw TourError("couldn't add $name to the disk folder")
    file.openTruncating().use { it.write(bytes) }
    return file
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

/** SYS, back on its first page if it opened on another, then [row]. */
internal fun TourDriver.systemMenu(row: String) {
    tap("SYS")
    if (has("<  SYSTEM")) tap("<  SYSTEM")
    tap(row)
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

internal fun TourDriver.waitForState(what: String, timeoutMs: Long = STATE_MS, ready: (EmulatorUiState) -> Boolean) {
    if (!stateBecomes(timeoutMs, ready)) throw TourError("not $what within ${timeoutMs / 1000} s (on screen: ${textsOnScreen()})")
}
