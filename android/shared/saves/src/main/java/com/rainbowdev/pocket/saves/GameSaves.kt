package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachineUi
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.UiFeedback
import com.rainbowdev.pocket.media.DiskOperations
import com.rainbowdev.pocket.media.DriveDisplay
import com.rainbowdev.pocket.roms.RomCatalog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** The save list as saving and loading see it ([AppSaveList] in the app; a fake in tests). */
interface SaveList {
    /** How many saves the user has (the session not counted). */
    fun count(): Int
    fun save(bookmark: GameBookmark)
    fun markPlayed(id: String)
    fun newSessionId(): String
    /** The last session (AUTOSAVE SESSION), if one was kept. */
    fun session(): GameBookmark?
    fun replaceSession(session: GameBookmark)
    fun deleteSession()
}

/** Where SAVES → AUTOSAVE SESSION is kept (the app's settings; a variable in tests). */
interface SessionSetting {
    var mode: SessionOnStart
}

/** The last session on offer: [atOnce] loads it straight away (AUTO RESUME), else the CONTINUE panel shows it. */
data class SessionOffer(val session: GameBookmark, val atOnce: Boolean)

/** SAVES → AUTOSAVE SESSION and the last session, as the screen shows them. */
data class SessionUi(
    /** The last session, offered after the app was closed (CONTINUE, or resumed at once). */
    val offer: SessionOffer? = null,
    val onStart: SessionOnStart = SessionOnStart.DEFAULT
)

/**
 * The picture's shader, kept by its owner above the saves: a save records
 * its [id] and puts it back.
 */
interface SavedShader {
    /** The shader shown now. */
    val id: String

    /** Shows the shader [id] names; an older save's null, or an id from a newer version, keeps the current one. */
    fun restore(id: String?)
}

/** Why the last session is being offered: RESUME AT ONCE only applies when the app starts. */
enum class OfferOccasion {
    /** The app was opened: AUTOSAVE SESSION's setting applies as it is. */
    APP_START,
    /** POWER OFF: the user stopped the game on purpose, so it's offered, never resumed. */
    POWERED_OFF,
    /** The machine stopped by itself ([GameSaves.stoppedByItself]): offered, never resumed, as a crash could come again. */
    STOPPED_BY_ITSELF
}

/**
 * Save states: loading one (its disks, then the machine), saving the
 * running game, and the last session kept for CONTINUE. Every function but
 * [offerSession] runs inside [MachineController.exclusive] (the caller
 * holds it), so a save never races a boot or a disk change.
 */
class GameSaves(
    private val machine: MachineController,
    private val boot: MachineBoot,
    private val disks: DiskOperations,
    /** The machine as shown: a save records it, and loading one puts its settings back. */
    private val machineUi: ScreenPart<MachineUi>,
    private val shown: ScreenPart<SessionUi>,
    private val ui: UiFeedback,
    private val display: DriveDisplay,
    private val shader: SavedShader,
    private val list: SaveList,
    private val capture: SaveStateCapture,
    private val stateDisks: SaveStateDisks,
    /** What a save's model id names. */
    private val models: ModelCatalog,
    /** What a save's ROM choice names. */
    private val roms: RomCatalog,
    /** Makes a model the current one (kept, with its speeds). */
    private val useModel: (MachineModel) -> Unit,
    /** Where SAVES → AUTOSAVE SESSION is kept. */
    private val sessionSetting: SessionSetting,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    sealed class BookmarkResult(val message: String) {
        class Created(message: String) : BookmarkResult(message)
        class Error(message: String) : BookmarkResult(message)
    }

    /**
     * The controls in use, kept up to date by the screen, so a session saved
     * when the app leaves the screen restores them too.
     */
    @Volatile
    var sessionControls = SavedControls(null, null, null)

    /** AUTOSAVE SESSION saves the game when the app leaves or the machine is switched off. */
    val savesSessions: Boolean get() = shown.current.onStart.saves

    /**
     * Saves the current game's disks, then checks whether loading [bookmark]
     * would roll back any of the user's disk files. The caller keeps the
     * emulator paused until the bookmark is launched or the launch is cancelled.
     */
    suspend fun prepareLaunch(bookmark: GameBookmark): SaveStateDisks.Check {
        // Write back first, so the comparison sees what the user's files
        // really contain, including saves made in the current session.
        disks.writeBackAll()
        return withContext(io) { stateDisks.check(bookmark, modelOf(bookmark).slots) }
    }

    /**
     * Loads [bookmark]: disks and machine state together. Only after
     * [prepareLaunch]; [allowRollback] once the user has confirmed rolling
     * back disks that changed since the bookmark, and [confirmedMissing]
     * with the missing disk names the user already saw.
     */
    suspend fun launch(bookmark: GameBookmark, allowRollback: Boolean, confirmedMissing: List<String>) {
        val warnings = mutableListOf<String>()
        warnings += boot.stopAndWriteBack()

        val model = modelOf(bookmark)
        val mountError = withContext(io) { stateDisks.mount(bookmark, model.slots, allowRollback, confirmedMissing, warnings) }
        display.disksChanged()
        if (mountError != null) {
            ui.report(warnings + mountError)
            return
        }

        if (bookmark.modelId != null) useModel(model)
        // A speed the model doesn't offer (a bookmark from another machine) keeps the model's own.
        val bookmarkSpeed = bookmark.speedPercent?.takeIf { it in machineUi.current.speedPresets }
        // So does a video mode none of its modes is: before each machine kept its own, a save recorded the app's one pick.
        val bookmarkMode = bookmark.videoModeIndex?.let { index -> machineUi.current.model.videoModes?.of(index) }
        val statePath = bookmark.saveStatePath
        val game = boot.gameFromBookmark(bookmark)
        // A save from before the ports were recorded keeps those in use (C4-d2).
        val restoredPorts = bookmark.controlPorts?.let { stored -> machineUi.current.model.controlPorts?.resolve(stored) }
        val applyBookmark: Engine.() -> List<String> = {
            val messages = mutableListOf<String>()
            if (statePath != null) {
                val result = loadState(statePath)
                if (result is SaveStateResult.Failed) {
                    messages += "The save state could not be loaded, so the disk started " +
                        "from the beginning. (${loadFailure(result)})"
                }
            }
            bookmarkMode?.let { capabilities.videoModes?.set(it.index) }
            bookmarkSpeed?.let { setSpeedPercent(it) }
            bookmark.speakerVolume?.let { setVolume(it) }
            bookmark.soundCardVolume?.let { capabilities.soundCard?.setVolume(it) }
            bookmark.audioMuted?.let { setAudioMuted(it) }
            if (restoredPorts != null && capabilities.controlPortWiring?.wire(restoredPorts) == false) {
                messages += "The devices this save had in its ${restoredPorts.hardware.title.lowercase()} couldn't be plugged back in."
            }
            messages
        }
        // A save state starts in the drives it was saved with (a IIgs game's
        // System disk already in D1); a bookmark of disks alone boots them.
        val rom = roms.choice(machineUi.current.model, bookmark.romChoice)
        val bootWarnings = boot.withRoms(rom) {
            if (statePath != null) boot.start(game, rom, afterInit = applyBookmark)
            else boot.boot(game, rom, afterInit = applyBookmark)
        }
        // The ROMs stopped the boot (the ROM screen says why): still show
        // what happened to the disks.
        if (bootWarnings == null) {
            ui.report(warnings)
            return
        }
        warnings += bootWarnings
        if (machine.alive) {
            machineUi.update { it.copy(
                videoMode = bookmarkMode ?: it.videoMode,
                speedPercent = bookmarkSpeed ?: it.speedPercent,
                speakerVolumePercent = bookmark.speakerVolume ?: it.speakerVolumePercent,
                soundCard = bookmark.soundCardVolume?.let { volume -> it.soundCard.copy(volumePercent = volume) } ?: it.soundCard,
                audioMuted = bookmark.audioMuted ?: it.audioMuted,
                pickedControlPorts = restoredPorts ?: it.pickedControlPorts
            ) }
            shader.restore(bookmark.videoShaderId)
            withContext(io) { list.markPlayed(bookmark.id) }
        }
        ui.report(warnings)
    }

    /**
     * Saves the running game as a bookmark: machine state, thumbnail and a
     * copy of each disk. The caller holds the emulator paused; a failure is
     * reported instead of saving a broken bookmark.
     */
    suspend fun saveGame(controls: SavedControls): BookmarkResult {
        if (!machine.alive) return BookmarkResult.Error("The machine isn't running")
        // D1 can be empty: hard-disk games boot from HD with no floppy.
        if (!anyDiskMounted()) return BookmarkResult.Error("No disk loaded")
        if (withContext(io) { list.count() } >= MAX_BOOKMARKS) {
            return BookmarkResult.Error(
                "Save state limit reached ($MAX_BOOKMARKS max). Delete old states to save new ones."
            )
        }
        return when (val captured = captureGame(UUID.randomUUID().toString(), controls, hidden = false)) {
            is SaveStateCapture.Result.Failed -> BookmarkResult.Error(captured.message)
            is SaveStateCapture.Result.Saved -> {
                withContext(io) { list.save(captured.bookmark) }
                BookmarkResult.Created("★ State saved!")
            }
        }
    }

    /**
     * Saves the running game as the last session, or deletes the session when
     * no drive has a disk; nothing when AUTOSAVE SESSION doesn't save or no
     * machine runs. A failed save is silent: the user isn't looking (the app
     * is leaving, or the machine is switching off), and the previous session,
     * if any, is still intact.
     */
    suspend fun saveSession(controls: SavedControls) {
        if (!savesSessions || !machine.alive) return
        if (!anyDiskMounted()) {
            withContext(io) { list.deleteSession() }
            return
        }
        val captured = captureGame(list.newSessionId(), controls, hidden = true)
        if (captured is SaveStateCapture.Result.Saved) {
            withContext(io) { list.replaceSession(captured.bookmark) }
        }
    }

    /**
     * The machine stopped by itself ([com.rainbowdev.pocket.core.Engine.stoppedByItself]):
     * stops what's left of it and says so. Nothing can be saved from it; the
     * session saved when the app was left is still there to offer. False
     * when nothing was running (it was stopped meanwhile).
     */
    suspend fun stoppedByItself(): Boolean {
        if (!machine.alive) return false
        boot.stop()
        ui.report(STOPPED_BY_ITSELF)
        return true
    }

    /**
     * SYS → POWER OFF: switches the Apple II off, leaving the disks in the
     * drives. The game is kept as the session first (as when leaving the app,
     * if AUTOSAVE SESSION saves), and the disks are written back to the
     * user's files, so they can be swapped with nothing running. False when
     * nothing was running.
     */
    suspend fun powerOff(controls: SavedControls): Boolean {
        if (!machine.alive) return false
        saveSession(controls)
        ui.report(boot.stopAndWriteBack())
        return true
    }

    /**
     * Offers the last session (CONTINUE, or resumed at once) with nothing
     * running. OFF and SAVE ONLY never look for one, so an old one left
     * behind can't be offered. Not inside [MachineController.exclusive]:
     * it only reads the save list.
     */
    suspend fun offerSession(occasion: OfferOccasion) {
        val mode = shown.current.onStart
        if (!mode.offers) return
        val atOnce = mode == SessionOnStart.RESUME_AT_ONCE && occasion == OfferOccasion.APP_START
        val session = withContext(io) { list.session() }
        // Only with nothing running: never over a game that's already going.
        if (session != null && !machine.alive && !machineUi.current.emuRunning) {
            shown.update { it.copy(offer = SessionOffer(session, atOnce = atOnce)) }
        }
    }

    /**
     * SAVES → AUTOSAVE SESSION. Takes effect at once. OFF leaves a session already
     * saved where it is: it's in ▶ LOAD as AUTOSAVE SESSION, to resume or delete.
     */
    fun setSessionOnStart(mode: SessionOnStart) {
        if (mode == shown.current.onStart) return
        sessionSetting.mode = mode
        shown.update { it.copy(
            onStart = mode,
            // Only CONTINUE shows the panel; switching away hides it.
            offer = it.offer?.takeIf { _ -> mode == SessionOnStart.CONTINUE }?.copy(atOnce = false)
        ) }
    }

    /**
     * The CONTINUE panel's ✕, or CONTINUE tapped (the caller loads the
     * session): the offer is done with. The session stays in ▶ LOAD as
     * AUTOSAVE SESSION.
     */
    fun closeSessionOffer() {
        shown.update { it.copy(offer = null) }
    }

    /**
     * True when there's something to name a save after: a disk in one of
     * the running model's drives, or a known running game (which may have
     * been ejected after loading: some games run from memory with no disk in
     * any drive).
     */
    private fun anyDiskMounted(): Boolean {
        return display.anyDiskIn(machineUi.current.model) || boot.runningGame != null
    }

    /**
     * Writes the running game's machine state, picture and disk copies under
     * [id] and returns the bookmark describing them, without adding it to the
     * list. On failure nothing is left behind. Keeps the machine paused.
     */
    private suspend fun captureGame(id: String, controls: SavedControls, hidden: Boolean): SaveStateCapture.Result {
        val s = machineUi.current
        val saveStatePath = capture.saveStatePathFor(id)
        // Flush so the working disk files match the machine state captured
        // with them, then save the state and grab the picture.
        val (failure, grab) = machine.onControl {
            flushMedia()
            val result = saveState(saveStatePath)
            val failure = (result as? SaveStateResult.Failed)?.let(::saveFailure)
            failure to snapshotFrame()
        }
        if (failure != null) {
            File(saveStatePath).delete()
            return SaveStateCapture.Result.Failed("Couldn't save the state: $failure")
        }
        val settings = SavedSettings(
            modelId = s.model.storedId,
            romChoice = machine.romChoice,
            videoModeIndex = s.videoMode?.index,
            videoShaderId = shader.id,
            speedPercent = s.speedPercent,
            speakerVolume = s.speakerVolumePercent,
            soundCardVolume = s.soundCard.volumePercent,
            audioMuted = s.audioMuted,
            controlPorts = s.controlPorts?.stored
        )
        return withContext(io) { capture.finish(id, grab, boot.runningGame, s.model.slots, settings, controls, hidden) }
    }

    /** The model [bookmark] runs on: its own, or the one running for a save that names none. */
    private fun modelOf(bookmark: GameBookmark): MachineModel =
        bookmark.modelId?.let(models::byStoredIdOrDefault) ?: machineUi.current.model

    private fun loadFailure(failed: SaveStateResult.Failed): String = when (failed) {
        SaveStateResult.NotRunning -> "nothing was running"
        SaveStateResult.NoFile -> "the save state file is missing"
        is SaveStateResult.Refused -> failed.reason.ifEmpty { "the file is damaged" }
        is SaveStateResult.NotWritten -> failed.reason.ifEmpty { "the file couldn't be read" }
    }

    private fun saveFailure(failed: SaveStateResult.Failed): String = when (failed) {
        SaveStateResult.NotRunning -> "nothing is running"
        SaveStateResult.NoFile -> "there's no file to save to"
        is SaveStateResult.Refused -> failed.reason.ifEmpty { "the emulator refused" }
        is SaveStateResult.NotWritten -> failed.reason.ifEmpty { "the file couldn't be written" }
    }

    companion object {
        /** How many save states a game can have. */
        const val MAX_BOOKMARKS = 128

        /** What [stoppedByItself] tells the user. */
        const val STOPPED_BY_ITSELF = "The machine stopped by itself. Android can close it while the app " +
            "is in the background, to free memory."
    }
}
