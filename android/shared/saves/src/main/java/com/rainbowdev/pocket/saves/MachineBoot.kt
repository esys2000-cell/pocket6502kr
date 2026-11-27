package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.BootRoms
import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.GameSlotStep
import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachinePolls
import com.rainbowdev.pocket.core.MachineUi
import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.ModelUse
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.ResetAction
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.StartResult
import com.rainbowdev.pocket.core.StartSettings
import com.rainbowdev.pocket.core.StartStep
import com.rainbowdev.pocket.core.UiFeedback
import com.rainbowdev.pocket.core.bootSlotFor
import com.rainbowdev.pocket.media.DiskOperations
import com.rainbowdev.pocket.media.DriveDisplay
import com.rainbowdev.pocket.media.Drives
import com.rainbowdev.pocket.media.writeBackMessages
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** BOOT on a game card: what to start and how ([MachineBoot.bootGame]). */
data class GameBoot(
    val uri: String,
    val name: String,
    val folderPath: String?,
    /** Drives whose disks belong to this game and stay in. */
    val keepDrives: Set<SlotId>,
    val title: String?,
    val gameDisks: Set<String>,
    /**
     * The model groups AUTO may start it on: its card's first, then the
     * others of its family that run its software and take its disks (an
     * Apple II 5.25" game's IIgs) ([com.rainbowdev.pocket.core.LastModels.auto]).
     */
    val groups: List<ModelGroup>,
    /** The model chosen on its card, one of its family's whose drives take its disks, else AUTO ([com.rainbowdev.pocket.core.LastModels.forGame]). */
    val model: GameChoice<MachineModel> = GameChoice.Default,
    /** The model its catalog says it needs, of SYS's variant; started on unless [model] is its own. */
    val catalogModel: MachineModel? = null,
    /** START A PROGRAM: start this file instead of the disk's menu ([FamilyStart]). */
    val familyStart: FamilyStart? = null,
    /**
     * The ROM this IIgs game must start on: chosen on its card, or the one
     * its release only runs on (the catalog's mark, from the game card);
     * null: AUTO, either ([BootRoms.autoChoice]).
     */
    val romChoice: RomChoice? = null,
    /**
     * The disk the file [name] holds, which decides the drive it goes in: the
     * card's ([com.rainbowdev.pocket.core.DiskNames]; a zip's only it knows).
     * Null when it holds none a drive takes.
     */
    val disk: String? = Packing.diskName(name)
)

/**
 * Starting and stopping the machine: cold boot, RESET, switching model,
 * BOOT on a game card, and the family's [StartStep]s before a start.
 * Every function but [warmReset] and [abandon] runs inside
 * [MachineController.exclusive] (the caller holds it), so only one start or
 * stop is ever in flight.
 */
class MachineBoot(
    private val machine: MachineController,
    private val drives: Drives,
    private val disks: DiskOperations,
    /** The machine as shown: which model, and whether it runs. */
    private val machineUi: ScreenPart<MachineUi>,
    /** The game last started by BOOT, RESET or a load; null when nothing runs. Disk swaps don't change it. */
    private val running: ScreenPart<RunningGame?>,
    /** The CONTINUE offer, done with once a game starts. */
    private val session: ScreenPart<SessionUi>,
    private val ui: UiFeedback,
    private val display: DriveDisplay,
    private val polls: MachinePolls,
    private val roms: BootRoms,
    /** Run before every start from the drives (the IIgs System disk). */
    private val startSteps: List<StartStep>,
    /** Makes a model the current one (kept, with its speeds), its group's from now on or not ([ModelUse]). */
    private val useModel: (MachineModel, ModelUse) -> Unit,
    /** The app's CAPS LOCK, given to every new machine. */
    private val capsLock: () -> Boolean,
    /** A machine has just started (the settings read it back, e.g. a switched sound card). */
    private val onStarted: suspend () -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    /** The game last started (see [RunningGame]). */
    val runningGame: RunningGame? get() = running.current

    /**
     * The app is closing: the polls end, then the machine stops behind any
     * start in flight and its disks are written back, best effort (rescue
     * copies are kept either way). Not inside [MachineController.exclusive]:
     * the app's jobs are cancelled by now.
     */
    fun abandon() {
        polls.stop()
        machine.abandon { drives.writeBackAll() }
    }

    /** Stops the running machine, if any. */
    suspend fun stop() {
        polls.stop()
        machineUi.update { it.copy(nativeReady = false, emuRunning = false) }
        running.update { null }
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

    /**
     * What a cold boot or RESET starts: the disk in the first of the model's
     * booting drives that has one ([MachineModel.bootOrder]), the game's
     * drive standing for its floppy when a [GameSlotStep] says where the game
     * is (see [RunningGame.fromDrives]); null when there's nothing to start.
     */
    fun gameFromDrives(): RunningGame? {
        val model = machineUi.current.model
        val gameDrive = gameSlotStep(model)?.gameSlot(model)
        val (drive, disk) = model.bootOrder
            .map { slot -> if (gameDrive != null && slot.kind == MediaKind.FLOPPY) gameDrive else slot.id }
            .firstNotNullOfOrNull { id -> drives.fileName(id)?.let { id to it } } ?: return null
        return RunningGame.fromDrives(disk, drives.folderPath(drive), running.current)
    }

    /** The game a save was made from; older saves fall back to their disks. */
    fun gameFromBookmark(b: GameBookmark): RunningGame? = RunningGame.fromBookmark(b, ::gameFromDrives)

    /**
     * Picks up firmware for [slot] newly added to the ROM folder, when media
     * there needs some (the hard disk's controller); what it found is shown.
     */
    suspend fun refreshFirmware(slot: SlotId) {
        val model = machineUi.current.model
        if (!roms.needsFirmware(model, slot)) return
        roms.beforeBoot(model, setOf(slot)).warning?.let(ui::report)
    }

    /**
     * Checks the ROMs for the machine and its drives ([BootRoms.beforeBoot]),
     * then runs [start]. Its warnings after the ROMs', or null when the ROMs
     * stop it.
     */
    suspend fun withRoms(start: suspend () -> List<String>): List<String>? {
        val model = machineUi.current.model
        val romSync = roms.beforeBoot(model, slotsWithMedia(model))
        if (!romSync.canBoot) return null
        return listOfNotNull(romSync.warning) + start()
    }

    /** [withRoms], then [boot]: the warnings to show, or null when the ROMs stopped it. */
    suspend fun bootDrives(
        game: RunningGame?,
        romChoice: RomChoice?,
        familyStart: FamilyStart? = null,
        afterInit: (Engine.() -> List<String>)? = null
    ): List<String>? = withRoms { boot(game, romChoice, familyStart, afterInit) }

    /** [bootDrives] with what's in them, on the ROM choice the machine was on (RESET, power on again). */
    suspend fun bootFromDrives(): List<String>? = bootDrives(gameFromDrives(), machine.romChoice)

    /**
     * Powers on with the disks the user put in the drives, replacing any
     * running machine, after the [StartStep]s (on the IIgs a game that can't
     * start itself gets the System disk in D1). Not for a save state: that
     * starts with the drives it was saved with ([start]).
     */
    suspend fun boot(
        game: RunningGame?,
        romChoice: RomChoice?,
        familyStart: FamilyStart? = null,
        afterInit: (Engine.() -> List<String>)? = null
    ): List<String> {
        // The steps read and move the drives' disks: no machine may have them open.
        if (machine.alive) stop()
        val model = machineUi.current.model
        var ready = familyStart
        val stepWarnings = startSteps.filter { it.appliesTo(model) }.flatMap { step ->
            step.beforeStart(model, ready).also { ready = it.familyStart }.warnings
        }
        return stepWarnings + start(game, romChoice, ready, afterInit)
    }

    /** The one [GameSlotStep] for [model], if it has one. */
    private fun gameSlotStep(model: MachineModel): GameSlotStep? {
        val owners = startSteps.filterIsInstance<GameSlotStep>().filter { it.appliesTo(model) }
        check(owners.size <= 1) { "${model.label} has ${owners.size} start steps that decide its game slot" }
        return owners.firstOrNull()
    }

    /** Powers on again with the disks in the drives (a setting the ROM reads at power-on changed). */
    suspend fun restart(): List<String> = boot(gameFromDrives(), machine.romChoice)

    /**
     * SYS → MODEL: [model] becomes the current one, always switched off, as
     * a real one is when it's plugged in. A running machine is switched off
     * first by [powerOff] (as SYS → POWER OFF does), after [model]'s ROMs
     * are checked. Either way it's its family's games' AUTO from now on.
     * Already current (a game started on its own model), it keeps running
     * and only becomes AUTO's; with its ROMs missing nothing changes (ROM
     * setup opens and the game carries on).
     */
    suspend fun chooseModel(model: MachineModel, powerOff: suspend () -> Unit) {
        if (model == machineUi.current.model) return useModel(model, ModelUse.GROUPS_FROM_NOW_ON)
        val switch = checkModel(model, slotsWithMedia(model), romChoice = null, ModelUse.GROUPS_FROM_NOW_ON) ?: return
        if (machine.alive) powerOff()
        use(switch)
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
         * The alternative ROM to start on: a card's choice, a save's, or the
         * one the machine was on; null: AUTO ([BootRoms.autoChoice]). Ignored
         * when it isn't one of the model's.
         */
        romChoice: RomChoice?,
        /** What the family's engine also does at this start only (START A PROGRAM). */
        familyStart: FamilyStart? = null,
        afterInit: (Engine.() -> List<String>)? = null
    ): List<String> {
        if (machine.alive) stop()
        val model = machineUi.current.model
        val chosen = ownChoice(model, romChoice)
        if (!hasRoms(model, slotsWithMedia(model), chosen, "Missing required ROMs: ")) {
            machineUi.update { it.copy(emuRunning = false) }
            return emptyList()
        }
        val startRom = chosen ?: roms.autoChoice(model)
        val current = machineUi.current
        val start = EngineStart(
            model = model,
            media = model.slots.mapNotNull { slot -> drives.workingCopy(slot.id)?.let { slot.id to it.absolutePath } }.toMap(),
            romDirectory = roms.directoryFor(model),
            settings = StartSettings(
                videoMode = current.videoMode,
                speedPercent = current.speedPercent,
                speakerVolumePercent = current.speakerVolumePercent,
                soundCardVolumePercent = current.soundCard.volumePercent,
                audioMuted = current.audioMuted,
                capsLock = capsLock(),
                showBorder = current.showBorder,
                controlPorts = current.controlPorts,
                fastLoading = current.fastLoading
            ),
            protectedSlots = model.slots.filter { drives.isWriteProtected(it.id) },
            familyStart = familyStart,
            romChoice = startRom
        )
        when (val result = machine.start(start, afterInit)) {
            is StartResult.NotStarted -> {
                machineUi.update { it.copy(emuRunning = false) }
                when (val problem = result.problem) {
                    is StartProblem.MissingRom ->
                        roms.showSetup("Missing ROM: ${problem.anyOf.joinToString(" or ")}")
                    is StartProblem.Failed -> ui.report("The machine couldn't start: ${problem.reason}")
                }
                return emptyList()
            }
            is StartResult.Started -> {
                // A game is running: the CONTINUE offer has had its chance
                // (the session is still in ▶ LOAD as AUTOSAVE SESSION).
                machineUi.update { it.copy(nativeReady = true, emuRunning = true) }
                running.update { game }
                session.update { it.copy(offer = null) }
                polls.startWatching()
                familyStart?.let(polls::watchProgramStart)
                onStarted()
                return result.warnings
            }
        }
    }

    /** A model whose ROMs are there ([checkModel]), to be made current with [use] as [use] says. */
    class ModelSwitch(val model: MachineModel, val romWarning: String?, val use: ModelUse)

    /**
     * [model]'s ROMs, checked before it's made current ([romChoice]: the one
     * the game being booted needs); null, with ROM setup open, when they
     * aren't there.
     */
    private suspend fun checkModel(model: MachineModel, withMedia: Set<SlotId>, romChoice: RomChoice?, use: ModelUse): ModelSwitch? {
        val romSync = roms.beforeBoot(model, withMedia)
        if (!romSync.canBoot) return null
        if (!hasRoms(model, withMedia, romChoice, "The ${model.label} requires: ")) return null
        return ModelSwitch(model, romSync.warning, use)
    }

    private fun use(switch: ModelSwitch) {
        useModel(switch.model, switch.use)
        switch.romWarning?.let(ui::report)
    }

    /** [choice] if it's one of [model]'s alternatives ([BootRoms.choicesFor]); else null. */
    private fun ownChoice(model: MachineModel, choice: RomChoice?): RomChoice? =
        choice?.takeIf { it in roms.choicesFor(model) }

    /**
     * Whether [model]'s ROMs are there to start it ([romChoice]: the one
     * alternative the game needs; null: any). If not, ROM setup opens with
     * [prefix] and what's missing, or says which ROM the game runs on.
     */
    private fun hasRoms(model: MachineModel, withMedia: Set<SlotId>, romChoice: RomChoice?, prefix: String): Boolean =
        roms.ensure(model, withMedia, romChoice, if (romChoice != null) "This game runs on ${romChoice.title}. Missing: " else prefix)

    /**
     * BOOT a game: puts the disk in the booting slot of the game's machine
     * that takes it ([bootSlotFor]: a floppy's, a hard disk's; another
     * machine's drive may take the same format), takes out disks of
     * other games from the machine's other drives (those not in
     * [GameBoot.keepDrives]; another family's drives keep theirs),
     * then restarts the machine, or starts it if it isn't running. A hard
     * disk left in slot 7 would boot instead of D1, so it's taken out too.
     * The card's title and disk file names become the running game, so saves
     * are named after it whatever is swapped in.
     */
    suspend fun bootGame(request: GameBoot) {
        // The machine follows the game ([LastModels.forGame]): its own model,
        // else its catalog's, else its family's last used. Switching engines stops
        // the old machine first, so the new disk isn't put in a drive that
        // can't take it (an 800K disk in AppleWin's Disk II).
        val model = machineUi.current.lastModels.forGame(request.groups, request.model, request.catalogModel)
        val slot = request.disk?.let(model.slots::bootSlotFor)
            ?: return ui.report("${request.name} can't be started: this machine has no drive for it.")
        val drive = slot.id
        // The game's own model, or its catalog's, is the game's: SYS → MODEL stays what other games start on.
        val gamesOwn = request.model == GameChoice.Own(model) || (request.model == GameChoice.Default && model == request.catalogModel)
        val use = if (gamesOwn) ModelUse.GROUPS_UNCHANGED else ModelUse.GROUPS_FROM_NOW_ON
        // The game's own ROM choice is checked with the model's: a missing one changes nothing.
        val switchTo = if (model == machineUi.current.model) null
            else checkModel(model, setOf(drive), ownChoice(model, request.romChoice), use) ?: return
        val switching = switchTo != null
        if (!switching) refreshFirmware(drive)
        // Read before anything changes: a disk that can't be leaves the running game alone.
        val disk = disks.read(request.uri, request.name, drive, model) ?: return
        if (switchTo != null) {
            use(switchTo)
            if (machine.alive) stop()
        }
        if (!disks.put(disk, request.folderPath)) return
        // Only the model's own drives: another family's keep their media for its next start.
        val others = model.slots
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
            request.familyStart != null || !machine.resetStartsDisks
        val game = RunningGame(request.title, request.name, request.folderPath, request.gameDisks)
        if (machine.alive && !restart) {
            machine.warmReset()
            running.update { game }
        } else if (switching) {
            // switchModel checked the new model's ROMs just now.
            ui.report(boot(game, request.romChoice, request.familyStart))
        } else {
            bootDrives(game, request.romChoice, request.familyStart)?.let(ui::report)
        }
    }

    /** What RESET does now (see [MachineController.resetAction]). */
    fun resetAction(): ResetAction =
        machine.resetAction(running = machineUi.current.emuRunning, withMedia = slotsWithMedia(machineUi.current.model))

    /** RESET on a running machine. It starts what's in the drives: that becomes the running game. */
    suspend fun warmReset() {
        running.update { gameFromDrives() }
        machine.warmReset()
    }

    /**
     * RESET that needs a boot ([action] is RESTART or COLD_BOOT): a restart
     * replaces the running machine; a cold boot is skipped if something else
     * (a save state) started a machine while it waited its turn.
     */
    suspend fun bootForReset(action: ResetAction) {
        if (action == ResetAction.COLD_BOOT && machineUi.current.emuRunning) return
        bootFromDrives()?.let(ui::report)
    }

    /** [model]'s drives with a disk in them: their media decide which firmware it needs. */
    private fun slotsWithMedia(model: MachineModel): Set<SlotId> =
        model.slots.filter { drives.hasDisk(it.id) }.mapTo(HashSet()) { it.id }
}
