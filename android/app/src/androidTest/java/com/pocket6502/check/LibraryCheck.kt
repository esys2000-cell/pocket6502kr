package com.pocket6502.check

import com.pocket6502.core.RomChoice
import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import com.pocket6502.core.AppleLibrary
import com.pocket6502.core.AppleModel
import com.pocket6502.core.AutoStart
import com.pocket6502.core.IigsRom
import com.pocket6502.disk.DiskFolderAccess
import com.pocket6502.disk.DiskFolderEntry
import com.pocket6502.disk.DiskFolderFile
import com.pocket6502.disk.DocumentDiskFolder
import com.pocket6502.disk.library.LibraryStore
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale
import java.util.regex.Pattern

/**
 * The disk library as the user drives it, on the phone (tools/check.bat
 * app): cards, game pages, START A PROGRAM and PROGRAMS ON DISK. Unlike
 * [AppCheck] it needs games in the phone's disk folder, the ones
 * screenshots.bat uses too: [IIGS_GAME] and [DAMAGED_GAME] in its
 * [IIGS_FOLDER] subfolder, and [COMPILATION].
 *
 * One check adds a disk of its own to the disk folder while it runs
 * ([GsosDisk]) and deletes it after; the library then offers UPDATE once.
 * check.bat backs up the app's data first and puts it back after, as for [AppCheck].
 */
@RunWith(AndroidJUnit4::class)
class LibraryCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    /** A IIgs game's card has the IIgs badge, and its page's ROM row says what AUTO starts and keeps a ROM chosen there. */
    @Test
    fun aIigsGamesCardHasItsBadgeAndItsPageTheRomRow() = with(app.tour) {
        CheckRoms.assumeEveryChoice(AppleModel.IIGS)
        launch()
        ejectAll()
        val card = card(IIGS_GAME, folder = IIGS_FOLDER)
        if (!card.hasObject(By.text(IIGS_BADGE))) throw TourError("$IIGS_GAME's card has no $IIGS_BADGE badge")
        card.click()
        waitFor("< ALL TITLES")
        // From AUTO, whatever this phone had chosen.
        tap("AUTO")
        waitFor(AUTO_ROM_01)
        val before = romChoices()
        tap(IigsRom.ROM_03.label)
        waitUntilGone(AUTO_ROM_01)
        waitForRomChoices("ROM ${IigsRom.ROM_03.label} kept for $IIGS_GAME") { now ->
            (now - before).map { it.label } == listOf(IigsRom.ROM_03.label)
        }
        tap("AUTO")
        waitFor(AUTO_ROM_01)
        waitForRomChoices("AUTO kept for $IIGS_GAME") { it == before }
    }

    /**
     * A IIgs disk the catalog doesn't know gets its badge once its page has
     * looked at what's on it, and keeps it when the folder's file says so the
     * way 0.9.0 wrote it.
     */
    @Test
    fun aDiskTheCatalogDoesntKnowGetsAndKeepsItsIigsBadge() = with(app.tour) {
        val planted = plantGsosDisk()
        try {
            launch()
            openLibrary()
            tap("UPDATE")
            openTitle(GsosDisk.FILE_STEM)
            waitForBadge(GsosDisk.FILE_STEM)
            close()
            Saved090.rewriteIigsCheck(context, GsosDisk.FILE_NAME)
            launch()
            waitForBadge(GsosDisk.FILE_STEM)
        } finally {
            planted.delete()
        }
    }

    /** START A PROGRAM lists a compilation's programs, and starts the one picked: the machine says it started it. */
    @Test
    fun startAProgramStartsAProgramOfACompilation() = with(app.tour) {
        CheckRoms.assume(AppleModel.DEFAULT)
        launch()
        ejectAll()
        openTitle(COMPILATION)
        tap("▶ START A PROGRAM")
        waitFor("Start which program?")
        val since = System.currentTimeMillis()
        tap("▶ START")
        val outcome = programStartOutcome(since)
        if (outcome !in STARTED) throw TourError("START A PROGRAM ended $outcome, not ${STARTED.joinToString(" or ")}")
    }

    /** PROGRAMS ON DISK reads a compilation's disk: its files on the left, the card's programs linked to theirs. */
    @Test
    fun programsOnDiskListsWhatsOnTheDisk() = with(app.tour) {
        launch()
        ejectAll()
        openTitle(COMPILATION)
        tap("PROGRAMS ON DISK")
        waitFor("ON THE CARD")
        val header = find(By.text(ON_THE_DISK), READ_MS)
            ?: throw TourError("the disk wasn't read (on screen: ${textsOnScreen()})")
        val listed = ON_THE_DISK.matcher(header.text).run { if (matches()) group(1).toInt() else 0 }
        if (listed == 0) throw TourError("nothing listed on the disk (\"${header.text}\")")
        // A file icon per program: the ones START A PROGRAM can start (FileLinkButton).
        find(By.descContains("Tap to")) ?: throw TourError("no program on the card has its file (on screen: ${textsOnScreen()})")
        tap("CANCEL")
    }

    /** A `.2mg` with its header written backwards: its page says it won't start, and why. */
    @Test
    fun aDamagedDisksPageSaysItWontStart() = with(app.tour) {
        launch()
        ejectAll()
        openTitle(DAMAGED_GAME, folder = IIGS_FOLDER)
        if (find(By.textContains(DAMAGED_NOTE), READ_MS) == null) {
            throw TourError("$DAMAGED_GAME's page doesn't say it's damaged (on screen: ${textsOnScreen()})")
        }
    }

    // --- Steps ---

    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** [GsosDisk] written into the disk folder: the file, to delete after. */
    private fun TourDriver.plantGsosDisk(): DiskFolderFile {
        val folder = when (val access = DocumentDiskFolder.open(context, prefs.diskFolderUri)) {
            is DiskFolderAccess.Ready -> access.folder
            else -> throw TourError("the check can't write to the disk folder ($access)")
        }
        // Left by a run that stopped halfway.
        when (val left = folder.find(GsosDisk.FILE_NAME)) {
            is DiskFolderEntry.File -> left.file.delete()
            is DiskFolderEntry.Folder -> throw TourError("the disk folder has a folder called ${GsosDisk.FILE_NAME}")
            null -> {}
        }
        val file = folder.createFile(GsosDisk.FILE_NAME) ?: throw TourError("couldn't add ${GsosDisk.FILE_NAME} to the disk folder")
        file.openTruncating().use { it.write(GsosDisk.bytes()) }
        return file
    }

    /** [title]'s card shows the IIgs badge within [READ_MS]. */
    private fun TourDriver.waitForBadge(title: String) {
        val deadline = System.currentTimeMillis() + READ_MS
        while (!card(title).hasObject(By.text(IIGS_BADGE))) {
            if (System.currentTimeMillis() >= deadline) throw TourError("$title's card has no $IIGS_BADGE badge")
            settle(POLL_MS)
        }
    }

    private fun TourDriver.waitUntilGone(text: String) {
        val deadline = System.currentTimeMillis() + READ_MS
        while (has(text, timeoutMs = 0)) {
            if (System.currentTimeMillis() >= deadline) throw TourError("\"$text\" is still on screen")
            settle(POLL_MS)
        }
    }

    /** A card's ROM chosen on its page, in the library's edits of one folder. */
    private data class RomChoice(val editsFile: String, val gameId: String, val label: String)

    /** Every card's ROM chosen, as the library keeps them. */
    private fun romChoices(): Set<RomChoice> =
        File(context.filesDir, LIBRARY_DIR).listFiles { f -> f.name.endsWith(".edits.json") }.orEmpty()
            .flatMapTo(HashSet()) { file ->
                LibraryStore.editsFromJson(file.readText(), AppleLibrary.programs).roms
                    .map { (id, label) -> RomChoice(file.name, id, label) }
            }

    /** The edits are saved in the background: waits until [ready] says the kept choices are [what]. */
    private fun waitForRomChoices(what: String, ready: (Set<RomChoice>) -> Boolean) {
        val deadline = System.currentTimeMillis() + READ_MS
        while (!ready(romChoices())) {
            if (System.currentTimeMillis() >= deadline) throw TourError("not $what (kept: ${romChoices()})")
            Thread.sleep(POLL_MS)
        }
    }

    /** How START A PROGRAM ended (an [AutoStart.Result]), as the app logs it once it knows, after [sinceMs]. */
    private fun programStartOutcome(sinceMs: Long): String {
        val deadline = System.currentTimeMillis() + PROGRAM_START_MS
        while (System.currentTimeMillis() < deadline) {
            logSince(sinceMs).firstNotNullOfOrNull { START_LOG.find(it)?.groupValues?.get(1) }?.let { return it }
            Thread.sleep(POLL_MS)
        }
        throw TourError("START A PROGRAM didn't end within ${PROGRAM_START_MS / 1000} s")
    }

    /** The app's [POLLS_TAG] log lines since [sinceMs]: the only place START A PROGRAM's outcome shows. */
    private fun logSince(sinceMs: Long): List<String> {
        val since = String.format(Locale.ROOT, "%d.%03d", sinceMs / 1000, sinceMs % 1000)
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("logcat -d -v raw -T $since -s $POLLS_TAG:I")
        return ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { it.readLines() }
    }

    private companion object {
        /** The disk folder's subfolder with the phone's IIgs disks (as screenshots.bat). */
        const val IIGS_FOLDER = "IIgs"
        /** A IIgs game the catalog says runs only on ROM 01. */
        const val IIGS_GAME = "Alien Mind"
        /** A IIgs game whose download's `.2mg` header is written backwards. */
        const val DAMAGED_GAME = "GS Invaders"
        /** A disk of several games: START A PROGRAM and PROGRAMS ON DISK. */
        const val COMPILATION = "Autobahn"

        val IIGS_BADGE = requireNotNull(AppleModel.IIGS_GROUP.badge)
        val AUTO_ROM_01 = "AUTO starts it on ROM ${IigsRom.ROM_01.label}: it only runs on that one"
        const val DAMAGED_NOTE = "its .2mg header is written backwards"
        val ON_THE_DISK: Pattern = Pattern.compile("ON THE DISK \\((\\d+)\\)")

        /** MachinePolls' log, and its line once START A PROGRAM has ended: "start a program …: STARTED". */
        const val POLLS_TAG = "MachinePolls"
        val START_LOG = Regex("^start a program .*: (\\w+)$")
        val STARTED = setOf(AutoStart.Result.STARTED.name, AutoStart.Result.DIRECT.name)

        /** Where LibraryStore keeps each folder's files. */
        const val LIBRARY_DIR = "disk_library"
        /** Reading a disk or a folder's checks, and the cards catching up. */
        const val READ_MS = 15_000L
        /** It gives up by itself after about 10 emulated seconds, once the disk has booted. */
        const val PROGRAM_START_MS = 60_000L
        const val POLL_MS = 250L
    }
}
