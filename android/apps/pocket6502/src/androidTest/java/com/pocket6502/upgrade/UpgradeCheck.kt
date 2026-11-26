package com.pocket6502.upgrade

import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pocket6502.BuildConfig
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleRoms
import com.pocket6502.apple.core.AppleSpeeds
import com.pocket6502.apple.core.VideoMode
import com.pocket6502.apple.input.AppleKeyboardFamily
import com.pocket6502.check.AppCheck
import com.pocket6502.check.checkContext
import com.pocket6502.check.waitForState
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.pocket6502.screenshots.appSaves
import com.rainbowdev.pocket.controls.CustomInputProfileStore
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.settings.SettingsMigrations
import com.rainbowdev.pocket.input.InputMode
import com.rainbowdev.pocket.library.GamePictures
import com.rainbowdev.pocket.library.LibraryStore
import com.rainbowdev.pocket.roms.RomRepository
import com.rainbowdev.pocket.roms.RomValidationState
import com.rainbowdev.pocket.saves.GameBookmark
import com.rainbowdev.pocket.saves.SaveStateDisks
import com.rainbowdev.pocket.saves.SessionOnStart
import com.rainbowdev.pocket.ui.PocketApplication
import com.rainbowdev.pocket.words.UserWordsStore
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * This build installed over what 0.9.0 stored (SHARED_MODULES_DESIGN.md
 * section 6): run by tools/upgrade.bat after UpgradeSeed made it, never by
 * check.bat (it's in its own package). Each row of the section's table is
 * checked, and every row that fails is reported, not just the first.
 */
@RunWith(AndroidJUnit4::class)
class UpgradeCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    private val seeded by lazy { Seeded.read(checkContext) }
    private val problems = mutableListOf<String>()

    private fun row(name: String, check: () -> Unit) {
        runCatching(check).onFailure { problems += "$name: ${it.message}" }
    }

    @Test
    fun whatTheSeedStoredReadsAsBefore() = app.check {
        try {
            // Before anything opens: the app starting must have changed nothing but the version it records.
            row("stored as 0.9.0 left it") { storedAsLeft() }
            row("settings") { settings() }
            row("custom profiles") { profiles() }
            row("profile export") { profileExport() }
            row("hints seen") { hintsSeen() }
            row("words") { words() }
            row("ROMs") { roms() }
            row("library") { library() }
            row("FileProvider") { fileProvider() }
            row("save states") { saves() }
        } finally {
            close()
            takeDisksOut()
        }
        if (problems.isNotEmpty()) throw AssertionError(problems.joinToString("\n", "${problems.size} rows differ:\n"))
    }

    /**
     * Every setting and every file as 0.9.0 left them, the settings migrations' version among them,
     * but for the last app version that ran: the app records its own as it starts.
     */
    private fun storedAsLeft() {
        val settings = { prefs: Map<String, Map<String, Any>> ->
            prefs.flatMap { (file, values) -> values.map { (key, value) -> "$file/$key" to value } }.toMap()
        }
        val expected = settings(seeded.prefs) +
            ("${SettingsMigrations.META_FILE}/${SettingsMigrations.LAST_APP_VERSION_KEY}" to BuildConfig.VERSION_NAME)
        val differences = differences("setting", expected, settings(Seeded.prefsOf(checkContext))) { was, now -> ": $was → $now" } +
            differences("file", seeded.files, Seeded.filesOf(checkContext)) { _, _ -> " changed" }
        if (differences.isNotEmpty()) throw TourError(differences.joinToString("; "))
    }

    private fun differences(what: String, was: Map<String, Any>, now: Map<String, Any>, change: (Any, Any) -> String): List<String> =
        (was.keys + now.keys).sorted().mapNotNull { key ->
            val before = was[key]
            val after = now[key]
            when {
                after == null -> "$what $key gone"
                before == null -> "$what $key added"
                before != after -> "$what $key" + change(before, after)
                else -> null
            }
        }

    private fun TourDriver.settings() {
        val wrong = listOfNotNull(
            mismatch("model", AppleModel.IIGS.storedId, settings.machine.modelId),
            mismatch("Apple II family model (settings step 7)", AppleModel.II_PLUS.storedId, settings.machine.lastModelId(AppleModel.FAMILY)),
            mismatch("II / IIe video mode", VideoMode.AMBER, settings.machine.videoMode(VideoMode.MODES)),
            mismatch("II / IIe speed", Seeded.Settings.SPEED_II, settings.machine.speedPercent(AppleSpeeds.II)),
            mismatch("IIgs speed", Seeded.Settings.SPEED_IIGS, settings.machine.speedPercent(AppleSpeeds.IIGS)),
            mismatch("speaker volume", Seeded.Settings.SPEAKER_VOLUME, settings.machine.speakerVolumePercent),
            mismatch("Mockingboard volume", Seeded.Settings.SOUND_CARD_VOLUME, settings.machine.soundCardVolumePercent),
            mismatch("haptics", true, settings.haptics.enabled),
            mismatch("haptic strength", Seeded.Settings.HAPTIC_STRENGTH, settings.haptics.strengthPercent),
            mismatch("haptic length", Seeded.Settings.HAPTIC_LENGTH_MS, settings.haptics.lengthMs),
            mismatch("hints", true, settings.hints.enabled),
            mismatch("last session on start", SessionOnStart.CONTINUE, settings.session.mode),
            mismatch("input", InputMode.TOUCHSCREEN, settings.input.inputSelection.mode),
            mismatch("IIe's word lists", "english,dos33", settings.wordLists.wordLists(AppleKeyboardFamily.APPLE_IIE)),
            mismatch("disk folder", seeded.prefs["disk_library"]?.get("disk_folder_uri"), settings.diskFolder.diskFolderUri?.toString())
        )
        if (wrong.isNotEmpty()) throw TourError(wrong.joinToString("; "))
    }

    private fun mismatch(what: String, expected: Any?, actual: Any?): String? =
        if (expected == actual) null else "$what is $actual, not $expected"

    private fun TourDriver.profiles() {
        for (profile in seeded.profiles) {
            val family = AppleKeyboardFamily.valueOf(profile.family)
            val found = CustomInputProfileStore.list(checkContext, family).getOrThrow().profiles.firstOrNull { it.id == profile.id }
                ?: throw TourError("no ${profile.id} in ${profile.family}'s profiles")
            if (found.name != profile.name) throw TourError("${profile.id} is named ${found.name}, not ${profile.name}")
            if (settings.controls.activeCustomProfileId(family) != profile.id) throw TourError("${profile.family}'s active profile is ${settings.controls.activeCustomProfileId(family)}")
        }
    }

    /** The file 0.9.0's share sheet made imports as the profile it was. */
    private fun profileExport() {
        val shared = seeded.profiles.single { it.family == AppleKeyboardFamily.APPLE_IIGS.name }
        val (family, profile) = CustomInputProfileStore.parseExport(Seeded.exportFile(checkContext).readText(), AppleModel.CATALOG.keyboards)
        if (family != AppleKeyboardFamily.APPLE_IIGS || profile.name != shared.name) {
            throw TourError("it imports as ${profile.name} for ${family.id}, not ${shared.name} for ${shared.family}")
        }
    }

    private fun TourDriver.hintsSeen() {
        val stored = seeded.prefs["input_system"]?.get("hints_seen") as? Set<*> ?: throw TourError("0.9.0 stored none")
        if (stored.size < Seeded.Settings.HINTS_SEEN) throw TourError("0.9.0 stored only $stored")
        if (settings.hints.seen != stored) throw TourError("${settings.hints.seen}, not $stored")
    }

    private fun words() {
        val saved = UserWordsStore.inAppFiles(checkContext.filesDir).load().saved
        if (seeded.word !in saved) throw TourError("${seeded.word} isn't among $saved")
    }

    /** Every ROM 0.9.0 kept still reads as good. */
    private fun roms() {
        val kept = seeded.files.keys.filter { it.startsWith("roms/") }.map { it.removePrefix("roms/") }
        if (kept.isEmpty()) throw TourError("0.9.0 kept no ROMs")
        val statuses = RomRepository(checkContext, AppleRoms.catalog).statuses().associate { it.spec.canonicalName to it.state }
        val bad = kept.filter { statuses[it] != RomValidationState.VALID }.map { "$it is ${statuses[it]}" }
        if (bad.isNotEmpty()) throw TourError(bad.joinToString("; "))
    }

    /** The picture SET AS PICTURE gave the seed's disk's card, and the ROM the IIgs game's page chose. */
    private fun TourDriver.library() {
        val tree = settings.diskFolder.diskFolderUri ?: throw TourError("no disk folder")
        val machines = (checkContext.applicationContext as PocketApplication).machines
        val store = LibraryStore(checkContext, machines.librarySnapshots, machines.programs)
        val rootKey = folderKey(tree, DocumentsContract.getTreeDocumentId(tree))
        val cardId = store.edits(rootKey).cards[seeded.picturedDisk.lowercase()]
            ?: throw TourError("no card kept for ${seeded.picturedDisk}")
        if (!GamePictures.file(checkContext, rootKey, cardId).isFile) throw TourError("no picture for ${seeded.picturedDisk}'s card")
        val iigs = DocumentFile.fromTreeUri(checkContext, tree)?.findFile(IIGS_FOLDER) ?: throw TourError("no $IIGS_FOLDER folder")
        val roms = store.edits(folderKey(tree, DocumentsContract.getDocumentId(iigs.uri))).choices.values.mapNotNull { it.rom }
        if (roms != listOf(seeded.romMark)) throw TourError("$IIGS_FOLDER's ROM choices are $roms, not ${seeded.romMarkTitle} on ${seeded.romMark}")
    }

    /** GameLibrary's key for a folder of the disk folder. */
    private fun folderKey(tree: Uri, documentId: String) = "$tree|$documentId"

    private fun fileProvider() {
        val authority = "${checkContext.packageName}.fileprovider"
        checkContext.packageManager.resolveContentProvider(authority, 0) ?: throw TourError("no provider $authority")
    }

    /**
     * Each save as 0.9.0 made it, then loaded: its machine and each drive's
     * disk back. Then ★ SAVE writes the list again, in this build's form
     * (the one rewrite), and each still reads as it was.
     */
    private fun TourDriver.saves() {
        seeded.saves.forEach(::readsAsSaved)
        launch()
        for (save in seeded.saves) {
            val bookmark = stored(save)
            val vm = onEmulator { it }
            when (val check = runBlocking { vm.saveStates.prepareLaunch(bookmark) }) {
                SaveStateDisks.Check.Ready -> onEmulator { it.saveStates.launch(bookmark, allowRollback = false) }
                else -> throw TourError("the save of ${save.what} doesn't load: $check")
            }
            waitForState("the save of ${save.what} running", BOOT_MS) { state ->
                state.machine.emuRunning && state.machine.model.storedId == save.model &&
                    save.media.all { (slot, name) -> state.drives.diskIn(SlotId(slot)) == name }
            }
        }
        val count = appSaves(checkContext).getAll().size
        tap("SAVES")
        tap("★ SAVE")
        waitForState("★ SAVE made a save", SAVE_MS) { appSaves(checkContext).getAll().size > count }
        val kept = JSONArray(checkContext.getSharedPreferences(SAVES_PREFS, 0).getString(SAVES_KEY, null) ?: "[]")
        val oldForm = (0 until kept.length()).map(kept::getJSONObject)
            .filter { it.optString("id") in seeded.saves.map(Seeded.Save::id) && !it.has("media") }
        if (oldForm.isNotEmpty()) throw TourError("${oldForm.size} saves weren't rewritten in this build's form")
        seeded.saves.forEach(::readsAsSaved)
    }

    private fun stored(save: Seeded.Save): GameBookmark =
        appSaves(checkContext).getAll().firstOrNull { it.id == save.id }
            ?: throw TourError("the save of ${save.what} isn't in ▶ LOAD")

    private fun readsAsSaved(save: Seeded.Save) {
        val bookmark = stored(save)
        val media = bookmark.media.mapKeys { it.key.number }.mapValues { it.value.name }
        val wrong = listOfNotNull(
            mismatch("its model", save.model, bookmark.modelId),
            mismatch("its disks", save.media, media),
            mismatch("its IIgs ROM", save.rom, bookmark.romChoice)
        )
        if (wrong.isNotEmpty()) throw TourError("the save of ${save.what}: ${wrong.joinToString("; ")}")
    }

    private fun TourDriver.takeDisksOut() {
        val root = settings.diskFolder.diskFolderUri?.let { DocumentFile.fromTreeUri(checkContext, it) } ?: return
        seeded.disks.forEach { root.findFile(it)?.delete() }
    }

    private companion object {
        const val IIGS_FOLDER = "IIgs"
        const val BOOT_MS = 45_000L
        const val SAVE_MS = 10_000L
        /** Where GameBookmarkManager keeps the saves, then as now. */
        const val SAVES_PREFS = "game_bookmarks"
        const val SAVES_KEY = "bookmarks"
    }
}
