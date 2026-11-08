package com.pocket6502.core

import android.app.Application
import com.pocket6502.custominput.ControllerInput
import com.pocket6502.custominput.ControllerPrompt
import com.pocket6502.hints.HintController
import com.pocket6502.hints.HintStore
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocket6502.Pocket6502Application
import com.pocket6502.disk.AppDrives
import com.pocket6502.disk.DiskSnapshots
import com.pocket6502.disk.DocumentDiskFolder
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.GameBookmarkManager
import com.pocket6502.disk.QuickSwapMenu
import com.pocket6502.disk.RunningGame
import com.pocket6502.disk.SaveStateDiskExporter
import com.pocket6502.input.KeyboardLayout
import com.pocket6502.input.CapturedMouse
import com.pocket6502.input.MachineMouse
import com.pocket6502.input.MouseUi
import com.pocket6502.input.KeyInputHandler
import com.pocket6502.input.PreparedPaste
import com.pocket6502.input.TouchHaptics
import com.pocket6502.roms.RomStatus
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext

/** Touch-control vibration settings, shown in INPUT → HAPTICS. */
data class HapticsUi(
    val enabled: Boolean = false,
    val strengthPercent: Int = TouchHaptics.DEFAULT_STRENGTH_PERCENT,
    val lengthMs: Int = TouchHaptics.DEFAULT_LENGTH_MS,
    /** False on devices with no vibration motor: the menu says so. */
    val available: Boolean = true,
    /** False when the phone can only buzz at one strength: STRENGTH is greyed out. */
    val strengthAdjustable: Boolean = true
)

/** The last session on offer: [atOnce] loads it straight away (AUTO RESUME), else the CONTINUE panel shows it. */
data class SessionOffer(val session: GameBookmark, val atOnce: Boolean)

data class EmulatorUiState(
    val emuRunning: Boolean = false,
    val nativeReady: Boolean = false,
    val errorMsg: String = "",
    /** The current model's speed: percent of its stock speed ([MachineSpeeds]). */
    val speedPercent: Int = MachineSpeeds.STOCK_PERCENT,
    /** The current model's speed menu choices its engine can run (see MachineSettings.speedPresets). */
    val speedPresets: List<Int> = emptyList(),
    val audioMuted: Boolean = false,
    val speakerVolumePercent: Int = Pocket6502Constants.DEFAULT_VOLUME_PERCENT,
    /** The model's sound card ([MachineModel.soundCard]): its volume, and whether a switched one is in. */
    val soundCard: SoundCardUi = SoundCardUi(),
    val model: MachineModel,
    /** Each group's model in use or last used: a game starts on its group's. */
    val lastModels: LastModels,
    /** VIEW → VIDEO's pick, kept for the models that have modes ([MachineModel.videoModes]). */
    val videoMode: VideoModeChoice,
    /** VIEW → BORDER, on a model with one ([MachineModel.hasBorder]). */
    val showBorder: Boolean = true,
    val videoShader: ShaderSpec = ShaderCatalog.OFF,
    /** Slider percent per shader setting, keyed by [ShaderCatalog.settingKey]. */
    val shaderSettingPercents: Map<String, Int> = emptyMap(),
    /** The name of the disk in each drive that has one. */
    val media: Map<SlotId, String> = emptyMap(),
    /** Where each drive's disk sits in the disk folder ("Games/x.dsk"), by drive, when known. */
    val driveFolderPaths: Map<SlotId, String> = emptyMap(),
    val diskActivity: DriveActivity = DriveActivity.IDLE,
    /** Every ROM's state, as the ROM screen lists them. */
    val romStatuses: List<RomStatus> = emptyList(),
    val showRomSetup: Boolean = false,
    val romSetupBusy: Boolean = false,
    val romSetupMessage: String? = null,
    /** The ROM folder the user chose (a document tree URI), or null. */
    val romFolder: String? = null,
    val haptics: HapticsUi = HapticsUi(),
    /** Set while clipboard text is being typed into the machine. */
    val paste: PasteUi? = null,
    /** The last session, offered after the app was closed (CONTINUE, or resumed at once). */
    val sessionOffer: SessionOffer? = null,
    /** GAME → AUTOSAVE SESSION. */
    val sessionOnStart: SessionOnStart = SessionOnStart.DEFAULT,
    /**
     * The game last started by BOOT, RESET or a load; null when nothing
     * runs. Disk swaps don't change it. See [RunningGame].
     */
    val runningGame: RunningGame? = null,
    /** A real mouse over the picture or captured for the machine (see [CapturedMouse]). */
    val mouse: MouseUi = MouseUi(),
    /** The IIgs System disk chosen, or null (IIGS_DESIGN.md section 7). */
    val iigsSystemDisk: IigsSystemDisk.Ref? = null,
    /** The chosen System disk wasn't there when last looked for (renamed, moved or deleted). */
    val iigsSystemDiskMissing: Boolean = false,
    /** A IIgs game needs the System disk: asks the user to choose it (CHOOSE DISK / START WITHOUT). */
    val iigsSystemDiskQuestion: String? = null
) {
    val keyboard: KeyboardLayout
        get() = model.keyboard

    /** The name of the disk in [drive], or null when it's empty. */
    fun diskIn(drive: SlotId): String? = media[drive]

    /** The model's sound card is in now: always, or a switched one when switched on. */
    val hasSoundCard: Boolean
        get() = model.soundCard?.let { !it.switched || soundCard.on == true } ?: false
}

/**
 * SYS → AUDIO's sound card: [volumePercent] (one setting for every model's
 * card), and whether a switched card is in: null when not known (no model
 * with it has run since the app started).
 */
data class SoundCardUi(
    val volumePercent: Int = Pocket6502Constants.DEFAULT_VOLUME_PERCENT,
    val on: Boolean? = null
)

class EmulatorViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as Pocket6502Application
    private val prefs = app.preferencesManager
    private val diskSlots = app.diskSlotManager
    private val hapticsStore = AppHapticsStore(prefs)
    private val buzzer: Buzzer = TouchHaptics(application)
    private val appRoms = AppRoms(application, AppleRoms.catalog, prefs)

    /** The models the app runs: SYS → MODEL, and what stored model ids name. */
    val models: ModelCatalog = AppleModel.CATALOG

    /** The native emulator: AppleWin or KEGS, whichever runs the machine started last ([AppleEngines]). */
    private val engine: Engine = AppleEngines.switch()

    /** What the screen is told (see [UiFeedback]). */
    private val ui = UiFeedback(
        EmulatorUiState(
            audioMuted = prefs.audioMuted,
            speakerVolumePercent = prefs.speakerVolumePercent,
            soundCard = SoundCardUi(volumePercent = prefs.soundCardVolumePercent),
            model = models.byStoredIdOrDefault(prefs.modelId),
            lastModels = AppleModel.lastModels(prefs.lastModelId(AppleModel.APPLE_II_GROUP), prefs.modelId),
            videoMode = VideoMode.fromIndexOrDefault(prefs.videoModeIndex),
            showBorder = prefs.showBorder,
            videoShader = ShaderCatalog.byIdOrOff(prefs.videoShaderId),
            shaderSettingPercents = prefs.shaderSettingPercents(),
            romStatuses = appRoms.statuses(),
            romFolder = appRoms.folder,
            sessionOnStart = prefs.sessionOnStart,
            iigsSystemDisk = prefs.iigsSystemDisk,
            haptics = HapticsSettings.shown(hapticsStore, buzzer)
        )
    )
    val state: StateFlow<EmulatorUiState> = ui.state

    /** SYS → HAPTICS (see [HapticsSettings]). */
    val haptics = HapticsSettings(ui, hapticsStore, buzzer)

    /** The drives as boot, disk and save code see them (see [Drives]). */
    private val drives: Drives = AppDrives(diskSlots) { ui.current.model }

    /** The machine's drives, for the screens. */
    val slots: List<MediaSlot> get() = drives.slots

    fun slot(id: SlotId): MediaSlot = drives.slot(id)

    /** The drives with a light on the drive pill. */
    val driveLights: List<MediaSlot> get() = drives.slots.filter { it.hasLight }

    /** The IIgs System disk, and putting it in D1 when a IIgs game needs it. */
    private val systemDisk = IigsSystemDiskStarter(
        drives, AppSystemDiskStore(application, prefs), AppLog.android("IigsSystemDisk")
    )

    /** What the drive bar shows between drive-light polls (see [DriveDisplay]). */
    private val driveDisplay = DriveDisplay(drives, ui, running = { nativeAlive })

    /** Toasts over the game (see [UiFeedback.notices]). */
    val notices: SharedFlow<Notice> = ui.notices

    /** Disks that couldn't be opened (see [UiFeedback.diskUnavailable]). */
    val diskUnavailable: SharedFlow<String> = ui.diskUnavailable

    /**
     * Every key press, fire button and joystick move goes through here (touch
     * controls today; physical keyboards and controllers later). Kept in the
     * ViewModel so the Activity can reach it too, e.g. to let go of all keys
     * when the app goes to the background.
     */
    val keyInput = KeyInputHandler(
        engine = engine,
        keyboard = { ui.current.keyboard },
        touchHaptic = haptics::keyPressed
    )

    /** Game controllers, through [keyInput]; the screen sets their map ([ControllerInput.setMap]). */
    val controllerInput = ControllerInput(keyInput)

    /** The "Controller found" dialog; NO lasts for this run (the ViewModel outlives rotations). */
    val controllerPrompt = ControllerPrompt(
        loadAsked = { prefs.controllersAsked },
        saveAsked = { prefs.controllersAsked = it }
    )

    /** HELP → HINTS (HINTS_DESIGN.md); the ViewModel outlives rotations, so no hint shows twice. */
    val hints = HintController(object : HintStore {
        override var enabled by prefs::hintsEnabled
        override var seen by prefs::hintsSeen
    })

    // --- IIgs mouse (touchpads, IigsTouchpad; mouse buttons; a real mouse, CapturedMouse) ---

    /** Move / button. Presses only while game input is on; a release always goes through. */
    private fun mouseMove(dx: Int, dy: Int, held: MouseButtons) {
        if (!machine.alive) return
        if (!held.none && !machine.acceptsGameKeys()) return
        engine.capabilities.mouse?.move(dx, dy, held)
    }

    private fun mouseSync() {
        if (machine.acceptsGameKeys()) engine.capabilities.mouse?.sync()
    }


    /** True while a native machine exists and accepts calls. */
    val nativeAlive: Boolean get() = machine.alive

    /** The frames [model] draws with VIEW → BORDER at [showBorder]: the picture's shape ([com.pocket6502.ui.GameLayout]). */
    fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize = machine.frameSize(model, showBorder)

    /**
     * Native start/stop/save/load run here, off the main thread, one at a time.
     * Even if an operation is cancelled mid-way, onCleared() queues its stop
     * behind it on this same thread.
     */
    private val controlExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "EmulatorControl")
    }
    private val controlDispatcher = controlExecutor.asCoroutineDispatcher()

    /**
     * The machine's life: start, stop, reset, pause. Everything that starts,
     * stops or changes the machine (boot, model switch, bookmark load/save,
     * disk mount/eject/write-back) runs inside machine.exclusive, one at a time.
     */
    private val machine = MachineController(engine, controlDispatcher)

    /** The machine's mouse, shared by every touchpad, mouse button and the captured mouse. */
    val machineMouse = MachineMouse(send = ::mouseMove, sync = ::mouseSync)

    private val capturedMouseHand = machineMouse.hand()

    /** A USB or Bluetooth mouse, captured by clicking the picture (see [CapturedMouse]). */
    val capturedMouse = CapturedMouse(
        machineButtons = { if (machine.alive) engine.capabilities.mouse?.buttons ?: 0 else 0 },
        gameInput = machine::acceptsGameKeys,
        move = capturedMouseHand::move,
        sync = capturedMouseHand::sync,
        shown = { mouse -> ui.update { it.copy(mouse = mouse) } },
        notice = { text -> ui.notice(text, long = true) }
    )

    /** Speed, sound and video mode: applied to the machine and kept (see [MachineSettings]). */
    private val settings = MachineSettings(machine, prefs)

    /** SYS → MODEL, SPEED, AUDIO and VIDEO (see [MachineSettingsUi]). */
    val machineSettings = MachineSettingsUi(ui, machine, settings, prefs, AppLog.android(LOG_TAG))

    /** SYS → ROMS and the ROM side of every boot (see [RomScreen]). */
    private val roms = RomScreen(ui, appRoms, appRoms, AppleRoms.catalog, exclusive = { block -> launchMachineOp(block) })

    /** Disks in and out, WRITE PROTECT, write-back (see [DiskOperations]). */
    private val disks = DiskOperations(
        machine = machine,
        drives = drives,
        ui = ui,
        display = driveDisplay,
        roms = roms,
        log = AppLog.android("DiskOperations")
    )

    /** Drive lights and START A PROGRAM's progress (see [MachinePolls]). */
    private val polls = MachinePolls(
        engine = engine,
        scope = viewModelScope + Dispatchers.Default,
        alive = { nativeAlive },
        onDiskActivity = { activity -> ui.update { it.copy(diskActivity = activity) } },
        onNotice = { text -> ui.notice(text, long = true) },
        log = AppLog.android("MachinePolls")
    )

    /** Boot, RESET, model switch, BOOT a game (see [MachineBoot]). */
    private val boot = MachineBoot(
        machine = machine,
        drives = drives,
        disks = disks,
        ui = ui,
        display = driveDisplay,
        polls = polls,
        roms = roms,
        startSteps = listOf(IigsSystemDiskStep(systemDisk, ui, driveDisplay), AppleProgramStartStep(drives)),
        useModel = machineSettings::useModel,
        capsLock = { keyInput.capsLockActive },
        onStarted = machineSettings::readSoundCard
    )

    /** A boot is queued or running: further RESET taps while not running are ignored. */
    @Volatile
    private var bootQueued = false

    /** The most recent model the user picked; older queued switches are skipped. */
    @Volatile
    private var requestedModelId: Int? = null

    // --- Pause (MachineController owns who wants the machine paused) ---

    fun setPaused(reason: PauseReason, paused: Boolean) {
        // A menu or dialog over the game ends a paste (going to the
        // background doesn't: it carries on when the app comes back), and
        // gives a captured mouse back to it.
        if (paused && reason != PauseReason.BACKGROUND) {
            cancelPaste()
            capturedMouse.free()
        }
        machine.setPaused(reason, paused)
    }

    /**
     * True when a physical keyboard should type into the game: it's running
     * and no menu, dialog or editor is open. Otherwise keys go to the app
     * (e.g. typing a key label or profile name).
     */
    fun acceptsGameKeys(): Boolean = machine.acceptsGameKeys()

    private val context get() = getApplication<Application>()

    // --- Short-lived popups ---
    // Kept here, not in the screen, so they survive the screen being rebuilt
    // (keyboard plugged in, split screen, fold). Not in saved state: the
    // clipboard text has no size limit and could overflow it.

    /** Clipboard text waiting in the PASTE preview dialog. */
    var pastePreview by mutableStateOf<String?>(null)

    /** The open D1 / D2 quick-swap menu, if any. */
    var quickSwap by mutableStateOf<QuickSwapMenu?>(null)

    // --- ROM screen (see [RomScreen]) ---

    fun showRomSetup(message: String? = null) = roms.show(message)

    fun dismissRomSetup() = roms.dismiss()

    /** The ROM folder chosen, or SYS → ROMS → RESCAN: [folder] is its document tree URI. */
    fun importRomFolder(folder: String) = roms.importFolder(folder)

    fun dismissError() = ui.dismissReport()

    // --- Boot & lifecycle (see [MachineBoot]) ---

    private fun launchMachineOp(block: suspend () -> Unit): Job =
        viewModelScope.launch { machine.exclusive { block() } }

    // --- IIgs System disk (see [SystemDiskScreen]) ---

    private val systemDiskScreen = SystemDiskScreen(ui, systemDisk, machine, boot)

    fun dismissIigsSystemDiskQuestion() = systemDiskScreen.dismissQuestion()

    fun chooseIigsSystemDisk(uri: Uri, name: String, folderPath: String?) {
        launchMachineOp { systemDiskScreen.choose(uri.toString(), name, folderPath) }
    }

    fun clearIigsSystemDisk() = systemDiskScreen.clear()

    fun checkIigsSystemDisk() {
        viewModelScope.launch { systemDiskScreen.checkStillThere() }
    }

    fun resetOrBoot() {
        val action = boot.resetAction()
        if (action == ResetAction.WARM_RESET) {
            viewModelScope.launch { boot.warmReset() }
            return
        }
        // A fast double tap must not boot twice.
        if (bootQueued) return
        bootQueued = true
        launchMachineOp {
            try {
                boot.bootForReset(action)
            } finally {
                bootQueued = false
            }
        }
    }

    // --- Save states (see [GameSaves]) ---

    private val bookmarkManager = GameBookmarkManager(application, AppleSaves.codec)

    /** The save states in ▶ LOAD (null until [refreshSaves] first reads them), newest first. */
    val savedGames: StateFlow<List<GameBookmark>?> get() = bookmarkManager.saves

    /** The last session (AUTOSAVE SESSION), if one is kept. */
    val lastSession: StateFlow<GameBookmark?> get() = bookmarkManager.session

    /** Save states' own files (see [SaveFiles]). */
    private val saveFiles = AppSaveFiles(bookmarkManager)

    private val diskExporter = SaveStateDiskExporter(
        openFolder = { DocumentDiskFolder.open(getApplication(), prefs.diskFolderUri) },
        snapshots = DiskSnapshots { bookmarkManager.diskSnapshotFile(it) }
    )

    /** Loading and saving states, and the last session (see [GameSaves]). */
    private val saves = GameSaves(
        machine = machine,
        boot = boot,
        disks = disks,
        ui = ui,
        display = driveDisplay,
        list = AppSaveList(bookmarkManager),
        capture = SaveStateCapture(drives, saveFiles),
        stateDisks = SaveStateDisks(drives, saveFiles),
        models = models,
        roms = AppleRoms.catalog,
        useModel = machineSettings::useModel,
        sessionSetting = object : SessionSetting {
            override var mode by prefs::sessionOnStart
        }
    )

    /** See [GameSaves.prepareLaunch]. The caller keeps the emulator paused until the launch or its cancel. */
    suspend fun prepareBookmarkLaunch(bookmark: GameBookmark): SaveStateDisks.Check =
        machine.exclusive { saves.prepareLaunch(bookmark) }

    /** See [GameSaves.launch]. Only after [prepareBookmarkLaunch]. */
    fun launchBookmark(
        bookmark: GameBookmark,
        allowRollback: Boolean,
        confirmedMissing: List<String> = emptyList()
    ) {
        launchMachineOp { saves.launch(bookmark, allowRollback, confirmedMissing) }
    }

    /** EXPORT DISKS, step 1: what would be written and what would be replaced. */
    suspend fun checkDiskExport(bookmark: GameBookmark): SaveStateDiskExporter.Check =
        withContext(Dispatchers.IO) { diskExporter.check(bookmark) }

    /**
     * EXPORT DISKS, step 2: write the save state's disks into the disk folder.
     * Held in machine.exclusive so it never races a write-back to the same file.
     */
    suspend fun exportDisks(items: List<SaveStateDiskExporter.Item>): SaveStateDiskExporter.Result =
        machine.exclusive {
            withContext(Dispatchers.IO) { diskExporter.export(items) }
        }

    /**
     * Saves the running game as a bookmark (see [GameSaves.saveGame]), with
     * the emulator held paused from the moment of the tap.
     */
    suspend fun bookmarkCurrentGame(controls: SavedControls): GameSaves.BookmarkResult = machine.holdingPause {
        // Hold the pause first, so the state saved is the moment of the tap
        // even if another operation is still finishing.
        machine.exclusive { saves.saveGame(controls) }
    }

    // --- Resume where you left off ---

    fun setSessionControls(controls: SavedControls) {
        saves.sessionControls = controls
    }

    /**
     * Saves the running game as the last session ([GameSaves.saveSession])
     * when the app leaves the screen. Queued behind the disk saving that
     * leaving already started, with the machine held paused.
     */
    fun saveSessionForBackground() {
        if (!saves.savesSessions) return
        val controls = saves.sessionControls
        // Take the hold now, not when the operation gets its turn.
        machine.hold()
        launchMachineOp {
            try {
                saves.saveSession(controls)
            } finally {
                machine.release()
            }
        }
    }

    /** SYS → POWER OFF ([GameSaves.powerOff]): BOOT starts it again; CONTINUE brings the game back. */
    fun powerOff() {
        val controls = saves.sessionControls
        launchMachineOp {
            if (saves.powerOff(controls)) offerSessionIfAny(OfferOccasion.POWERED_OFF)
        }
    }

    /** See [GameSaves.closeSessionOffer]: the ✕, or CONTINUE taken (the caller loads the session). */
    fun closeSessionOffer() = saves.closeSessionOffer()

    /** GAME → AUTOSAVE SESSION (see [GameSaves.setSessionOnStart]). */
    fun setSessionOnStart(mode: SessionOnStart) = saves.setSessionOnStart(mode)

    /** Reads the save list into [savedGames] (off the main thread). */
    fun refreshSaves() {
        viewModelScope.launch(Dispatchers.IO) { bookmarkManager.refreshSaves() }
    }

    /** Deletes a save state and its files; the list updates by itself. */
    fun deleteSave(id: String) = deleteSaves(setOf(id))

    /** Deletes several save states at once (the list's SELECT → DELETE). */
    fun deleteSaves(ids: Set<String>) {
        viewModelScope.launch(Dispatchers.IO) { bookmarkManager.deleteMany(ids) }
    }

    private fun offerSessionIfAny(occasion: OfferOccasion) {
        viewModelScope.launch { saves.offerSession(occasion) }
    }

    /** SET AS PICTURE and WORDS read the screen (see [MachineScreen]). */
    val screen = MachineScreen(machine, writePicture = ::writeScreenThumbnail)

    /** The running machine's frames, for the game picture ([com.pocket6502.ui.EmulatorSurfaceView]). */
    val frames: FrameSource get() = machine.frames

    // --- Disk operations (see [DiskOperations]) ---

    /** [folderPath]: where the disk sits in the disk folder ("Games/x.dsk"), if known. */
    fun loadDiskFromUri(uri: Uri, name: String?, targetDrive: SlotId, folderPath: String? = null) {
        launchMachineOp {
            // A slot with its own controller (the hard disk) needs its firmware: pick up a newly added one.
            boot.refreshFirmware(targetDrive)
            disks.insert(uri.toString(), name, targetDrive, folderPath)
        }
    }

    /** BOOT on a game card (see [MachineBoot.bootGame]). */
    fun bootDisk(request: GameBoot) {
        launchMachineOp { boot.bootGame(request) }
    }

    /** See [DiskOperations.setWriteProtect]. */
    fun setWriteProtect(drive: SlotId, on: Boolean) {
        launchMachineOp { disks.setWriteProtect(drive, on) }
    }

    fun ejectDrive(drive: SlotId) {
        launchMachineOp { disks.eject(drive) }
    }

    /**
     * Saves changed disks to the user's files when the app goes to the
     * background. The emulator stays paused until they are saved, even if
     * the app comes straight back.
     */
    fun saveDisksForBackground() {
        // Take the hold now, not when the operation gets its turn.
        machine.hold()
        launchMachineOp {
            try {
                disks.writeBackAll()
            } finally {
                machine.release()
            }
        }
    }

    // --- Settings (see [machineSettings]) ---

    fun setModelForRestore(model: MachineModel) = machineSettings.useModel(model)

    fun selectModel(modelId: Int) {
        // Taps queue up in order; only the latest pick is applied, so a quick
        // A -> B -> A ends on A with at most one reboot per applied switch.
        requestedModelId = modelId
        launchMachineOp {
            if (requestedModelId != modelId) return@launchMachineOp
            ui.report(boot.chooseModel(models.byStoredIdOrDefault(modelId)))
        }
    }

    // --- Clipboard paste ---

    private val clipboardPaste = ClipboardPaste(
        engine = engine,
        scope = viewModelScope + Dispatchers.Default,
        alive = { nativeAlive },
        fastestSpeedPercent = { settings.fastestSpeedPercent(ui.current.model) },
        userSpeedPercent = { ui.current.speedPercent },
        onProgress = { progress -> ui.update { it.copy(paste = progress) } }
    )

    /**
     * Starts typing [paste] into the machine, as [style] says (shown or not,
     * fast or at the user's speed). Returns false if the machine isn't running.
     */
    fun startPaste(paste: PreparedPaste, style: PasteStyle = PasteStyle.CLIPBOARD): Boolean =
        clipboardPaste.start(paste.keys, paste.charCount, style)

    /** Stops a paste; characters already typed stay on the Apple's screen. */
    fun cancelPaste() = clipboardPaste.cancel()

    /** SYS → AUDIO opened: a switched sound card may have been switched by the machine itself (the IIgs's Control Panel). */
    fun readSoundCard() {
        viewModelScope.launch { machineSettings.readSoundCard() }
    }

    /** SYS → AUDIO: a switched sound card in or out; the machine restarts to take it. */
    fun switchSoundCard(on: Boolean) {
        launchMachineOp {
            if (machineSettings.switchSoundCard(on)) ui.report(boot.restart())
        }
    }

    override fun onCleared() {
        super.onCleared()
        polls.stop()
        machine.abandon()
        ui.update { it.copy(romSetupBusy = false, nativeReady = false, emuRunning = false) }
        // Queued on the control thread, so it runs after any native start
        // that was already in flight when the scope was cancelled. Always
        // stop: a cancelled boot may have created a machine without marking
        // it alive. Stopping closes every image, then the disks are saved
        // (best effort: the UI is gone, but rescue copies are still kept).
        controlExecutor.execute {
            engine.stop()
            diskSlots.writeBackAll()
        }
        controlExecutor.shutdown()
    }

    // Kept last on purpose: Kotlin runs property initialisers and init
    // blocks in file order, so everything this touches (roms,
    // bookmarkManager, ...) must already be declared above it.
    init {
        // The kept model's speeds and its speed pick (the state above starts at normal speed).
        machineSettings.useModel(ui.current.model)
        // The drives outlive the ViewModel (they're the app's): show what they hold.
        driveDisplay.disksChanged()
        roms.showIfMissing(ui.current.model.storedId)
        // A new ViewModel means the app was closed: offer the last session.
        offerSessionIfAny(OfferOccasion.APP_START)
    }

    companion object {
        private const val LOG_TAG = "EmulatorViewModel"
    }
}
