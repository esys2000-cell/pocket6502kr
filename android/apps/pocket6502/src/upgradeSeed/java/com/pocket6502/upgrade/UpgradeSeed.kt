package com.pocket6502.upgrade

import android.content.Context
import android.net.Uri
import android.util.Xml
import androidx.test.uiautomator.By
import androidx.documentfile.provider.DocumentFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocket6502.check.PromptDisk
import com.pocket6502.core.AppleModel
import com.pocket6502.core.GameBoot
import com.pocket6502.core.InputSelection
import com.pocket6502.core.MachineSpeeds
import com.pocket6502.core.SessionOnStart
import com.pocket6502.core.VideoMode
import com.pocket6502.custominput.BuiltInProfiles
import com.pocket6502.custominput.CustomInputProfileStore
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.GameBookmarkManager
import com.pocket6502.hints.HintId
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.roms.IigsRom
import com.pocket6502.roms.RomCatalog
import com.pocket6502.roms.RomRepository
import com.pocket6502.roms.RomValidationState
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.pocket6502.words.BuiltInWordList
import com.pocket6502.words.UserWordsStore
import com.pocket6502.words.WordListChoice
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.regex.Pattern

/**
 * Makes the data a 0.9.0 user has, with 0.9.0's own code: built into the
 * 0.9.0 release's checks by tools/build_upgrade_seed.sh, never into this
 * build's. tools/upgrade.bat runs it on 0.9.0 with the app's data cleared
 * (and the data the phone had moved to [BEFORE]), then installs this build
 * over it for [UpgradeCheck]. What it made is written down in [Seeded].
 *
 * The saves are of its own disks, put into the disk folder; the library's
 * IIgs ROM choice is made on [ROM_MARK_TITLE], one of the phone's games,
 * as check.bat's library checks use.
 */
@RunWith(AndroidJUnit4::class)
class UpgradeSeed {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val before = File(context.dataDir, BEFORE)

    @Test
    fun seed() {
        if (!before.isDirectory) throw TourError("no $BEFORE: run tools/upgrade.bat, not this check by itself")
        copyRoms()
        val tour = TourDriver(Seeded.dir(context))
        tour.prefs.diskFolderUri = diskFolder()
        val folder = tour.prefs.diskFolderUri!!
        val disks = plantDisks(folder)
        // Without the record UpgradeCheck never runs to take the disks out.
        runCatching { seedWith(tour, disks) }.onFailure { removeDisks(folder) }.getOrThrow()
    }

    private fun seedWith(tour: TourDriver, disks: Map<String, Disk>) {
        val saves = try {
            tour.makeSaves(disks)
        } finally {
            // Before the disks can be taken out: closing writes them back.
            tour.close()
        }
        val profiles = makeProfiles(tour)
        learnWord()
        settings(tour)
        flushSettings()
        Seeded(
            prefs = Seeded.prefsOf(context),
            files = Seeded.filesOf(context),
            saves = saves,
            profiles = profiles,
            disks = disks.keys.toList(),
            word = WORD,
            picturedDisk = FLOPPY_1,
            romMarkTitle = ROM_MARK_TITLE,
            romMark = IigsRom.ROM_01.label
        ).write(context)
    }

    /** The phone's ROMs, under the names 0.9.0 gives them, as its import leaves them. */
    private fun copyRoms() {
        val from = File(before, "files/roms")
        RomCatalog.specs.forEach { spec ->
            File(from, spec.canonicalName).takeIf { it.isFile }?.copyTo(File(RomRepository.cacheDir(context), spec.canonicalName), overwrite = true)
        }
        val valid = RomRepository.statuses(context).filter { it.state == RomValidationState.VALID }.map { it.spec.canonicalName }
        val needed = listOf(IigsRom.ROM_01.fileName, IigsRom.ROM_03.fileName)
        if (!valid.containsAll(needed)) throw TourError("the seed needs both IIgs ROMs; 0.9.0 reads only ${valid.joinToString()}")
    }

    /** The disk folder the phone had: the app still has its permission (it's the system's, not the app's data). */
    private fun diskFolder(): Uri {
        val prefs = File(before, "shared_prefs/disk_library.xml")
        val uri = prefs.takeIf { it.isFile }?.let { stringSetting(it, DISK_FOLDER_KEY) }?.let(Uri::parse)
            ?: throw TourError("the phone had no disk folder chosen")
        if (context.contentResolver.persistedUriPermissions.none { it.uri == uri && it.isWritePermission }) {
            throw TourError("the app can't write to the disk folder $uri")
        }
        return uri
    }

    private fun stringSetting(file: File, key: String): String? = file.inputStream().use { input ->
        val parser = Xml.newPullParser().apply { setInput(input, null) }
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "string" && parser.getAttributeValue(null, "name") == key) {
                return@use parser.nextText()
            }
        }
        null
    }

    private class Disk(val name: String, val uri: Uri)

    /** The seed's disks in the disk folder, replacing any a run that stopped halfway left. */
    private fun plantDisks(folder: Uri): Map<String, Disk> {
        val root = DocumentFile.fromTreeUri(context, folder) ?: throw TourError("the disk folder can't be opened")
        val floppy = PromptDisk.write(File(context.cacheDir, PromptDisk.FILE_NAME)).readBytes()
        return mapOf(FLOPPY_1 to floppy, FLOPPY_2 to floppy, HARD_DISK to ByteArray(HARD_DISK_BYTES)).mapValues { (name, bytes) ->
            root.findFile(name)?.delete()
            val file = root.createFile(MIME_TYPE, name) ?: throw TourError("couldn't add $name to the disk folder")
            if (file.name != name) throw TourError("the disk folder named $name ${file.name}")
            context.contentResolver.openOutputStream(file.uri, "wt")!!.use { it.write(bytes) }
            Disk(name, file.uri)
        }
    }

    /** A run that stopped halfway leaves no disks of the seed's in the disk folder. */
    private fun removeDisks(folder: Uri) {
        val root = DocumentFile.fromTreeUri(context, folder) ?: return
        listOf(FLOPPY_1, FLOPPY_2, HARD_DISK).forEach { root.findFile(it)?.delete() }
    }

    /**
     * [ROM_MARK_TITLE]'s page chooses ROM 01; then a save on one disk, on
     * two, on the hard disk alone, and on the IIgs on ROM 01, the first
     * disk's card getting a picture on the way.
     */
    private fun TourDriver.makeSaves(disks: Map<String, Disk>): List<Seeded.Save> {
        val floppy = disks.getValue(FLOPPY_1)
        val second = disks.getValue(FLOPPY_2)
        val hardDisk = disks.getValue(HARD_DISK)
        launch()
        // SET AS PICTURE needs the disk's card, and a game's page its folder's.
        openLibrary()
        buildCards()
        openFolder(IIGS_FOLDER)
        buildCards()
        openTitle(ROM_MARK_TITLE)
        tap(IigsRom.ROM_01.label)
        // The library covers the toolbar.
        tap("< ALL TITLES")
        tap("✕")
        boot(floppy, AppleModel.IIE_ENHANCED)
        setAsPicture()
        val saves = mutableListOf(save("one disk"))
        onEmulator { it.loadDiskFromUri(second.uri, second.name, DiskSlotManager.DRIVE_2, second.name) }
        waitFor("${second.name} in D2") { onEmulator { vm -> vm.state.value.currentDisk2Path } == second.name }
        saves += save("two disks")
        ejectAll()
        boot(hardDisk, AppleModel.IIE_ENHANCED, hard = true)
        saves += save("the hard disk")
        boot(floppy, AppleModel.IIGS, rom = IigsRom.ROM_01)
        saves += save("the IIgs on ROM 01")
        return saves
    }

    /** A new install has no title cards: BUILD, as the player does, until they're all read. */
    private fun TourDriver.buildCards() {
        val build = find(By.textStartsWith("BUILD"), BANNER_MS) ?: return
        build.click()
        waitFor("the title cards built", BUILD_MS) {
            find(By.textStartsWith("Reading your disks"), 0) == null && find(By.textStartsWith("BUILD"), 0) == null &&
                find(By.text(TITLE_COUNT), 0) != null
        }
    }

    private fun TourDriver.boot(disk: Disk, model: AppleModel, hard: Boolean = false, rom: IigsRom? = null) {
        onEmulator {
            it.bootDisk(GameBoot(
                uri = disk.uri.toString(), name = disk.name, folderPath = disk.name, hardDisk = hard,
                keepDrives = emptySet(), title = disk.name.substringBeforeLast('.'), gameDisks = setOf(disk.name),
                isIIgsGame = model == AppleModel.IIGS, iigsRom = rom
            ))
        }
        waitFor("${disk.name} running on the ${model.label}", BOOT_MS) {
            onEmulator { vm ->
                val state = vm.state.value
                state.emuRunning && state.appleModel == model &&
                    (if (hard) state.currentHdPath else state.currentDiskPath) == disk.name
            }
        }
        settle(if (model == AppleModel.IIGS) IIGS_START_MS else START_MS)
    }

    private fun TourDriver.setAsPicture() {
        val pictures = File(context.filesDir, PICTURES_DIR)
        val had = pictures.list().orEmpty().toSet()
        tap("GAME")
        tap("▣ SET AS PICTURE")
        waitFor("a picture for the card") { pictures.list().orEmpty().any { it !in had } }
    }

    /** GAME → ★ SAVE: the save it made, written down. */
    private fun TourDriver.save(what: String): Seeded.Save {
        val saves = GameBookmarkManager(context)
        val had = saves.getAll().mapTo(HashSet()) { it.id }
        tap("GAME")
        tap("★ SAVE")
        var made: GameBookmark? = null
        waitFor("a save of $what") {
            made = saves.getAll().singleOrNull { it.id !in had }
            made != null
        }
        val save = made!!
        return Seeded.Save(
            id = save.id, what = what, model = save.appleModelId ?: throw TourError("the save of $what has no model"),
            media = listOfNotNull(
                save.diskName.takeIf { it.isNotEmpty() }?.let { DiskSlotManager.DRIVE_1 to it },
                save.disk2Name?.let { DiskSlotManager.DRIVE_2 to it },
                save.hdName?.let { DiskSlotManager.DRIVE_HD to it }
            ).toMap(),
            rom = save.iigsRom
        )
    }

    private fun TourDriver.waitFor(what: String, timeoutMs: Long = STATE_MS, ready: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!ready()) {
            if (System.currentTimeMillis() >= deadline) throw TourError("not $what within ${timeoutMs / 1000} s (on screen: ${textsOnScreen()})")
            settle(POLL_MS)
        }
    }

    /** A copy of a built-in profile saved as the player's own, active, for the IIe and the IIgs; the IIgs's one shared. */
    private fun makeProfiles(tour: TourDriver): List<Seeded.Profile> =
        listOf(AppleKeyboardFamily.APPLE_IIE, AppleKeyboardFamily.APPLE_IIGS).map { family ->
            val builtIn = BuiltInProfiles.list(context, family).firstOrNull() ?: throw TourError("no built-in ${family.name} profile")
            val profile = builtIn.copy(id = "upgrade-${family.name.lowercase()}", name = "Upgrade ${family.name}")
            CustomInputProfileStore.save(context, family, profile).getOrThrow()
            tour.prefs.setActiveCustomProfileId(family, profile.id)
            if (family == AppleKeyboardFamily.APPLE_IIGS) {
                Seeded.exportFile(context).writeText(CustomInputProfileStore.encodeExport(family, profile).toString(2))
            }
            Seeded.Profile(family.name, profile.id, profile.name)
        }

    /** As WORDS learns one sent: then read back as 0.9.0 reads it. */
    private fun learnWord() {
        val words = UserWordsStore.inAppFiles(context.filesDir)
        words.save(words.load().used(WORD))
        if (WORD !in words.load().saved) throw TourError("0.9.0 doesn't read back the word $WORD")
    }

    /** [Seeded.Settings], and the rest each off its default too. */
    private fun settings(tour: TourDriver) = tour.prefs.apply {
        appleModelId = AppleModel.IIGS.nativeId
        appleIIModel = AppleModel.II_PLUS
        videoModeIndex = VideoMode.AMBER.nativeIndex
        setSpeedPercent(MachineSpeeds.APPLE_II, Seeded.Settings.SPEED_II)
        setSpeedPercent(MachineSpeeds.APPLE_IIGS, Seeded.Settings.SPEED_IIGS)
        speakerVolumePercent = Seeded.Settings.SPEAKER_VOLUME
        mockingboardVolumePercent = Seeded.Settings.SOUND_CARD_VOLUME
        hapticsEnabled = true
        hapticStrengthPercent = Seeded.Settings.HAPTIC_STRENGTH
        hapticLengthMs = Seeded.Settings.HAPTIC_LENGTH_MS
        hintsEnabled = true
        hintsSeen = hintsSeen + HintId.entries.take(Seeded.Settings.HINTS_SEEN).map { it.key }
        sessionOnStart = SessionOnStart.CONTINUE
        inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
        setWordLists(AppleKeyboardFamily.APPLE_IIE, WordListChoice(setOf(BuiltInWordList.ENGLISH, BuiltInWordList.DOS33)))
    }

    /** PreferencesManager writes in the background (apply); a commit waits for those writes before its own. */
    private fun flushSettings() {
        Seeded.prefsOf(context).keys.forEach { name ->
            if (!context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().commit()) throw TourError("settings $name weren't written")
        }
    }

    companion object {
        /** Where tools/upgrade.bat moved the phone's own data to (the backup it restores is on the PC). */
        const val BEFORE = "upgrade_before"
        /** PreferencesManager's disk folder, then as now. */
        private const val DISK_FOLDER_KEY = "disk_folder_uri"
        private const val PICTURES_DIR = "disk_library/pictures"
        private const val MIME_TYPE = "application/octet-stream"

        const val FLOPPY_1 = "pocket6502-upgrade-1.dsk"
        const val FLOPPY_2 = "pocket6502-upgrade-2.dsk"
        const val HARD_DISK = "pocket6502-upgrade.hdv"
        private const val HARD_DISK_BYTES = 1600 * 512

        const val ROM_MARK_TITLE = "Alien Mind"
        private const val IIGS_FOLDER = "IIgs"
        /** WORDS keeps words of lower-case letters only (UserWords.isWord). */
        const val WORD = "plugh"

        private const val BOOT_MS = 45_000L
        private const val BANNER_MS = 5_000L
        private const val BUILD_MS = 180_000L
        /** The library's title count: "1 TITLE", "28 TITLES", "9999+ TITLES". */
        private val TITLE_COUNT = Pattern.compile("\\d+\\+? TITLES?")
        private const val STATE_MS = 10_000L
        private const val POLL_MS = 250L
        /** PromptDisk reaches BASIC's prompt within these. */
        private const val START_MS = 3_000L
        private const val IIGS_START_MS = 10_000L
    }
}
