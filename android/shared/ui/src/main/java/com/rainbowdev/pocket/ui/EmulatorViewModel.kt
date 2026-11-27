package com.rainbowdev.pocket.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rainbowdev.pocket.controls.ControllerInput
import com.rainbowdev.pocket.controls.ControllerPrompt
import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.FrameSource
import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineJobs
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachinePolls
import com.rainbowdev.pocket.core.MachineScreen
import com.rainbowdev.pocket.core.MachineSettings
import com.rainbowdev.pocket.core.MachineSettingsUi
import com.rainbowdev.pocket.core.MachineTerms
import com.rainbowdev.pocket.core.MachineUi
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelUse
import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.core.Notice
import com.rainbowdev.pocket.core.PauseReason
import com.rainbowdev.pocket.core.PictureShape
import com.rainbowdev.pocket.core.PowerOnKeys
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.SoundCardUi
import com.rainbowdev.pocket.core.TapeDeckShown
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.UiFeedback
import com.rainbowdev.pocket.core.keptControlPorts
import com.rainbowdev.pocket.core.part
import com.rainbowdev.pocket.design.hints.HintController
import com.rainbowdev.pocket.family.FamilyScreens
import com.rainbowdev.pocket.family.FamilyWiring
import com.rainbowdev.pocket.input.AppTicker
import com.rainbowdev.pocket.input.Buzzer
import com.rainbowdev.pocket.input.CapturedMouse
import com.rainbowdev.pocket.input.ClipboardPaste
import com.rainbowdev.pocket.input.HapticsSettings
import com.rainbowdev.pocket.input.HapticsUi
import com.rainbowdev.pocket.input.KeyInputHandler
import com.rainbowdev.pocket.input.MachineDial
import com.rainbowdev.pocket.input.MachineMouse
import com.rainbowdev.pocket.input.MouseUi
import com.rainbowdev.pocket.input.PasteStyle
import com.rainbowdev.pocket.input.PasteUi
import com.rainbowdev.pocket.input.PreparedPaste
import com.rainbowdev.pocket.input.TouchDial
import com.rainbowdev.pocket.input.TouchHaptics
import com.rainbowdev.pocket.input.TouchKeys
import com.rainbowdev.pocket.library.QuickSwapMenu
import com.rainbowdev.pocket.media.DiskOperations
import com.rainbowdev.pocket.media.DiskSnapshots
import com.rainbowdev.pocket.media.DocumentDiskFolder
import com.rainbowdev.pocket.media.DriveDisplay
import com.rainbowdev.pocket.media.Drives
import com.rainbowdev.pocket.media.DrivesUi
import com.rainbowdev.pocket.media.TapeDeckControls
import com.rainbowdev.pocket.roms.AppRoms
import com.rainbowdev.pocket.roms.RomOrigin
import com.rainbowdev.pocket.roms.RomScreen
import com.rainbowdev.pocket.roms.RomSpec
import com.rainbowdev.pocket.roms.RomStatus
import com.rainbowdev.pocket.roms.RomUi
import com.rainbowdev.pocket.saves.AppSaveFiles
import com.rainbowdev.pocket.saves.AppSaveList
import com.rainbowdev.pocket.saves.BootActions
import com.rainbowdev.pocket.saves.GameBookmarkManager
import com.rainbowdev.pocket.saves.GameSaves
import com.rainbowdev.pocket.saves.MachineBoot
import com.rainbowdev.pocket.saves.OfferOccasion
import com.rainbowdev.pocket.saves.RunningGame
import com.rainbowdev.pocket.saves.SaveFiles
import com.rainbowdev.pocket.saves.SaveStateActions
import com.rainbowdev.pocket.saves.SaveStateCapture
import com.rainbowdev.pocket.saves.SaveStateDiskExporter
import com.rainbowdev.pocket.saves.SaveStateDisks
import com.rainbowdev.pocket.saves.SessionUi
import com.rainbowdev.pocket.saves.writeScreenThumbnail
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

/**
 * What the screen shows: each owner's part ([ScreenPart]), held in one
 * value so a frame never shows half a change.
 */
data class EmulatorUiState(
    val machine: MachineUi,
    val drives: DrivesUi = DrivesUi(),
    /** The tape deck in its light's menu, as the machine has it; null when no machine with a deck runs ([TapeDeckControls]). */
    val tapeDeck: TapeDeckShown? = null,
    val roms: RomUi = RomUi(),
    val session: SessionUi = SessionUi(),
    /**
     * The game last started by BOOT, RESET or a load; null when nothing
     * runs. Disk swaps don't change it. See [RunningGame].
     */
    val runningGame: RunningGame? = null,
    val haptics: HapticsUi = HapticsUi(),
    val shader: ShaderUi = ShaderUi(),
    /** VIEW → VIEWPORT: the picture's size, and whether it's being resized. */
    val viewport: ViewportUi = ViewportUi(),
    /** VIEW → MAGNIFIER: the lens's zoom (or OFF) and where it is. */
    val magnifier: MagnifierUi = MagnifierUi(),
    /** Set while clipboard text is being typed into the machine. */
    val paste: PasteUi? = null,
    /** The running machine's keyboard as it is now: its keys' fronts, how a paste is typed; null when nothing runs. */
    val keyboardNow: KeyboardNow? = null,
    /** The chosen model's keys' fronts as it switches on ([PowerOnKeys]): what they show while nothing runs. */
    val powerOnFronts: KeyFronts = KeyFronts.NONE,
    /** A real mouse over the picture or captured for the machine (see [CapturedMouse]). */
    val mouse: MouseUi = MouseUi(),
    /** The error dialog's text; empty when none shows ([UiFeedback.report]). */
    val errorMsg: String = ""
) {
    /** What the keys' fronts show: the running machine's, else the chosen model's at power on. */
    val keyFronts: KeyFronts get() = keyboardNow?.fronts ?: powerOnFronts

    /** The keys the running machine lights itself ([KeyboardNow.lit]); none while nothing runs. */
    val machineLitKeys: Set<String> get() = keyboardNow?.lit.orEmpty()
}

class EmulatorViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PocketApplication
    /** The machines this app runs, and their parts ([AppMachines]). */
    val machines: AppMachines = app.machines
    private val appSettings = app.settings
    private val machineStore = appSettings.machine
    private val buzzer: Buzzer = TouchHaptics(application)
    private val appRoms = AppRoms(application, machines.roms, appSettings.romFolder, bundled = app.config.bundledRoms)

    /** The models the app runs: what stored model ids name. */
    val models: ModelCatalog = machines.models

    /** SYS → MODEL's models, under their makers. */
    val makers: List<MakerModels> = machines.makers

    /** The native emulator: the one that runs the machine started last. */
    private val engine: Engine = machines.createEngine()

    /** What the screen shows, as the settings left it; each owner changes only its own part. */
    private val screenState = MutableStateFlow(
        EmulatorUiState(
            machine = models.byStoredIdOrDefault(machineStore.modelId).let { model -> MachineUi(
                fastLoading = machineStore.fastLoading,
                audioMuted = machineStore.audioMuted,
                speakerVolumePercent = machineStore.speakerVolumePercent,
                soundCard = SoundCardUi(volumePercent = machineStore.soundCardVolumePercent),
                model = model,
                lastModels = LastModels.of(models, machineStore::lastModelId, machineStore.modelId),
                videoMode = model.videoModes?.let(machineStore::videoMode),
                showBorder = machineStore.showBorder,
                pickedControlPorts = machineStore.keptControlPorts(model)
            ) },
            roms = RomUi(statuses = appRoms.statuses(), folder = appRoms.folder),
            session = SessionUi(onStart = appSettings.session.mode),
            haptics = HapticsSettings.shown(appSettings.haptics, buzzer),
            shader = ShaderSettingsUi.shown(appSettings.view),
            viewport = ViewportSettingsUi.shown(appSettings.view),
            magnifier = MagnifierSettingsUi.shown(appSettings.view)
        )
    )
    val state: StateFlow<EmulatorUiState> = screenState.asStateFlow()

    /** How the shared texts name the machine chosen now: every screen's LocalMachineTerms. */
    val machineTerms: StateFlow<MachineTerms> = state.map { it.machine.model.terms }
        .stateIn(viewModelScope, SharingStarted.Eagerly, screenState.value.machine.model.terms)

    private val machineUi = screenState.part({ it.machine }) { s, part -> s.copy(machine = part) }
    private val drivesUi = screenState.part({ it.drives }) { s, part -> s.copy(drives = part) }
    private val tapeDeckUi = screenState.part({ it.tapeDeck }) { s, part -> s.copy(tapeDeck = part) }
    private val keyboardNowUi = screenState.part({ it.keyboardNow }) { s, part -> s.copy(keyboardNow = part) }
    private val romUi = screenState.part({ it.roms }) { s, part -> s.copy(roms = part) }
    private val sessionUi = screenState.part({ it.session }) { s, part -> s.copy(session = part) }
    private val runningGame = screenState.part({ it.runningGame }) { s, part -> s.copy(runningGame = part) }

    /** Reports, toasts and unavailable disks (see [UiFeedback]). */
    private val ui = UiFeedback(screenState.part({ it.errorMsg }) { s, part -> s.copy(errorMsg = part) })

    /** SYS → HAPTICS (see [HapticsSettings]). */
    val haptics = HapticsSettings(screenState.part({ it.haptics }) { s, part -> s.copy(haptics = part) }, appSettings.haptics, buzzer)

    /** VIEW → SHADER and its settings (see [ShaderSettingsUi]). */
    val shaderSettings = ShaderSettingsUi(screenState.part({ it.shader }) { s, part -> s.copy(shader = part) }, appSettings.view)
    val viewport = ViewportSettingsUi(screenState.part({ it.viewport }) { s, part -> s.copy(viewport = part) }, appSettings.view)
    val magnifier = MagnifierSettingsUi(screenState.part({ it.magnifier }) { s, part -> s.copy(magnifier = part) }, appSettings.view)

    /** The drives as boot, disk and save code see them (see [Drives]). */
    private val drives: Drives = app.drives

    /** Every family's drives, for the screens (a machine's own are its model's). */
    val slots: List<MediaSlot> get() = drives.slots

    fun slot(id: SlotId): MediaSlot = drives.slot(id)

    /** The user's file [drive]'s disk came from (and writes back to); null when empty or a save's private copy. */
    fun diskSource(drive: SlotId): String? = drives.sourceUri(drive)

    /** What the drive bar shows between drive-light polls (see [DriveDisplay]). */
    private val driveDisplay = DriveDisplay(drives, drivesUi, running = { nativeAlive })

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
        keyboard = { machineUi.current.keyboard },
        stickPort = { machineUi.current.stickPort },
        touchHaptic = haptics::keyPressed,
        ticker = AppTicker()
    )

    /** The on-screen keyboards' keys (FULL, SPLIT), through [keyInput]: held, tapped for the next key, held to lock. */
    val touchKeys = TouchKeys(keyInput, buzz = haptics::keyPressed)

    /** Game controllers, through [keyInput]; the screen sets their map ([ControllerInput.setMap]). */
    val controllerInput = ControllerInput(keyInput)

    /** The "Controller found" dialog; NO lasts for this run (the ViewModel outlives rotations). */
    val controllerPrompt = ControllerPrompt(
        loadAsked = { appSettings.controls.controllersAsked },
        saveAsked = { appSettings.controls.controllersAsked = it }
    )

    /** HELP → HINTS (HINTS_DESIGN.md); the ViewModel outlives rotations, so no hint shows twice. */
    val hints = HintController(appSettings.hints) { app.hints.of(machineUi.current.model) }

    // --- The machine's mouse (touchpads, mouse buttons; a real mouse, CapturedMouse) ---

    /** Move / button. Presses only while game input is on; a release always goes through. */
    private fun mouseMove(dx: Int, dy: Int, held: MouseButtons) {
        if (!machine.alive) return
        if (!held.none && !machine.acceptsGameKeys()) return
        engine.capabilities.mouse?.move(dx, dy, held)
    }

    private fun mouseSync() {
        if (machine.acceptsGameKeys()) engine.capabilities.mouse?.sync()
    }

    // --- The machine's dial (DIALs, PADDLE FIREs) ---

    /** Turn / fire ([KeyInputHandler.setDial]); fires only while game input is on. */
    private fun dialSet(turn: Float, firing: Boolean) {
        keyInput.setDial(turn, firing && machine.acceptsGameKeys())
    }


    /** True while a native machine exists and accepts calls. */
    val nativeAlive: Boolean get() = machine.alive

    /** Where [model]'s ROMs come from with [statuses] (the ROM screen's): SYS → ROMS. */
    fun romOrigin(model: MachineModel, statuses: List<RomStatus>): RomOrigin = machines.roms.originOf(model, statuses)

    /** [model]'s picture with VIEW → BORDER at [showBorder], in its screen's shape ([com.rainbowdev.pocket.ui.GameLayout]). */
    fun pictureShape(model: MachineModel, showBorder: Boolean): PictureShape = machine.pictureShape(model, showBorder)

    /**
     * Native start/stop/save/load run here, off the main thread, one at a time.
     * Even if an operation is cancelled mid-way, the stop as the app closes
     * ([MachineBoot.abandon]) is queued behind it on this same thread.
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

    /** Machine operations the screen starts, one at a time (see [MachineJobs]). */
    private val jobs = MachineJobs(machine, viewModelScope)
    /** The tape deck in its light's menu. */
    private val tapeDeck = TapeDeckControls(machine, tapeDeckUi, AppLog.android("TapeDeck"))

    /** The machine's mouse, shared by every touchpad, mouse button and the captured mouse. */
    val machineMouse = MachineMouse(send = ::mouseMove, sync = ::mouseSync)

    private val capturedMouseHand = machineMouse.hand()

    /** The machine's dial, shared by every DIAL and PADDLE FIRE, with what a hand feels. */
    val touchDial = TouchDial(
        dial = MachineDial(send = ::dialSet),
        press = haptics::keyPressed,
        tick = haptics::dialTick,
        stop = haptics::dialStop
    )

    /** A USB or Bluetooth mouse, captured by clicking the picture (see [CapturedMouse]). */
    val capturedMouse = CapturedMouse(
        machineButtons = { if (machine.alive) engine.capabilities.mouse?.buttons ?: 0 else 0 },
        gameInput = machine::acceptsGameKeys,
        move = capturedMouseHand::move,
        sync = capturedMouseHand::sync,
        shown = { mouse -> screenState.update { it.copy(mouse = mouse) } },
        notice = { text -> ui.notice(text, long = true) },
        terms = { machineUi.current.model.terms }
    )

    /** Speed, sound and video mode: applied to the machine and kept (see [MachineSettings]). */
    private val settings = MachineSettings(machine, machineStore)

    /** SYS → MODEL, SPEED, AUDIO and VIDEO (see [MachineSettingsUi]). */
    val machineSettings = MachineSettingsUi(machineUi, ui, machine, settings, machineStore, AppLog.android(LOG_TAG))

    /** SYS → ROMS and the ROM side of every boot (see [RomScreen]). */
    private val roms = RomScreen(romUi, appRoms, appRoms, machines.roms, exclusive = jobs::launch, downloads = app.romDownloads)

    /** The keys' fronts while nothing runs (see [PowerOnKeys]). */
    private val powerOnKeys = PowerOnKeys(screenState.part({ it.powerOnFronts }) { s, part -> s.copy(powerOnFronts = part) }, machines.powerOnFronts, roms)

    /** Disks in and out, WRITE PROTECT, write-back (see [DiskOperations]). */
    private val disks = DiskOperations(
        machine = machine,
        drives = drives,
        currentModel = { machineUi.current.model },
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
        onDiskActivity = driveDisplay::showActivity,
        onKeyboard = { now -> keyboardNowUi.update { now } },
        onTapeDeck = tapeDeck::show,
        onNotice = { text -> ui.notice(text, long = true) },
        log = AppLog.android("MachinePolls")
    )

    /** The families' own owners: their start steps and their parts of the screens. */
    private val familyOwners = machines.createOwners(
        FamilyWiring(application, drives, { machineUi.current.model }, ui, driveDisplay, machine, viewModelScope) { boot.bootFromDrives() }
    )

    /** Boot, RESET, model switch, BOOT a game (see [MachineBoot]). */
    private val boot: MachineBoot = MachineBoot(
        machine = machine,
        drives = drives,
        disks = disks,
        machineUi = machineUi,
        running = runningGame,
        session = sessionUi,
        ui = ui,
        display = driveDisplay,
        polls = polls,
        roms = roms,
        startSteps = familyOwners.startSteps,
        useModel = machineSettings::useModel,
        capsLock = { keyInput.capsLockActive },
        onStarted = {
            keyInput.machineStarted()
            machineSettings.readSoundCard()
        }
    )

    /** RESET, SYS → MODEL, a sound card switched, BOOT on a game card (see [BootActions]). */
    val bootActions = BootActions(boot, machineSettings, ui, jobs, viewModelScope, powerOff = { saves.powerOff(saves.sessionControls) })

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

    /** Clipboard text waiting in the PASTE preview dialog, and the running machine's reading of it. */
    var pastePreview by mutableStateOf<PastePreview?>(null)

    /** The open D1 / D2 quick-swap menu, if any. */
    var quickSwap by mutableStateOf<QuickSwapMenu?>(null)

    // --- ROM screen (see [RomScreen]) ---

    fun showRomSetup(message: String? = null) = roms.show(message)

    fun dismissRomSetup() = roms.dismiss()

    /** The ROM folder chosen, or SYS → ROMS → RESCAN: [folder] is its document tree URI. */
    fun importRomFolder(folder: String) = roms.importFolder(folder)

    /** ROM SETUP's folder picker chose [folder] (see [RomScreen.folderPicked]). */
    fun romFolderPicked(folder: String) = roms.folderPicked(folder)

    fun romFolderPickCancelled() = roms.folderPickCancelled()

    /** ROM SETUP's GET for [spec]: fetched into the ROM folder. */
    fun getRom(spec: RomSpec) = roms.get(spec)

    fun dismissError() = ui.dismissReport()

    /** The families' rows and dialogs in the shared screens. */
    val familyScreens: FamilyScreens get() = familyOwners.screens

    // --- Save states (see [GameSaves]) ---

    private val bookmarkManager = GameBookmarkManager(application, machines.saves)

    /** Save states' own files (see [SaveFiles]). */
    private val saveFiles = AppSaveFiles(bookmarkManager)

    private val diskExporter = SaveStateDiskExporter(
        openFolder = { DocumentDiskFolder.open(getApplication(), appSettings.diskFolder.diskFolderUri) },
        snapshots = DiskSnapshots { bookmarkManager.diskSnapshotFile(it) }
    )

    /** Loading and saving states, and the last session (see [GameSaves]). */
    private val saves = GameSaves(
        machine = machine,
        boot = boot,
        disks = disks,
        machineUi = machineUi,
        shown = sessionUi,
        ui = ui,
        display = driveDisplay,
        shader = shaderSettings,
        list = AppSaveList(bookmarkManager),
        capture = SaveStateCapture(drives, saveFiles),
        stateDisks = SaveStateDisks(drives, saveFiles),
        models = models,
        roms = machines.roms,
        useModel = { model -> machineSettings.useModel(model, ModelUse.GROUPS_FROM_NOW_ON) },
        sessionSetting = appSettings.session
    )

    /** ▶ LOAD, SAVE, EXPORT FILES and the last session (see [SaveStateActions]). */
    val saveStates = SaveStateActions(
        saves = saves,
        shelf = bookmarkManager,
        exporter = diskExporter,
        machine = machine,
        jobs = jobs,
        scope = viewModelScope
    )

    /** SET AS PICTURE and WORDS read the screen (see [MachineScreen]). */
    val screen = MachineScreen(machine, writePicture = ::writeScreenThumbnail)

    /** The running machine's frames, for the game picture ([com.rainbowdev.pocket.ui.EmulatorSurfaceView]). */
    val frames: FrameSource get() = machine.frames

    // --- Disk operations (see [DiskOperations]) ---

    /** [folderPath]: where the disk sits in the disk folder ("Games/x.dsk"), if known. */
    fun loadDiskFromUri(uri: Uri, name: String?, targetDrive: SlotId, folderPath: String? = null) {
        jobs.launch {
            // A slot with its own controller (the hard disk) needs its firmware: pick up a newly added one.
            boot.refreshFirmware(targetDrive)
            disks.insert(uri.toString(), name, targetDrive, folderPath)
        }
    }

    /** See [DiskOperations.setWriteProtect]. */
    fun setWriteProtect(drive: SlotId, on: Boolean) {
        jobs.launch { disks.setWriteProtect(drive, on) }
    }

    fun pressTapeKey(key: TapeKey) {
        jobs.launch { tapeDeck.press(key) }
    }

    fun ejectDrive(drive: SlotId) {
        jobs.launch { disks.eject(drive) }
    }

    /**
     * Saves changed disks to the user's files when the app goes to the
     * background. The emulator stays paused until they are saved, even if
     * the app comes straight back.
     */
    fun saveDisksForBackground() {
        jobs.launchHeld { disks.writeBackAll() }
    }

    // --- Settings (see [machineSettings]) ---

    fun setModelForRestore(model: MachineModel) = machineSettings.useModel(model, ModelUse.GROUPS_FROM_NOW_ON)

    // --- Clipboard paste ---

    private val clipboardPaste = ClipboardPaste(
        engine = engine,
        scope = viewModelScope + Dispatchers.Default,
        alive = { nativeAlive },
        fastestSpeedPercent = { settings.fastestSpeedPercent(machineUi.current.model) },
        userSpeedPercent = { machineUi.current.speedPercent },
        onProgress = { progress -> screenState.update { it.copy(paste = progress) } }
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

    override fun onCleared() {
        super.onCleared()
        boot.abandon()
        // The control thread ends once what's queued on it, the stop last, has run.
        controlExecutor.shutdown()
    }

    // Kept last on purpose: Kotlin runs property initialisers and init
    // blocks in file order, so everything this touches (roms,
    // bookmarkManager, ...) must already be declared above it.
    init {
        // The kept model's speeds and its speed pick (the state above starts at normal speed).
        // It may be a game's own model: its group's stays as it was.
        machineSettings.useModel(machineUi.current.model, ModelUse.GROUPS_UNCHANGED)
        // The drives outlive the ViewModel (they're the app's): show what they hold.
        driveDisplay.disksChanged()
        roms.showIfMissing(machineUi.current.model)
        powerOnKeys.follow(viewModelScope, chosen = state.map { it.machine.model }, roms = state.map { it.roms.statuses }, queue = jobs::launch)
        // A new ViewModel means the app was closed: offer the last session.
        saveStates.offerSession(OfferOccasion.APP_START)
        // An engine whose process ended by itself: stop it and offer the session.
        polls.stoppedByItself.onEach { saveStates.stoppedByItself() }.launchIn(viewModelScope)
    }

    companion object {
        private const val LOG_TAG = "EmulatorViewModel"
    }
}
