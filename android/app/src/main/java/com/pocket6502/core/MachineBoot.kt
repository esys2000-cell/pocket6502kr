package com.pocket6502.core

import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.RunningGame
import com.pocket6502.roms.IigsRom
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The IIgs System disk in the drives ([IigsSystemDiskStarter]). */
interface SystemDiskStep {
    /** Before a IIgs start: the System disk goes in D1 when the game needs it. */
    suspend fun prepareStart(): IigsSystemDiskStarter.Prepared
    /** The floppy drive the IIgs's game is in: D2 once [prepareStart] put the System disk in D1, else D1. */
    fun gameDrive(): SlotId
}

/** BOOT on a game card: what to start and how ([MachineBoot.bootGame]). */
data class GameBoot(
    val uri: String,
    val name: String,
    val folderPath: String?,
    val hardDisk: Boolean,
    /** Drives whose disks belong to this game and stay in. */
    val keepDrives: Set<SlotId>,
    val title: String?,
    val gameDisks: Set<String>,
    /** A IIgs game (the catalog says so): it starts on the IIgs, any other on a II / IIe. */
    val isIIgsGame: Boolean,
    /** START A PROGRAM: start this file instead of the disk's menu. */
    val autoStart: AutoStart.Target? = null,
    /**
     * The ROM this IIgs game must start on: chosen on its card, or the one
     * its release only runs on (the catalog's mark, from the game card);
     * null: AUTO, either ([IigsRom.auto]).
     */
    val iigsRom: IigsRom? = null
)

/**
 * Starting and stopping the machine: cold boot, RESET, switching model,
 * BOOT on a game card, and the IIgs System disk step before a IIgs start.
 * Every function but [warmReset] runs inside [MachineController.exclusive]
 * (the caller holds it), so only one start or stop is ever in flight.
 */
class MachineBoot(
    private val machine: MachineController,
    private val drives: Drives,
    private val disks: DiskOperations,
    private val ui: UiFeedback,
    private val display: DriveDisplay,
    private val polls: MachinePolls,
    private val roms: BootRoms,
    private val systemDisk: SystemDiskStep,
    /** Makes a model the current one (kept, with its speeds). */
    private val useModel: (AppleModel) -> Unit,
    /** The app's CAPS LOCK, given to every new machine. */
    private val capsLock: () -> Boolean,
    /** A machine has just started (the settings read it back, e.g. the IIgs Mockingboard). */
    private val onStarted: suspend () -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    /** Stops the running machine, if any. */
    suspend fun stop() {
        polls.stop()
        ui.update { it.copy(nativeReady = false, emuRunning = false, runningGame = null) }
        machine.stop()
        // The poll's last word was "idle": show what the disks keep instead.
        display.showKeptWriteProtect()
    }

    /**
     * Stops the machine and writes the disks back to the user's files: with
     * every image closed, the working copies are complete. Returns what to
     * tell the user about the write-back.
     */
    suspend fun stopAndWriteBack(): List<String> {
        stop()
        return writeBackMessages(withContext(io) { drives.writeBackAll() })
    }

    /** What a cold boot or RESET starts (see [RunningGame.fromDrives]). */
    fun gameFromDrives(): RunningGame? {
        val gameDrive = if (ui.current.appleModel == AppleModel.IIGS) systemDisk.gameDrive() else AppleSlots.D1.id
        return RunningGame.fromDrives(
            hdDisk = drives.fileName(AppleSlots.HD.id), hdPath = drives.folderPath(AppleSlots.HD.id),
            gameDisk = drives.fileName(gameDrive), gamePath = drives.folderPath(gameDrive),
            current = ui.current.runningGame
        )
    }

    /** The game a save was made from; older saves fall back to their disks. */
    fun gameFromBookmark(b: GameBookmark): RunningGame? = RunningGame.fromBookmark(b, ::gameFromDrives)

    /** Picks up a hard-disk ROM newly added to the ROM folder; what it found is shown. */
    suspend fun refreshHardDiskRoms() {
        roms.beforeBoot(ui.current.appleModel.nativeId, hardDisk = true).warning?.let(ui::report)
    }

    /**
     * Checks the ROMs for the machine and its drives ([BootRoms.beforeBoot]),
     * then runs [start]. Its warnings after the ROMs', or null when the ROMs
     * stop it.
     */
    suspend fun withRoms(start: suspend () -> List<String>): List<String>? {
        val hardDisk = hardDiskCopy() != null
        val romSync = roms.beforeBoot(ui.current.appleModel.nativeId, hardDisk)
        if (!romSync.canBoot) return null
        return listOfNotNull(romSync.warning) + start()
    }

    /** [withRoms], then [boot]: the warnings to show, or null when the ROMs stopped it. */
    suspend fun bootDrives(
        game: RunningGame?,
        iigsRom: IigsRom?,
        autoStart: AutoStart.Target? = null,
        afterInit: (EmulatorBridgeApi.() -> List<String>)? = null
    ): List<String>? = withRoms { boot(game, iigsRom, autoStart, afterInit) }

    /** [bootDrives] with what's in them, on the IIgs ROM the machine was on (RESET, power on again). */
    suspend fun bootFromDrives(): List<String>? = bootDrives(gameFromDrives(), machine.iigsRom)

    /**
     * Powers on with the disks the user put in the drives, replacing any
     * running machine. On the IIgs a game that can't start itself gets the
     * System disk in D1 first ([SystemDiskStep]). Not for a save state: that
     * starts with the drives it was saved with ([start]).
     */
    suspend fun boot(
        game: RunningGame?,
        iigsRom: IigsRom?,
        autoStart: AutoStart.Target? = null,
        afterInit: (EmulatorBridgeApi.() -> List<String>)? = null
    ): List<String> {
        // The System disk step reads and moves the drives' disks: no machine may have them open.
        if (machine.alive) stop()
        val systemDiskWarnings = if (ui.current.appleModel == AppleModel.IIGS) prepareIigsStart() else emptyList()
        return systemDiskWarnings + start(game, iigsRom, autoStart, afterInit)
    }

    /** Powers on again with the disks in the drives (a setting the ROM reads at power-on changed). */
    suspend fun restart(): List<String> = boot(gameFromDrives(), machine.iigsRom)

    /**
     * SYS → MODEL: [model] becomes the current one and the running machine,
     * if any, restarts as it. Nothing happens if it's already current, or
     * its ROMs aren't there (ROM setup opens). What to tell the user.
     */
    suspend fun chooseModel(model: AppleModel): List<String> {
        if (model == ui.current.appleModel) return emptyList()
        if (!switchModel(model, hardDisk = hasHardDisk())) return emptyList()
        return if (machine.alive) restart() else emptyList()
    }

    /**
     * Starts a machine with the disks in the drives as they are, replacing
     * any running one. [afterInit] runs on the control thread after settings
     * are applied and before the first frame (e.g. to load a save state); it
     * returns warnings.
     */
    suspend fun start(
        /** What this start runs (work it out before: stopping clears it). */
        game: RunningGame?,
        /**
         * The IIgs ROM to start on: a card's choice, a save's, or the one the
         * machine was on; null: AUTO ([IigsRom.auto]). Unused on the Apple II.
         */
        iigsRom: IigsRom?,
        /** START A PROGRAM: the file to start instead of the disk's menu, this boot only. */
        autoStart: AutoStart.Target? = null,
        afterInit: (EmulatorBridgeApi.() -> List<String>)? = null
    ): List<String> {
        if (machine.alive) stop()
        val hdFile = hardDiskCopy()
        val modelId = ui.current.appleModel.nativeId
        val iigs = ui.current.appleModel == AppleModel.IIGS
        val chosenRom = iigsRom.takeIf { iigs }
        if (!hasRoms(ui.current.appleModel, hardDisk = hdFile != null, chosenRom, "Missing required ROMs: ")) {
            ui.update { it.copy(emuRunning = false) }
            return emptyList()
        }
        val startRom = if (iigs) chosenRom ?: IigsRom.auto(roms.iigsRoms()) else null
        val current = ui.current
        val config = MachineConfig(
            diskPath = drives.workingCopy(AppleSlots.D1.id)?.absolutePath,
            disk2Path = drives.workingCopy(AppleSlots.D2.id)?.absolutePath,
            hdPath = hdFile?.absolutePath,
            modelId = modelId,
            romDirectory = roms.directoryFor(modelId),
            videoModeIndex = current.videoMode.nativeIndex,
            speedPercent = current.speedPercent,
            speakerVolumePercent = current.speakerVolumePercent,
            mockingboardVolumePercent = current.mockingboardVolumePercent,
            audioMuted = current.audioMuted,
            autoStart = autoStart,
            drive1Protected = drives.isWriteProtected(AppleSlots.D1.id),
            drive2Protected = drives.isWriteProtected(AppleSlots.D2.id),
            capsLock = capsLock(),
            showBorder = current.showBorder,
            iigsRom = startRom
        )
        when (val result = machine.start(config, afterInit)) {
            is StartResult.Failed -> {
                ui.update { it.copy(emuRunning = false) }
                val nativeErr = result.error
                if (nativeErr.startsWith("Missing required user-supplied ROM:")) roms.showSetup(nativeErr)
                else ui.report("Emulator initialization failed: $nativeErr")
                return emptyList()
            }
            is StartResult.Started -> {
                // A game is running: the CONTINUE offer has had its chance
                // (the session is still in ▶ LOAD as AUTOSAVE SESSION).
                ui.update { it.copy(
                    nativeReady = true, emuRunning = true, runningGame = game,
                    sessionOffer = null
                ) }
                polls.startDiskActivity()
                if (autoStart != null) polls.watchAutoStart(autoStart)
                onStarted()
                return result.warnings
            }
        }
    }

    /**
     * Makes [model] the current one, once its ROMs are there ([iigsRom]: the
     * one the game being booted needs); false, with ROM setup open, when they
     * aren't. Doesn't restart the machine: the caller does.
     */
    suspend fun switchModel(model: AppleModel, hardDisk: Boolean, iigsRom: IigsRom? = null): Boolean =
        checkModel(model, hardDisk, iigsRom)?.also(::use) != null

    /** A model whose ROMs are there ([checkModel]), to be made current with [use]. */
    class ModelSwitch(val model: AppleModel, val romWarning: String?)

    /** [model]'s ROMs, checked as [switchModel] does; null, with ROM setup open, when they aren't there. */
    private suspend fun checkModel(model: AppleModel, hardDisk: Boolean, iigsRom: IigsRom?): ModelSwitch? {
        val romSync = roms.beforeBoot(model.nativeId, hardDisk)
        if (!romSync.canBoot) return null
        if (!hasRoms(model, hardDisk, iigsRom, "The ${model.label} requires: ")) return null
        return ModelSwitch(model, romSync.warning)
    }

    private fun use(switch: ModelSwitch) {
        useModel(switch.model)
        switch.romWarning?.let(ui::report)
    }

    /**
     * Whether [model]'s ROMs are there to start it ([iigsRom]: the one IIgs
     * ROM the game needs; null: either). If not, ROM setup opens with
     * [prefix] and what's missing, or says which ROM the game runs on.
     */
    private fun hasRoms(model: AppleModel, hardDisk: Boolean, iigsRom: IigsRom?, prefix: String): Boolean {
        val missing = roms.missing(model.nativeId, hardDisk, iigsRom)
        if (missing.isEmpty()) return true
        val why = if (iigsRom != null) "This game runs on IIgs ROM ${iigsRom.label}. Missing: " else prefix
        roms.showSetup(RomSetup.missingMessage(why, missing))
        return false
    }

    /**
     * BOOT a game: puts the disk in D1 (or the hard disk), takes out disks of
     * other games from the other drives (those not in [GameBoot.keepDrives]),
     * then restarts the machine, or starts it if it isn't running. A hard
     * disk left in slot 7 would boot instead of D1, so it's taken out too.
     * The card's title and disk file names become the running game, so saves
     * are named after it whatever is swapped in.
     */
    suspend fun bootGame(request: GameBoot) {
        val slot = drives.bootSlot(if (request.hardDisk) MediaKind.HARD_DISK else MediaKind.FLOPPY)
        val drive = slot.id
        // The machine follows the game (AppleModel.forGame). Switching
        // engines stops the old machine first, so the new disk isn't put in
        // a drive that can't take it (an 800K disk in AppleWin's Disk II).
        val model = AppleModel.forGame(request.isIIgsGame, ui.current.appleIIModel)
        // The game's own IIgs ROM is checked with the model's: a missing one changes nothing.
        val switchTo = if (model == ui.current.appleModel) null
            else checkModel(model, request.hardDisk, request.iigsRom.takeIf { model == AppleModel.IIGS }) ?: return
        val switching = switchTo != null
        if (!switching && request.hardDisk) refreshHardDiskRoms()
        // Read before anything changes: a disk that can't be leaves the running game alone.
        val disk = disks.read(request.uri, request.name, drive, model) ?: return
        if (switchTo != null) {
            use(switchTo)
            if (machine.alive) stop()
        }
        if (!disks.put(disk, request.folderPath)) return
        val others = drives.slots
            .filter { it.id != drive && it.id !in request.keepDrives && drives.hasDisk(it.id) }
        for (other in others) disks.eject(other.id)
        // A reset is enough for a floppy. A hard disk needs a full restart:
        // the HDD card added to a running machine has no slot 7 ROM mapped
        // (AppleWin maps card ROMs at start-up only), so a reset would
        // boot the floppy in slot 6 instead. Taking a hard disk out also
        // restarts, so the machine comes up without the HDD card.
        // START A PROGRAM is armed when the machine is built, so it always restarts.
        // The IIgs's reset doesn't start the disks (MachineController.resetStartsDisks).
        // A new model is a new machine.
        val restart = switching || slot.onlyAtStart || others.any { it.onlyAtStart } ||
            request.autoStart != null || !machine.resetStartsDisks
        val game = RunningGame(request.title, request.name, request.folderPath, request.gameDisks)
        if (machine.alive && !restart) {
            machine.warmReset()
            ui.update { it.copy(runningGame = game) }
        } else if (switching) {
            // switchModel checked the new model's ROMs just now.
            ui.report(boot(game, request.iigsRom, request.autoStart))
        } else {
            bootDrives(game, request.iigsRom, request.autoStart)?.let(ui::report)
        }
    }

    /** What RESET does now (see [MachineController.resetAction]). */
    fun resetAction(): ResetAction = machine.resetAction(
        running = ui.current.emuRunning,
        hardDiskInDrive = drives.slots.any { it.onlyAtStart && drives.hasDisk(it.id) }
    )

    /** RESET on a running machine. It starts what's in the drives: that becomes the running game. */
    suspend fun warmReset() {
        ui.update { it.copy(runningGame = gameFromDrives()) }
        machine.warmReset()
    }

    /**
     * RESET that needs a boot ([action] is RESTART or COLD_BOOT): a restart
     * replaces the running machine; a cold boot is skipped if something else
     * (a save state) started a machine while it waited its turn.
     */
    suspend fun bootForReset(action: ResetAction) {
        if (action == ResetAction.COLD_BOOT && ui.current.emuRunning) return
        bootFromDrives()?.let(ui::report)
    }

    private fun hardDiskSlot(): MediaSlot? = drives.slots.firstOrNull { it.kind == MediaKind.HARD_DISK }

    /** A hard disk is in its drive (it needs the hard-disk firmware ROM). */
    private fun hasHardDisk(): Boolean = hardDiskSlot()?.let { drives.hasDisk(it.id) } == true

    /** The hard disk's working copy, or null when there's none. */
    private fun hardDiskCopy(): File? = hardDiskSlot()?.let { drives.workingCopy(it.id) }

    /**
     * Before a IIgs start: a game that can't start itself gets the System
     * disk in D1 ([IigsSystemDiskStarter]). Returns what to show in the OK dialog.
     */
    private suspend fun prepareIigsStart(): List<String> {
        val prepared = systemDisk.prepareStart()
        // Only a start that used the System disk learns whether it's there.
        when (prepared) {
            is IigsSystemDiskStarter.Prepared.Missing -> ui.update { it.copy(iigsSystemDiskMissing = true) }
            IigsSystemDiskStarter.Prepared.Moved -> {
                ui.update { it.copy(iigsSystemDiskMissing = false) }
                display.disksChanged()
            }
            else -> Unit
        }
        prepared.question?.let { q -> ui.update { it.copy(iigsSystemDiskQuestion = q) } }
        prepared.notice?.let { ui.notice(it, long = true) }
        return listOfNotNull(prepared.message)
    }
}
