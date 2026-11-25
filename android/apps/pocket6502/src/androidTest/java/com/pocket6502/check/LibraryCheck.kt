package com.pocket6502.check

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import com.pocket6502.apple.core.AppleLibrary
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleSlots
import com.pocket6502.apple.core.AutoStart
import com.pocket6502.apple.core.IigsRom
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.library.DiskBrowserViewModel
import com.rainbowdev.pocket.library.EditsCodec
import com.rainbowdev.pocket.library.MachineReaders
import com.rainbowdev.pocket.media.DiskDocument
import com.rainbowdev.pocket.media.DiskFolder
import com.rainbowdev.pocket.media.child
import com.rainbowdev.pocket.media.folderAt
import java.io.File
import java.util.Locale
import java.util.regex.Pattern
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The disk library as the user drives it, on the phone (tools/check.bat
 * app): cards, game pages, START A PROGRAM and PROGRAMS ON DISK. Unlike
 * [AppCheck] it needs games in the phone's disk folder, the ones
 * screenshots.bat uses too: [IIGS_GAME] and [DAMAGED_GAME] in its
 * [IIGS_FOLDER] subfolder, and [COMPILATION].
 *
 * One check adds a disk of its own to the disk folder while it runs
 * ([GsosDisk]) and deletes it after; the library then offers UPDATE once.
 * Another adds a folder of its own ([CHECK_FOLDER]), renames and deletes it.
 * check.bat backs up the app's data first and puts it back after, as for [AppCheck].
 */
@RunWith(AndroidJUnit4::class)
class LibraryCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    /** A IIgs game's card has the IIgs tag, and its page's ROM drum says what AUTO starts and keeps a ROM chosen there. */
    @Test
    fun aIigsGamesCardHasItsTagAndItsPageTheRomRow() = app.check {
        CheckRoms.assumeEveryChoice(AppleModel.IIGS)
        launch()
        ejectAll()
        val card = card(IIGS_GAME, folder = IIGS_FOLDER)
        if (!card.hasObject(By.text(IIGS_TAG))) throw TourError("$IIGS_GAME's card has no $IIGS_TAG tag")
        card.click()
        waitFor("< ALL TITLES")
        // The line saying what BOOT starts it on opens the drums.
        tap("ROM")
        waitFor(STARTS_ON_TITLE)
        // From AUTO, whatever this phone had chosen.
        turnDrum("ROM", "AUTO")
        waitFor(AUTO_ROM_01)
        val before = romChoices()
        turnDrum("ROM", IigsRom.ROM_03.label)
        waitUntilGone(AUTO_ROM_01)
        waitForRomChoices("ROM ${IigsRom.ROM_03.label} kept for $IIGS_GAME") { now ->
            (now - before).map { it.label } == listOf(IigsRom.ROM_03.label)
        }
        turnDrum("ROM", "AUTO")
        waitFor(AUTO_ROM_01)
        waitForRomChoices("AUTO kept for $IIGS_GAME") { it == before }
    }

    /**
     * A IIgs disk the catalog doesn't know gets its tag once UPDATE has
     * looked at what's on it, and keeps it when the folder's file says so the
     * way 0.9.0 wrote it.
     */
    @Test
    fun aDiskTheCatalogDoesntKnowGetsAndKeepsItsIigsTag() = app.check {
        val planted = plantDisk(GsosDisk.FILE_NAME, GsosDisk.bytes())
        try {
            launch()
            openLibrary()
            tap("UPDATE")
            openTitle(GsosDisk.FILE_STEM)
            waitForTag(GsosDisk.FILE_STEM)
            close()
            Saved090.rewriteIigsCheck(checkContext, GsosDisk.FILE_NAME)
            launch()
            waitForTag(GsosDisk.FILE_STEM)
        } finally {
            planted.delete()
        }
    }

    /** START A PROGRAM lists a compilation's programs, and starts the one picked: the machine says it started it. */
    @Test
    fun startAProgramStartsAProgramOfACompilation() = app.check {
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
    fun programsOnDiskListsWhatsOnTheDisk() = app.check {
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
    fun aDamagedDisksPageSaysItWontStart() = app.check {
        launch()
        ejectAll()
        openTitle(DAMAGED_GAME, folder = IIGS_FOLDER)
        if (find(By.textContains(DAMAGED_NOTE), READ_MS) == null) {
            throw TourError("$DAMAGED_GAME's page doesn't say it's damaged (on screen: ${textsOnScreen()})")
        }
    }

    /** A game page's drive buttons put its disk in and, lit, take it out; the drive panel's ⏏ takes it out too. */
    @Test
    fun aGamePagesDriveButtonsPutItsDiskInAndTakeItOut() = app.check {
        launch()
        ejectAll()
        openTitle(COMPILATION)
        pageButton("D2").click()
        val disk = waitForADiskIn(AppleSlots.D2)
        pageButton("D2").click()
        waitForState("D2 empty after its lit button") { it.drives.diskIn(AppleSlots.D2.id) == null }
        pageButton("D1").click()
        waitForState("$disk in D1") { it.drives.diskIn(AppleSlots.D1.id) == disk }
        drivePanelEject("D1").click()
        waitForState("D1 empty after its ⏏") { it.drives.diskIn(AppleSlots.D1.id) == null }
    }

    /** In the file list, a drive row tapped is where the next disk tapped goes. */
    @Test
    fun theFileListPutsADiskInTheDriveTapped() = app.check {
        launch()
        ejectAll()
        val disk = compilationDisk()
        ejectAll()
        tap("< ALL TITLES")
        tap(LIST)
        drivePanelRow("D2").click()
        settle()
        // The list shows names without their extension.
        val row = fileListRow(By.clickable(true).hasDescendant(By.text(disk.substringBeforeLast('.'))), panelText = "DRIVES")
            ?: throw TourError("no $disk in the file list (on screen: ${textsOnScreen()})")
        row.click()
        waitForState("$disk in D2, not D1") { it.drives.diskIn(AppleSlots.D2.id) == disk && it.drives.diskIn(AppleSlots.D1.id) == null }
    }

    /** A program added in PROGRAMS ON DISK and saved is still on the card after the app starts again. */
    @Test
    fun programsOnDiskEditsAreKeptAfterARestart() = app.check {
        launch()
        ejectAll()
        val before = openProgramsOnDisk()
        // The program names' boxes hold their names; the add box is the empty one (its placeholder isn't its text).
        val box = findAllNow(By.clazz(EDIT_TEXT)).lastOrNull { it.text.isNullOrEmpty() || it.text == ADD_PLACEHOLDER }
            ?: throw TourError("no \"$ADD_PLACEHOLDER\" box (on screen: ${textsOnScreen()})")
        box.text = CHECK_PROGRAM
        tap("ADD")
        if (programsListed() != before + 1) throw TourError("ADD didn't list $CHECK_PROGRAM (${programsListed()} listed, $before before)")
        tap("SAVE")
        close()

        launch()
        ejectAll()
        if (openProgramsOnDisk() != before + 1) throw TourError("after a restart, the card lists ${programsListed()} programs, not ${before + 1}")
        val name = programBox(CHECK_PROGRAM)
        // Taken off again, so the card is as it was.
        findAllNow(By.text("✕")).firstOrNull { it.visibleBounds.centerY() in name.visibleBounds.top..name.visibleBounds.bottom }
            ?.click() ?: throw TourError("no ✕ on $CHECK_PROGRAM's row")
        settle()
        tap("SAVE")
    }

    /** D1 on the toolbar, holding a disk from the folder: its quick swap puts the disk picked in D1. */
    @Test
    fun quickSwapPutsTheDiskPickedInTheDrive() = app.check {
        launch()
        ejectAll()
        val disk = compilationDisk()
        tap("< ALL TITLES")
        tap(CLOSE)
        tap("D1")
        val inDrive = find(By.clickable(true).hasDescendant(By.text(IN_DRIVE)))
            ?: throw TourError("D1's quick swap didn't open (on screen: ${textsOnScreen()})")
        val other = inDrive.parent?.children.orEmpty()
            .filter { it.isClickable && !it.hasObject(By.text(IN_DRIVE)) }
            .firstOrNull { item -> QUICK_SWAP_ROWS.none { item.hasObject(By.text(it)) } }
            ?: throw TourError("D1's quick swap offers no disk but $disk (on screen: ${textsOnScreen()})")
        val name = other.findObject(By.text(Pattern.compile(".+"))).text
        other.click()
        waitForState("$name in D1 after the quick swap") { it.drives.diskIn(AppleSlots.D1.id) == name }
    }

    /** SAVES → SET AS PICTURE, the game in D1 from the library running: the screen is saved as its card's picture. */
    @Test
    fun setAsPictureSavesTheScreenAsTheCardsPicture() = app.check {
        launch()
        ejectAll()
        compilationDisk()
        tap("< ALL TITLES")
        tap(CLOSE)
        systemMenu("RESET")
        waitForState("$COMPILATION running", BOOT_MS) { it.machine.emuRunning }
        val before = pictures()
        tap("SAVES")
        tap(SET_AS_PICTURE)
        waitUntil("a picture saved by $SET_AS_PICTURE", READ_MS) {
            pictures().any { (path, stamp) -> before[path] != stamp }
        }
    }

    /**
     * The file list's RENAME and DELETE, on a folder of the check's own
     * holding [CHECK_DISK]: renamed, it keeps its disk; while that disk is
     * in D1 it isn't deleted; deleted, it goes with its disk.
     */
    @Test
    fun theFileListRenamesAFolderAndDeletesIt() = app.check {
        launch()
        ejectAll()
        val disks = writableDiskFolder()
        fun inDiskFolder(name: String): DiskDocument? = disks.child(disks.rootId, name)
        try {
            plantCheckFolder(disks)
            openLibrary()
            tap(LIST)
            listRow(CHECK_FOLDER).longClick()
            waitFor("1 SELECTED")
            tap("RENAME")
            val box = find(By.clazz(EDIT_TEXT)) ?: throw TourError("RENAME has no name box (on screen: ${textsOnScreen()})")
            box.text = RENAMED_FOLDER
            tap("SAVE")
            waitUntil("$CHECK_FOLDER renamed $RENAMED_FOLDER, its disk with it", READ_MS) {
                inDiskFolder(CHECK_FOLDER) == null &&
                    disks.folderAt(listOf(RENAMED_FOLDER))?.let { disks.child(it, CHECK_DISK) } != null
            }

            listRow(RENAMED_FOLDER).click()
            listRow(CHECK_DISK.substringBeforeLast('.')).click()
            waitForState("$CHECK_DISK in D1") { it.drives.diskIn(AppleSlots.D1.id) == CHECK_DISK }
            tap("..")
            listRow(RENAMED_FOLDER).longClick()
            tap("DELETE")
            tapButton("DELETE")
            waitFor("$RENAMED_FOLDER holds $CHECK_DISK, which is in D1. Eject it first.")
            tapButton("OK")
            if (inDiskFolder(RENAMED_FOLDER) == null) throw TourError("$RENAMED_FOLDER was deleted with its disk in D1")

            // Still selected after the refusal.
            ejectAll()
            tap("DELETE")
            tapButton("DELETE")
            waitUntil("$RENAMED_FOLDER deleted", READ_MS) { inDiskFolder(RENAMED_FOLDER) == null }
        } finally {
            ejectAll()
            removeCheckFolders(disks)
        }
    }

    /**
     * SET FOLDER: the folder picked, the library lists it. The picker is the
     * phone's own, so the check starts from what it returns: the phone's
     * disk folder, which the app may read already, handed to the library as
     * the picker's answer is.
     */
    @Test
    fun aDiskFolderPickedIsListed() = app.check {
        val folder = settings.diskFolder.diskFolderUri ?: throw TourError("this phone has no disk folder chosen")
        try {
            launch { diskFolder.diskFolderUri = null }
            tap("LIBRARY")
            waitFor("No folder set")
            onViewModel(DiskBrowserViewModel::class.java) { it.folderPicked(folder) }
            waitFor("✓ Folder set")
            if (settings.diskFolder.diskFolderUri != folder) throw TourError("the folder picked wasn't kept (${settings.diskFolder.diskFolderUri})")
            card(COMPILATION)
        } finally {
            settings.diskFolder.diskFolderUri = folder
        }
    }

    // --- Steps ---

    /** [CHECK_FOLDER] in [disks], holding a blank [CHECK_DISK]; any left by a run that stopped halfway goes first. */
    private fun plantCheckFolder(disks: DiskFolder) {
        removeCheckFolders(disks)
        val folder = disks.createFolder(disks.rootId, CHECK_FOLDER) ?: throw TourError("couldn't add $CHECK_FOLDER to the disk folder")
        val disk = disks.createFile(folder, CHECK_DISK) ?: throw TourError("couldn't add $CHECK_DISK to $CHECK_FOLDER")
        disks.openTruncating(disk).use { it.write(ByteArray(BLANK_DISK_BYTES)) }
    }

    /** [CHECK_FOLDER] and [RENAMED_FOLDER], with what's in them, out of [disks]. */
    private fun removeCheckFolders(disks: DiskFolder) {
        for (name in listOf(CHECK_FOLDER, RENAMED_FOLDER)) disks.child(disks.rootId, name)?.let { disks.delete(it.documentId) }
    }

    /** The file list's row showing [name], scrolled to if need be. */
    private fun TourDriver.listRow(name: String): UiObject2 =
        fileListRow(By.text(name), panelText = "DRIVES")
            ?: throw TourError("no $name in the file list (on screen: ${textsOnScreen()})")

    /** Each picture the library keeps, with when it was last written and its size. */
    private fun pictures(): Map<String, Pair<Long, Long>> =
        File(checkContext.filesDir, PICTURES_DIR).walkTopDown().filter { it.isFile }
            .associate { it.path to (it.lastModified() to it.length()) }

    /** The library's game page button labelled [label]: right of the drive panel, which shows D1 and D2 too. */
    private fun TourDriver.pageButton(label: String): UiObject2 {
        val pageLeft = find(By.text("< ALL TITLES"))?.visibleBounds?.left
            ?: throw TourError("no game page open (on screen: ${textsOnScreen()})")
        return findAllNow(By.text(label)).firstOrNull { it.visibleBounds.left >= pageLeft }
            ?: throw TourError("no $label button on the page (on screen: ${textsOnScreen()})")
    }

    /** The drive panel's row for [label] (D1, D2): in the file list, tapping it makes it the target drive. */
    private fun TourDriver.drivePanelRow(label: String): UiObject2 =
        findAllNow(By.clickable(true).hasDescendant(By.text(label)))
            .minByOrNull { it.visibleBounds.width() * it.visibleBounds.height() }
            ?: throw TourError("no $label row in the drive panel (on screen: ${textsOnScreen()})")

    /** The ⏏ on the drive panel's [label] row: level with its label, left of the page. */
    private fun TourDriver.drivePanelEject(label: String): UiObject2 {
        val pageLeft = find(By.text("< ALL TITLES"))?.visibleBounds?.left ?: Int.MAX_VALUE
        val row = findAllNow(By.text(label)).firstOrNull { it.visibleBounds.right < pageLeft }?.visibleBounds
            ?: throw TourError("no $label row in the drive panel (on screen: ${textsOnScreen()})")
        return findAllNow(By.text("⏏")).firstOrNull { it.visibleBounds.centerY() in row.top..row.bottom }
            ?: throw TourError("the drive panel's $label row has no ⏏ (on screen: ${textsOnScreen()})")
    }

    /** The disk that just went in [drive], once it has: its file name. */
    private fun TourDriver.waitForADiskIn(drive: MediaSlot): String {
        waitForState("a disk in ${drive.label}") { it.drives.diskIn(drive.id) != null }
        return state().drives.diskIn(drive.id)!!
    }

    /** [COMPILATION]'s page, its disk put in D1 there: the disk's file name (the page stays open). */
    private fun TourDriver.compilationDisk(): String {
        openTitle(COMPILATION)
        pageButton("D1").click()
        return waitForADiskIn(AppleSlots.D1)
    }

    /** [COMPILATION]'s PROGRAMS ON DISK, its disk read: how many programs the card lists. */
    private fun TourDriver.openProgramsOnDisk(): Int {
        openTitle(COMPILATION)
        tap("PROGRAMS ON DISK")
        find(By.text(ON_THE_DISK), READ_MS) ?: throw TourError("the disk wasn't read (on screen: ${textsOnScreen()})")
        return programsListed()
    }

    /** The count in PROGRAMS ON DISK's ON THE CARD (n). */
    private fun TourDriver.programsListed(): Int {
        val header = find(By.text(ON_THE_CARD)) ?: throw TourError("no ON THE CARD header (on screen: ${textsOnScreen()})")
        return ON_THE_CARD.matcher(header.text).run { if (matches()) group(1).toInt() else -1 }
    }

    /** PROGRAMS ON DISK's name box holding [program], scrolled to. */
    private fun TourDriver.programBox(program: String): UiObject2 {
        val selector = By.clazz(EDIT_TEXT).text(program)
        return find(selector, timeoutMs = 0)
            ?: listHolding(ON_THE_CARD_PREFIX).let { scrollTo(selector, it) }
            ?: throw TourError("no $program on the card (on screen: ${textsOnScreen()})")
    }


    /** [title]'s card shows the IIgs tag within [READ_MS]. */
    private fun TourDriver.waitForTag(title: String) =
        waitUntil("$title's card with its $IIGS_TAG tag", READ_MS) { card(title).hasObject(By.text(IIGS_TAG)) }

    private fun TourDriver.waitUntilGone(text: String) =
        waitUntil("\"$text\" gone from the screen", READ_MS, seen = { "on screen: ${textsOnScreen()}" }) { !has(text, timeoutMs = 0) }

    /** A card's ROM chosen on its page, in the library's edits of one folder. */
    private data class RomChoice(val editsFile: String, val gameId: String, val label: String)

    /** The Apple's disk readers as the library has every machine's: what its edits are read with. */
    private val appleReaders = MachineReaders(listOf(MachineReaders.Family(AppleModel.CATALOG.groups, AppleLibrary.readers)))

    /** Every card's ROM chosen, as the library keeps them. */
    private fun romChoices(): Set<RomChoice> =
        File(checkContext.filesDir, LIBRARY_DIR).listFiles { f -> f.name.endsWith(".edits.json") }.orEmpty()
            .flatMapTo(HashSet()) { file ->
                EditsCodec(appleReaders).decode(file.readText()).choices
                    .mapNotNull { (id, chosen) -> chosen.rom?.let { label -> RomChoice(file.name, id, label) } }
            }

    /** The edits are saved in the background: waits until [ready] says the kept choices are [what]. */
    private fun TourDriver.waitForRomChoices(what: String, ready: (Set<RomChoice>) -> Boolean) =
        waitUntil(what, READ_MS, seen = { "kept: ${romChoices()}" }) { ready(romChoices()) }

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

        val IIGS_TAG = AppleModel.IIGS_GROUP.tag
        val AUTO_ROM_01 = "AUTO starts it on ${IigsRom.ROM_01.title}, the only ROM it runs on"
        const val STARTS_ON_TITLE = "BOOT STARTS IT ON"
        const val DAMAGED_NOTE = "its .2mg header is written backwards"
        val ON_THE_DISK: Pattern = Pattern.compile("ON THE DISK \\((\\d+)\\)")
        const val ON_THE_CARD_PREFIX = "ON THE CARD"
        val ON_THE_CARD: Pattern = Pattern.compile("ON THE CARD \\((\\d+)\\)")
        const val ADD_PLACEHOLDER = "Add a program…"
        /** The file list check's own folder, its name after RENAME, and its disk: names a user's disk folder won't have. */
        const val CHECK_FOLDER = "pocketcheckdir"
        const val RENAMED_FOLDER = "pocketcheckdir2"
        const val CHECK_DISK = "pocketcheckdisk.dsk"
        /** A 5.25" disk's size. */
        const val BLANK_DISK_BYTES = 143_360
        /** A program no catalog lists, added by the check and taken off again. */
        const val CHECK_PROGRAM = "POCKETCHECK"
        const val EDIT_TEXT = "android.widget.EditText"
        /** The library's list view, from its grid. */
        const val LIST = "☰ LIST"
        /** The library's ✕, closing it. */
        const val CLOSE = "✕"
        const val IN_DRIVE = "IN DRIVE"
        /** The quick swap menu's rows that aren't disks. */
        val QUICK_SWAP_ROWS = listOf("WRITE PROTECT", "BROWSE FILES")

        /** MachinePolls' log, and its line once START A PROGRAM has ended: "start a program …: STARTED". */
        const val POLLS_TAG = "MachinePolls"
        val START_LOG = Regex("^start a program .*: (\\w+)$")
        val STARTED = setOf(AutoStart.Result.STARTED.name, AutoStart.Result.DIRECT.name)

        /** Where LibraryStore keeps each folder's files. */
        const val LIBRARY_DIR = "disk_library"
        /** Where the library keeps the cards' pictures (GamePictures). */
        const val PICTURES_DIR = "$LIBRARY_DIR/pictures"
        const val SET_AS_PICTURE = "▣ SET AS PICTURE"
        /** Reading a disk or a folder's checks, and the cards catching up. */
        const val READ_MS = 15_000L
        /** It gives up by itself after about 10 emulated seconds, once the disk has booted. */
        const val PROGRAM_START_MS = 60_000L
    }
}
