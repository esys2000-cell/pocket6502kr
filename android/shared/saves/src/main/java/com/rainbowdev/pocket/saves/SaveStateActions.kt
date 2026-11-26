package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineJobs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the screen's save states do: ▶ LOAD's list, loading, saving and
 * exporting a state, and the last session. Each runs one machine operation
 * at a time ([MachineJobs]) on [GameSaves]; file work runs on [io].
 */
class SaveStateActions(
    private val saves: GameSaves,
    private val shelf: SaveShelf,
    private val exporter: SaveStateDiskExporter,
    private val machine: MachineController,
    private val jobs: MachineJobs,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    /** The save states in ▶ LOAD (null until [refresh] first reads them), newest first. */
    val savedGames: StateFlow<List<GameBookmark>?> get() = shelf.saves

    /** The last session (AUTOSAVE SESSION), if one is kept. */
    val lastSession: StateFlow<GameBookmark?> get() = shelf.session

    /** Reads the save list into [savedGames]. */
    fun refresh() {
        scope.launch(io) { shelf.refreshSaves() }
    }

    /** Deletes save states and their files (the list's SELECT → DELETE); the list updates by itself. */
    fun delete(ids: Set<String>) {
        scope.launch(io) { shelf.deleteMany(ids) }
    }

    /** See [GameSaves.prepareLaunch]. The caller keeps the emulator paused until the launch or its cancel. */
    suspend fun prepareLaunch(bookmark: GameBookmark): SaveStateDisks.Check =
        machine.exclusive { saves.prepareLaunch(bookmark) }

    /** See [GameSaves.launch]. Only after [prepareLaunch]. */
    fun launch(bookmark: GameBookmark, allowRollback: Boolean, confirmedMissing: List<String> = emptyList()) {
        jobs.launch { saves.launch(bookmark, allowRollback, confirmedMissing) }
    }

    /** EXPORT FILES, step 1: what would be written and what would be replaced. */
    suspend fun checkExport(bookmark: GameBookmark): SaveStateDiskExporter.Check =
        withContext(io) { exporter.check(bookmark) }

    /** EXPORT FILES, step 2: writes the save state's disks into the disk folder, never racing a write-back to the same file. */
    suspend fun export(items: List<SaveStateDiskExporter.Item>): SaveStateDiskExporter.Result =
        machine.exclusive {
            withContext(io) { exporter.export(items) }
        }

    /** Saves the running game as a save state (see [GameSaves.saveGame]), held paused from the moment of the tap. */
    suspend fun saveGame(controls: SavedControls): GameSaves.BookmarkResult = machine.holdingPause {
        // Hold the pause first, so the state saved is the moment of the tap
        // even if another operation is still finishing.
        machine.exclusive { saves.saveGame(controls) }
    }

    // --- Resume where you left off ---

    /** The controls a session saved from now on keeps. */
    fun setSessionControls(controls: SavedControls) {
        saves.sessionControls = controls
    }

    /**
     * Saves the running game as the last session ([GameSaves.saveSession])
     * when the app leaves the screen: queued behind the disk saving that
     * leaving already started, with the machine held paused.
     */
    fun saveSessionForBackground() {
        if (!saves.savesSessions) return
        val controls = saves.sessionControls
        jobs.launchHeld { saves.saveSession(controls) }
    }

    /** SYS → POWER OFF ([GameSaves.powerOff]): BOOT starts it again; CONTINUE brings the game back. */
    fun powerOff() {
        val controls = saves.sessionControls
        jobs.launch {
            if (saves.powerOff(controls)) offerSession(OfferOccasion.POWERED_OFF)
        }
    }

    /**
     * The machine stopped by itself ([GameSaves.stoppedByItself]): stopped
     * and said so, then the session saved when the app was left is offered.
     */
    fun stoppedByItself() {
        jobs.launch {
            if (saves.stoppedByItself()) offerSession(OfferOccasion.STOPPED_BY_ITSELF)
        }
    }

    /** Offers the last session, if one is kept (see [GameSaves.offerSession]). */
    fun offerSession(occasion: OfferOccasion) {
        scope.launch { saves.offerSession(occasion) }
    }

    /** See [GameSaves.closeSessionOffer]: the ✕, or CONTINUE taken (the caller loads the session). */
    fun closeSessionOffer() = saves.closeSessionOffer()

    /** SAVES → AUTOSAVE SESSION (see [GameSaves.setSessionOnStart]). */
    fun setSessionOnStart(mode: SessionOnStart) = saves.setSessionOnStart(mode)
}
