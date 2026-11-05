package com.pocket6502.core

import android.app.Application
import com.pocket6502.custominput.ControllerInput
import com.pocket6502.custominput.ControllerPrompt
import com.pocket6502.hints.HintController
import com.pocket6502.hints.HintStore
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocket6502.BuildConfig
import com.pocket6502.Pocket6502Application
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.GameBookmarkManager
import com.pocket6502.disk.QuickSwapMenu
import com.pocket6502.disk.RunningGame
import com.pocket6502.disk.SaveStateDiskExporter
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyInputHandler
import com.pocket6502.input.PreparedPaste
import com.pocket6502.input.TouchHaptics
import com.pocket6502.words.AppleTextScreen
import com.pocket6502.roms.RomRepository
import com.pocket6502.roms.RomStatus
import java.io.File
import java.util.UUID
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
    val mockingboardVolumePercent: Int = Pocket6502Constants.DEFAULT_VOLUME_PERCENT,
    /**
     * A switched Mockingboard ([AppleModel.Mockingboard.CONTROL_PANEL]): on,
     * off, or null when not known (no IIgs has run since the app started).
     */
    val mockingboardOn: Boolean? = null,
    val appleModel: AppleModel = AppleModel.DEFAULT,
    /** The II / IIe in use, or last used when the IIgs is: Apple II games start on it ([AppleModel.forGame]). */
    val appleIIModel: AppleModel = AppleModel.DEFAULT,
    val videoMode: VideoMode = VideoMode.DEFAULT,
    val videoShader: ShaderSpec = ShaderCatalog.OFF,
    /** Slider percent per shader setting, keyed by [ShaderCatalog.settingKey]. */
    val shaderSettingPercents: Map<String, Int> = emptyMap(),
    val currentDiskPath: String? = null,
    val currentDisk2Path: String? = null,
    val currentHdPath: String? = null,
    val diskActivity: DiskActivityUi = DiskActivityUi.IDLE,
    val romStatuses: List<RomStatus> = emptyList(),
    val showRomSetup: Boolean = false,
    val romSetupBusy: Boolean = false,
    val romSetupMessage: String? = null,
    val romFolderUri: Uri? = null,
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
    /** The IIgs System disk chosen, or null (IIGS_DESIGN.md section 7). */
    val iigsSystemDisk: IigsSystemDisk.Ref? = null,
    /** The chosen System disk wasn't there when last looked for (renamed, moved or deleted). */
    val iigsSystemDiskMissing: Boolean = false,
    /** A IIgs game needs the System disk: asks the user to choose it (CHOOSE DISK / START WITHOUT). */
    val iigsSystemDiskQuestion: String? = null
) {
    val keyboardFamily: AppleKeyboardFamily
        get() = appleModel.keyboardFamily

    /** The Mockingboard is in slot 4 now: always on the II / IIe, on the IIgs when switched on. */
    val hasMockingboard: Boolean
        get() = when (appleModel.mockingboard) {
            AppleModel.Mockingboard.ALWAYS -> true
            AppleModel.Mockingboard.CONTROL_PANEL -> mockingboardOn == true
        }
}

class EmulatorViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as Pocket6502Application
    private val prefs = app.preferencesManager
    val diskSlots = app.diskSlotManager
    private val touchHaptics = TouchHaptics(application)
    /** The IIgs System disk, and putting it in D1 when a IIgs game needs it. */
    private val systemDisk = IigsSystemDiskStarter(application, diskSlots, prefs)

    /** The native emulator. Only [machine] and [keyInput] talk to it. */
    /** AppleWin or KEGS, whichever runs the machine started last (see [EngineBridge]). */
    private val bridge: EmulatorBridgeApi = EngineBridge.also {
        KegsBridge.dataDirectory = java.io.File(application.filesDir, "kegs").absolutePath
    }

    /** What the screen is told (see [UiFeedback]). */
    private val ui = UiFeedback(
        EmulatorUiState(
            audioMuted = prefs.audioMuted,
            speakerVolumePercent = prefs.speakerVolumePercent,
            mockingboardVolumePercent = prefs.mockingboardVolumePercent,
            appleModel = AppleModel.fromNativeIdOrDefault(prefs.appleModelId),
            appleIIModel = prefs.appleIIModel,
            videoMode = VideoMode.fromIndexOrDefault(prefs.videoModeIndex),
            videoShader = ShaderCatalog.byIdOrOff(prefs.videoShaderId),
            shaderSettingPercents = prefs.shaderSettingPercents(),
            romStatuses = RomRepository.statuses(application),
            romFolderUri = prefs.romFolderUri,
            sessionOnStart = prefs.sessionOnStart,
            iigsSystemDisk = prefs.iigsSystemDisk,
            haptics = HapticsUi(
                enabled = prefs.hapticsEnabled,
                strengthPercent = prefs.hapticStrengthPercent,
                lengthMs = prefs.hapticLengthMs,
                available = touchHaptics.available,
                strengthAdjustable = touchHaptics.strengthAdjustable
            )
        )
    )
    val state: StateFlow<EmulatorUiState> = ui.state

    /** The drives as boot, disk and save code see them (see [Drives]). */
    private val drives: Drives = AppDrives(diskSlots)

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
        bridge = bridge,
        keyboardFamily = { ui.current.keyboardFamily },
        touchHaptic = {
            val h = ui.current.haptics
            if (h.enabled) touchHaptics.buzz(h.strengthPercent, h.lengthMs)
        }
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

    // --- Haptics ---

    fun setHapticsEnabled(enabled: Boolean) {
        ui.update { it.copy(haptics = it.haptics.copy(enabled = enabled)) }
        prefs.hapticsEnabled = enabled
        if (enabled) testHaptic()
    }

    fun setHapticStrength(percent: Int) {
        val value = percent.coerceIn(Pocket6502Constants.PERCENT_RANGE)
        ui.update { it.copy(haptics = it.haptics.copy(strengthPercent = value)) }
        prefs.hapticStrengthPercent = value
    }

    fun setHapticLength(ms: Int) {
        val value = ms.coerceIn(TouchHaptics.MIN_LENGTH_MS, TouchHaptics.MAX_LENGTH_MS)
        ui.update { it.copy(haptics = it.haptics.copy(lengthMs = value)) }
        prefs.hapticLengthMs = value
    }

    /** One buzz with the current settings, e.g. when a slider is let go. */
    fun testHaptic() {
        val h = ui.current.haptics
        touchHaptics.buzz(h.strengthPercent, h.lengthMs)
    }

    /** One on-screen key press outside the Apple keyboard (INPUT → WORDS), if haptics are on. */
    fun keyHaptic() {
        val h = ui.current.haptics
        if (h.enabled) touchHaptics.buzz(h.strengthPercent, h.lengthMs)
    }

    // --- IIgs mouse (touchpad on the picture, IigsTouchpad) ---

    /** The running machine has a mouse (the IIgs). */
    val machineHasMouse: Boolean get() = machine.alive && bridge.hasMouse

    /** Touchpad move / button. Presses only while game input is on; a release always goes through. */
    fun mouseMove(dx: Int, dy: Int, down: Boolean) {
        if (!machine.alive) return
        if (down && !machine.acceptsGameKeys()) return
        bridge.nativeMouseMove(dx, dy, down)
    }

    fun mouseSync() {
        if (machine.acceptsGameKeys()) bridge.nativeMouseSync()
    }


    /** True while a native machine exists and accepts calls. */
    val nativeAlive: Boolean get() = machine.alive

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
    private val machine = MachineController(bridge, controlDispatcher)

    /** Speed, sound and video mode: applied to the machine and kept (see [MachineSettings]). */
    private val settings = MachineSettings(machine, prefs)

    /** Disks in and out, WRITE PROTECT, write-back (see [DiskOperations]). */
    private val disks = DiskOperations(
        machine = machine,
        drives = drives,
        ui = ui,
        display = driveDisplay,
        hardDiskRoms = {
            val missing = missingRoms(ui.current.appleModel.nativeId, hardDisk = true)
            if (missing.isNotEmpty()) showRomSetup(RomSetup.missingMessage("Hard-disk support requires: ", missing))
            missing.isEmpty()
        },
        log = AppLog.android("DiskOperations")
    )

    /** Drive lights and START A PROGRAM's progress (see [MachinePolls]). */
    private val polls = MachinePolls(
        bridge = bridge,
        scope = viewModelScope + Dispatchers.Default,
        alive = { nativeAlive },
        onDiskActivity = { activity -> ui.update { it.copy(diskActivity = activity) } },
        onNotice = { text -> ui.notice(text, long = true) },
        log = AppLog.android("MachinePolls")
    )

    /** The ROM side of a boot: the ROM screen below, around [RomSetup]. */
    private val bootRoms = object : BootRoms {
        override suspend fun beforeBoot(modelId: Int, hardDisk: Boolean) = syncRomsForBoot(modelId, hardDisk)
        override fun missing(modelId: Int, hardDisk: Boolean) = missingRoms(modelId, hardDisk)
        override fun showSetup(message: String) = showRomSetup(message)
        // The IIgs ROM is never bundled: KEGS always reads it from the ROM folder.
        override fun directoryFor(modelId: Int): String? =
            if (BuildConfig.BUNDLED_ROMS && modelId != AppleModel.IIGS.nativeId) null
            else RomRepository.cacheDir(context).absolutePath
    }

    /** Boot, RESET, model switch, BOOT a game (see [MachineBoot]). */
    private val boot = MachineBoot(
        machine = machine,
        drives = drives,
        disks = disks,
        ui = ui,
        display = driveDisplay,
        polls = polls,
        roms = bootRoms,
        systemDisk = { systemDisk.prepareStart() },
        useModel = ::useModel,
        capsLock = { keyInput.capsLockActive },
        onStarted = ::fetchMockingboard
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
        // background doesn't: it carries on when the app comes back).
        if (paused && reason != PauseReason.BACKGROUND) cancelPaste()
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

    // --- ROM management ---

    /** What a boot does about ROMs (see [RomSetup]). */
    private val roms = RomSetup(object : RomSource {
        override val bundled = BuildConfig.BUNDLED_ROMS
        override fun missingFor(modelId: Int, hardDisk: Boolean) = RomRepository.missingFor(context, modelId, hardDisk)
        override fun statuses() = RomRepository.statuses(context)
    })

    fun missingRoms(modelId: Int, hardDisk: Boolean): List<RomStatus> = roms.missingFor(modelId, hardDisk)

    fun refreshRomStatuses() {
        ui.update { it.copy(
            romStatuses = RomRepository.statuses(context)
        ) }
    }

    fun dismissRomSetup() {
        ui.update { it.copy(showRomSetup = false) }
    }

    fun dismissError() = ui.dismissReport()

    fun showRomSetup(message: String? = null) {
        refreshRomStatuses()
        ui.update { it.copy(
            showRomSetup = true,
            romSetupMessage = message
        ) }
    }

    fun importRomFolder(uri: Uri) {
        ui.update { it.copy(romSetupBusy = true, romSetupMessage = null) }
        // In machine.exclusive so it never rewrites ROM files while a boot reads them.
        launchMachineOp {
            runCatching {
                RomRepository.importFolder(context, uri)
            }.onSuccess { result ->
                prefs.romFolderUri = uri
                ui.update { it.copy(
                    romFolderUri = uri,
                    romStatuses = result.statuses,
                    romSetupMessage = null,
                    romSetupBusy = false
                ) }
            }.onFailure { failure ->
                refreshRomStatuses()
                ui.update { it.copy(
                    romSetupMessage = "ROM import failed: ${failure.message}",
                    romSetupBusy = false
                ) }
            }
        }
    }

    /**
     * Re-imports the ROMs from the user's ROM folder before a boot and shows
     * the outcome; whether booting [modelId] can go ahead (see [RomSetup.beforeBoot]).
     */
    private suspend fun syncRomsForBoot(modelId: Int, hardDisk: Boolean): RomSetup.BootCheck {
        val folder = ui.current.romFolderUri
        val reimport: (suspend () -> List<RomStatus>)? =
            folder?.let { f -> suspend { RomRepository.importFolder(context, f).statuses } }
        val rescanning = reimport != null && !BuildConfig.BUNDLED_ROMS
        if (rescanning) ui.update { it.copy(romSetupBusy = true) }
        val check = roms.beforeBoot(modelId, hardDisk, reimport)
        ui.update { s -> s.copy(
            romStatuses = check.statuses ?: s.romStatuses,
            romSetupMessage = when {
                check.showSetup != null -> check.showSetup
                check.clearMessage -> null
                else -> s.romSetupMessage
            },
            showRomSetup = s.showRomSetup || check.showSetup != null,
            romSetupBusy = if (rescanning) false else s.romSetupBusy
        ) }
        return check
    }

    // --- Boot & lifecycle (see [MachineBoot]) ---

    private fun launchMachineOp(block: suspend () -> Unit): Job =
        viewModelScope.launch { machine.exclusive { block() } }

    // --- IIgs System disk (IIGS_DESIGN.md section 7) ---

    /** The System disk question was answered (either way): the game goes on as it started. */
    fun dismissIigsSystemDiskQuestion() {
        ui.update { it.copy(iigsSystemDiskQuestion = null) }
    }

    /**
     * The disk browser picked [uri] as the System disk: kept if it starts
     * GS/OS. A IIgs game waiting for it (it needs GS/OS and started alone)
     * then starts again, with it.
     */
    fun chooseIigsSystemDisk(uri: Uri, name: String, folderPath: String?) {
        launchMachineOp {
            when (systemDisk.choose(uri, name, folderPath)) {
                IigsSystemDiskStarter.Choice.CHOSEN -> {
                    ui.update { it.copy(iigsSystemDisk = systemDisk.chosen, iigsSystemDiskMissing = false) }
                    ui.notice("IIgs System disk: $name")
                    if (nativeAlive && ui.current.appleModel == AppleModel.IIGS && systemDisk.gameNeedsIt()) {
                        boot.bootDrives(boot.gameFromDrives())?.let(ui::report)
                    }
                }
                IigsSystemDiskStarter.Choice.NOT_GSOS -> ui.report(
                    "$name doesn't start GS/OS, so it can't be the IIgs System disk.\n" +
                        "Choose a GS/OS system disk, such as System 6.0.1."
                )
                IigsSystemDiskStarter.Choice.UNAVAILABLE -> ui.report(DiskOperations.unavailableMessage(name))
            }
        }
    }

    /** The GS/OS row's eject: no System disk any more. */
    fun clearIigsSystemDisk() {
        systemDisk.clear()
        ui.update { it.copy(iigsSystemDisk = null, iigsSystemDiskMissing = false) }
    }

    /** The disk browser opened: say if the chosen System disk has gone since. */
    fun checkIigsSystemDisk() {
        val ref = systemDisk.chosen ?: return
        viewModelScope.launch {
            val missing = !systemDisk.chosenIsThere()
            if (systemDisk.chosen == ref) ui.update { it.copy(iigsSystemDiskMissing = missing) }
        }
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
                boot.bootForReset(restart = action == ResetAction.RESTART)
            } finally {
                bootQueued = false
            }
        }
    }

    // --- Bookmark launch ---

    /**
     * Saves the current game's disks, then checks whether loading [bookmark]
     * would roll back any of the user's disk files. The caller must keep the
     * emulator paused until the bookmark is launched or the launch is cancelled.
     */
    suspend fun prepareBookmarkLaunch(bookmark: GameBookmark): SaveStateDisks.Check =
        machine.exclusive {
            // Write back first, so the comparison sees what the user's files
            // really contain, including saves made in the current session.
            disks.writeBackAll()
            withContext(Dispatchers.IO) { saveStateDisks.check(bookmark) }
        }

    /**
     * Loads [bookmark]: disks and machine state together. Only call this after
     * [prepareBookmarkLaunch]; pass [allowRollback] = true once the user has
     * confirmed rolling back disks that changed since the bookmark, and
     * [confirmedMissing] with the missing disk names the user already saw.
     */
    fun launchBookmark(
        bookmark: GameBookmark,
        allowRollback: Boolean,
        confirmedMissing: List<String> = emptyList()
    ) {
        launchMachineOp { launchBookmarkLocked(bookmark, allowRollback, confirmedMissing) }
    }

    private suspend fun launchBookmarkLocked(
        bookmark: GameBookmark,
        allowRollback: Boolean,
        confirmedMissing: List<String>
    ) {
        val warnings = mutableListOf<String>()
        warnings += boot.stopAndWriteBack()

        val mountError = withContext(Dispatchers.IO) {
            saveStateDisks.mount(bookmark, allowRollback, confirmedMissing, warnings)
        }
        driveDisplay.disksChanged()
        if (mountError != null) {
            ui.report(warnings + mountError)
            return
        }

        bookmark.appleModelId?.let { modelId -> useModel(AppleModel.fromNativeIdOrDefault(modelId)) }
        // A speed the model doesn't offer (a bookmark from another machine) keeps the model's own.
        val bookmarkSpeed = bookmark.speedPercent?.takeIf { it in ui.current.speedPresets }
        val statePath = bookmark.saveStatePath
        val game = boot.gameFromBookmark(bookmark)
        val applyBookmark: EmulatorBridgeApi.() -> List<String> = {
            val messages = mutableListOf<String>()
            if (statePath != null) {
                val result = nativeLoadState(statePath)
                if (result != SaveStateResult.OK) {
                    messages += "The save state could not be loaded, so the disk started " +
                        "from the beginning. (${loadStateErrorText(result)})"
                }
            }
            bookmark.videoModeIndex?.let { nativeSetVideoMode(it) }
            bookmarkSpeed?.let { nativeSetSpeedPercent(it) }
            bookmark.speakerVolume?.let { nativeSetSpeakerVolume(it) }
            bookmark.mockingboardVolume?.let { nativeSetMockingboardVolume(it) }
            bookmark.audioMuted?.let { nativeSetAudioMuted(it) }
            messages
        }
        // A save state starts in the drives it was saved with (a IIgs game's
        // System disk already in D1); a bookmark of disks alone boots them.
        val bootWarnings = boot.withRoms {
            if (statePath != null) boot.start(game, afterInit = applyBookmark)
            else boot.boot(game, afterInit = applyBookmark)
        }
        // The ROMs stopped the boot (the ROM screen says why): still show
        // what happened to the disks.
        if (bootWarnings == null) {
            ui.report(warnings)
            return
        }
        warnings += bootWarnings
        if (nativeAlive) {
            ui.update { it.copy(
                videoMode = bookmark.videoModeIndex?.let { idx -> VideoMode.fromIndexOrDefault(idx) } ?: it.videoMode,
                // Older saves, and ids from a newer version, keep the current shader.
                videoShader = ShaderCatalog.byId(bookmark.videoShaderId) ?: it.videoShader,
                speedPercent = bookmarkSpeed ?: it.speedPercent,
                speakerVolumePercent = bookmark.speakerVolume ?: it.speakerVolumePercent,
                mockingboardVolumePercent = bookmark.mockingboardVolume ?: it.mockingboardVolumePercent,
                audioMuted = bookmark.audioMuted ?: it.audioMuted
            ) }
            withContext(Dispatchers.IO) { bookmarkManager.updateLastPlayed(bookmark.id) }
        }
        ui.report(warnings)
    }

    private fun loadStateErrorText(code: Int): String = when (code) {
        SaveStateResult.NO_FILE -> "the save state file is missing"
        SaveStateResult.REFUSED -> bridge.nativeGetLastError().ifEmpty { "the file is damaged" }
        else -> "error $code"
    }

    val bookmarkManager: GameBookmarkManager by lazy {
        GameBookmarkManager(getApplication())
    }

    private val diskExporter by lazy { SaveStateDiskExporter(getApplication(), bookmarkManager) }

    /** Saving a state after the machine state is written (see [SaveStateCapture]). */
    private val saveStateCapture by lazy { SaveStateCapture(AppSaveStateStore(diskSlots, bookmarkManager)) }

    /** The disk side of loading a save state (see [SaveStateDisks]). */
    private val saveStateDisks by lazy { SaveStateDisks(DiskSlotManagerDrives(diskSlots, bookmarkManager)) }

    /** EXPORT DISKS, step 1: what would be written and what would be replaced. */
    suspend fun checkDiskExport(bookmark: GameBookmark): SaveStateDiskExporter.Check =
        withContext(Dispatchers.IO) { diskExporter.check(prefs.diskFolderUri, bookmark) }

    /**
     * EXPORT DISKS, step 2: write the save state's disks into the disk folder.
     * Held in machine.exclusive so it never races a write-back to the same file.
     */
    suspend fun exportDisks(items: List<SaveStateDiskExporter.Item>): SaveStateDiskExporter.Result =
        machine.exclusive {
            withContext(Dispatchers.IO) { diskExporter.export(prefs.diskFolderUri, items) }
        }

    sealed class BookmarkResult(val message: String) {
        class Created(message: String) : BookmarkResult(message)
        class Error(message: String) : BookmarkResult(message)
    }

    /**
     * Saves the running game as a bookmark: machine state, thumbnail and a
     * copy of each disk. Runs off the main thread with the emulator held
     * paused, and reports any failure instead of saving a broken bookmark.
     */
    suspend fun bookmarkCurrentGame(controls: SavedControls): BookmarkResult = machine.holdingPause {
        // Hold the pause first, so the state saved is the moment of the tap
        // even if another operation is still finishing.
        machine.exclusive { bookmarkCurrentGameLocked(controls) }
    }

    private suspend fun bookmarkCurrentGameLocked(controls: SavedControls): BookmarkResult {
        if (!nativeAlive) return BookmarkResult.Error("Emulator not running")
        // D1 can be empty: hard-disk games boot from HD with no floppy.
        if (!anyDiskMounted()) return BookmarkResult.Error("No disk loaded")
        val allBookmarks = withContext(Dispatchers.IO) { bookmarkManager.getAll() }
        if (allBookmarks.size >= Pocket6502Constants.MAX_BOOKMARKS) {
            return BookmarkResult.Error(
                "Save state limit reached (${Pocket6502Constants.MAX_BOOKMARKS} max). Delete old states to save new ones."
            )
        }
        val captured = captureGameLocked(UUID.randomUUID().toString(), controls, hidden = false)
        return when (captured) {
            is SaveStateCapture.Result.Failed -> BookmarkResult.Error(captured.message)
            is SaveStateCapture.Result.Saved -> {
                withContext(Dispatchers.IO) { bookmarkManager.save(captured.bookmark) }
                BookmarkResult.Created("★ State saved!")
            }
        }
    }

    /**
     * True when there's something to name a save after: a disk in a drive,
     * or a known running game (which may have been ejected after loading:
     * some games run from memory with no disk in any drive).
     */
    private fun anyDiskMounted(): Boolean {
        val s = ui.current
        return !s.currentDiskPath.isNullOrEmpty() || s.currentHdPath != null || s.currentDisk2Path != null ||
            s.runningGame != null
    }

    /**
     * Writes the running game's machine state, picture and disk copies under
     * [id] and returns the bookmark describing them, without adding it to the
     * list. On failure nothing is left behind. Call inside machine.exclusive and
     * keeps the machine paused.
     */
    private suspend fun captureGameLocked(
        id: String,
        controls: SavedControls,
        hidden: Boolean
    ): SaveStateCapture.Result {
        val s = ui.current
        val saveStatePath = saveStateCapture.saveStatePathFor(id)
        // Flush so the working disk files match the machine state captured
        // with them, then save the state and grab the picture.
        val (saveResult, frame) = machine.onControl {
            nativeFlushDisks()
            val result = nativeSaveState(saveStatePath)
            result to nativeSnapshotFrame()
        }
        if (saveResult != SaveStateResult.OK) {
            val reason = bridge.nativeGetLastError().ifEmpty { "error $saveResult" }
            File(saveStatePath).delete()
            return SaveStateCapture.Result.Failed("Couldn't save the state: $reason")
        }
        val settings = SavedSettings(
            appleModelId = s.appleModel.nativeId,
            videoModeIndex = s.videoMode.nativeIndex,
            videoShaderId = s.videoShader.id,
            speedPercent = s.speedPercent,
            speakerVolume = s.speakerVolumePercent,
            mockingboardVolume = s.mockingboardVolumePercent,
            audioMuted = s.audioMuted
        )
        return withContext(Dispatchers.IO) {
            saveStateCapture.finish(
                id, frame, s.runningGame, settings, controls, hidden
            )
        }
    }

    // --- Resume where you left off ---

    /**
     * The controls in use, kept up to date by the screen, so a session saved
     * when the app leaves the screen restores them too.
     */
    @Volatile
    private var sessionControls = SavedControls(null, null, null)

    fun setSessionControls(controls: SavedControls) {
        sessionControls = controls
    }

    /**
     * Saves the running game as the last session, for CONTINUE (or AUTOSAVE
     * SESSION in ▶ LOAD) after the app was closed; with no disk in any
     * drive, deletes it instead. Nothing when AUTOSAVE SESSION is OFF.
     * Called when the app leaves the screen. Queued behind the disk saving
     * that leaving already started, with the machine held paused.
     */
    fun saveSessionForBackground() {
        // AUTOSAVE SESSION: OFF saves nothing. Read from the settings, not the screen
        // state, so a change made just now counts.
        if (!prefs.sessionOnStart.saves) return
        val controls = sessionControls
        // Take the hold now, not when the operation gets its turn.
        machine.hold()
        launchMachineOp {
            try {
                if (nativeAlive) saveSessionLocked(controls)
            } finally {
                machine.release()
            }
        }
    }

    /**
     * Saves the running game as the last session, or deletes the session when
     * no drive has a disk. A failed save is silent: the user isn't looking
     * (the app is leaving, or the machine is switching off), and the previous
     * session, if any, is still intact. Call inside machine.exclusive, with a
     * machine running; the caller checks AUTOSAVE SESSION.
     */
    private suspend fun saveSessionLocked(controls: SavedControls) {
        if (!anyDiskMounted()) {
            withContext(Dispatchers.IO) { bookmarkManager.deleteSession() }
            return
        }
        val captured = captureGameLocked(bookmarkManager.newSessionId(), controls, hidden = true)
        if (captured is SaveStateCapture.Result.Saved) {
            withContext(Dispatchers.IO) { bookmarkManager.replaceSession(captured.bookmark) }
        }
    }

    /**
     * SYS → POWER OFF: switches the Apple II off, back to the start screen,
     * leaving the disks in the drives. The game is kept as the session first
     * (as when leaving the app, if AUTOSAVE SESSION saves), and the disks are
     * written back to the user's files, so they can be swapped with nothing
     * running. BOOT starts it again; CONTINUE brings the game back.
     */
    fun powerOff() {
        val controls = sessionControls
        launchMachineOp {
            if (!nativeAlive) return@launchMachineOp
            if (prefs.sessionOnStart.saves) saveSessionLocked(controls)
            ui.report(boot.stopAndWriteBack())
            offerSessionIfAny(OfferOccasion.POWERED_OFF)
        }
    }

    /** The CONTINUE panel's ✕: hides it. The session stays in ▶ LOAD as AUTOSAVE SESSION. */
    fun hideSessionOffer() {
        ui.update { it.copy(sessionOffer = null) }
    }

    /**
     * GAME → AUTOSAVE SESSION. Takes effect at once. OFF leaves a session already
     * saved where it is: it's in ▶ LOAD as AUTOSAVE SESSION, to resume or delete.
     */
    fun setSessionOnStart(mode: SessionOnStart) {
        if (mode == ui.current.sessionOnStart) return
        prefs.sessionOnStart = mode
        ui.update { it.copy(
            sessionOnStart = mode,
            // Only CONTINUE shows the panel; switching away hides it.
            sessionOffer = it.sessionOffer?.takeIf { _ -> mode == SessionOnStart.CONTINUE }?.copy(atOnce = false)
        ) }
    }

    /** Reads the save list into bookmarkManager.saves (off the main thread). */
    fun refreshSaves() {
        viewModelScope.launch(Dispatchers.IO) { bookmarkManager.refreshSaves() }
    }

    /** Deletes a save state and its files; the list updates by itself. */
    fun deleteSave(id: String) = deleteSaves(setOf(id))

    /** Deletes several save states at once (the list's SELECT → DELETE). */
    fun deleteSaves(ids: Set<String>) {
        viewModelScope.launch(Dispatchers.IO) { bookmarkManager.deleteMany(ids) }
    }

    /** CONTINUE was tapped (or the session resumes at once): the offer is done with; the caller loads it. */
    fun consumeSessionOffer() {
        ui.update { it.copy(sessionOffer = null) }
    }

    /** Why the last session is being offered: RESUME AT ONCE only applies when the app starts. */
    private enum class OfferOccasion {
        /** The app was opened: AUTOSAVE SESSION's setting applies as it is. */
        APP_START,
        /** POWER OFF: the user stopped the game on purpose, so it's offered, never resumed. */
        POWERED_OFF
    }

    private fun offerSessionIfAny(occasion: OfferOccasion) {
        // The setting first: OFF and SAVE ONLY never look for a session,
        // so an old one left behind can't be offered.
        val mode = prefs.sessionOnStart
        if (!mode.offers) return
        val atOnce = mode == SessionOnStart.RESUME_AT_ONCE && occasion == OfferOccasion.APP_START
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { bookmarkManager.getSession() }
            // Only with nothing running: never over a game that's already going.
            if (session != null && !nativeAlive && !ui.current.emuRunning) {
                ui.update { it.copy(sessionOffer = SessionOffer(session, atOnce = atOnce)) }
            }
        }
    }

    /**
     * SET AS PICTURE: saves the screen as it is now, as a 280×192 JPEG at
     * [path]. False if nothing is running or the picture couldn't be saved.
     */
    suspend fun saveScreenPicture(path: String): Boolean {
        if (!nativeAlive) return false
        val frame = machine.onControl {
            if (nativeAlive) nativeSnapshotFrame() else null
        } ?: return false
        return withContext(Dispatchers.IO) {
            val file = File(path)
            file.parentFile?.mkdirs()
            val tmp = File(path + ".tmp")
            writeScreenThumbnail(frame, tmp.path)
            tmp.exists() && tmp.length() > 0 && (tmp.renameTo(file) || run { file.delete(); tmp.renameTo(file) })
        }
    }

    /** WORDS: the Apple's text screen now, or null (nothing running, or graphics only). */
    suspend fun readTextScreen(): AppleTextScreen? {
        if (!nativeAlive) return null
        return AppleTextScreen.from(machine.onControl { if (nativeAlive) nativeReadTextScreen() else null })
    }

    // --- Disk operations (see [DiskOperations]) ---

    /** [folderPath]: where the disk sits in the disk folder ("Games/x.dsk"), if known. */
    fun loadDiskFromUri(uri: Uri, name: String?, targetDrive: Int, folderPath: String? = null) {
        launchMachineOp {
            // Hard disks need the HDD firmware ROM: pick up a newly added one.
            if (targetDrive == DiskSlotManager.DRIVE_HD) boot.refreshHardDiskRoms()
            disks.insert(uri.toString(), name, targetDrive, folderPath)
        }
    }

    /** BOOT on a game card (see [MachineBoot.bootGame]). */
    fun bootDisk(request: GameBoot) {
        launchMachineOp { boot.bootGame(request) }
    }

    /** See [DiskOperations.setWriteProtect]. */
    fun setWriteProtect(drive: Int, on: Boolean) {
        launchMachineOp { disks.setWriteProtect(drive, on) }
    }

    fun ejectDrive(drive: Int) {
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

    // --- Settings ---

    fun setAppleModelForRestore(modelId: Int) = useModel(AppleModel.fromNativeIdOrDefault(modelId))

    /**
     * [model] is the machine from now on: kept, and SYS → SPEED shows its
     * speeds with the pick it keeps (each machine has its own, [MachineSpeeds]).
     * Every change of model goes through here.
     */
    private fun useModel(model: AppleModel) {
        prefs.appleModelId = model.nativeId
        if (model.isAppleII) prefs.appleIIModel = model
        settings.rejectedSpeedPresets(model).takeIf { it.isNotEmpty() }?.let { rejected ->
            Log.w(
                LOG_TAG,
                "${model.label} speed presets $rejected are outside its engine's " +
                    "${machine.speedLimits(model)}; left out of the menu"
            )
        }
        ui.update { it.copy(
            appleModel = model,
            appleIIModel = if (model.isAppleII) model else it.appleIIModel,
            speedPresets = settings.speedPresets(model),
            speedPercent = settings.speedPercent(model)
        ) }
    }

    fun selectAppleModel(modelId: Int) {
        // Taps queue up in order; only the latest pick is applied, so a quick
        // A -> B -> A ends on A with at most one reboot per applied switch.
        requestedModelId = modelId
        launchMachineOp {
            if (requestedModelId != modelId) return@launchMachineOp
            if (modelId == ui.current.appleModel.nativeId) return@launchMachineOp
            val model = AppleModel.fromNativeIdOrDefault(modelId)
            if (!boot.switchModel(model, hardDisk = drives.hasDisk(DiskSlotManager.DRIVE_HD))) return@launchMachineOp
            if (nativeAlive) ui.report(boot.boot(boot.gameFromDrives()))
        }
    }

    fun selectVideoMode(modeIndex: Int) {
        if (modeIndex == ui.current.videoMode.nativeIndex) return
        ui.update { it.copy(videoMode = VideoMode.fromIndexOrDefault(modeIndex)) }
        val change = settings.videoMode(modeIndex)
        if (change is MachineSettings.Change.Failed) ui.report(change.message)
    }

    fun selectVideoShader(id: String) {
        val spec = ShaderCatalog.byIdOrOff(id)
        if (spec == ui.current.videoShader) return
        ui.update { it.copy(videoShader = spec) }
        prefs.videoShaderId = spec.id
    }

    /** Saved while dragging, so it survives the app closing mid-adjustment. */
    fun setShaderSettingPercent(key: String, percent: Int) {
        val value = percent.coerceIn(Pocket6502Constants.PERCENT_RANGE)
        if (ui.current.shaderSettingPercents[key] == value) return
        ui.update { it.copy(shaderSettingPercents = it.shaderSettingPercents + (key to value)) }
        prefs.setShaderSettingPercent(key, value)
    }

    /** Puts every setting of [shaderId] back to its default. */
    fun resetShaderSettings(shaderId: String) {
        val spec = ShaderCatalog.byId(shaderId) ?: return
        for (setting in spec.settings) {
            setShaderSettingPercent(ShaderCatalog.settingKey(spec, setting), setting.defaultPercent)
        }
    }

    fun selectSpeed(percent: Int) {
        if (percent == ui.current.speedPercent) return
        applySetting(settings.speed(ui.current.appleModel, percent)) { it.copy(speedPercent = percent) }
    }

    /** Shows [change]: the new value, or why the machine refused it. */
    private fun applySetting(change: MachineSettings.Change, saved: (EmulatorUiState) -> EmulatorUiState) {
        when (change) {
            is MachineSettings.Change.Failed -> ui.report(change.message)
            MachineSettings.Change.Saved -> ui.update(saved)
        }
    }

    // --- Clipboard paste ---

    private val clipboardPaste = ClipboardPaste(
        bridge = bridge,
        scope = viewModelScope + Dispatchers.Default,
        alive = { nativeAlive },
        fastestSpeedPercent = { settings.fastestSpeedPercent(ui.current.appleModel) },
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

    fun setAudioMuted(muted: Boolean) {
        ui.update { it.copy(audioMuted = muted) }
        settings.audioMuted(muted)
    }

    fun selectSpeakerVolume(percent: Int) {
        if (percent == ui.current.speakerVolumePercent) return
        applySetting(settings.speakerVolume(percent)) { it.copy(speakerVolumePercent = percent) }
    }

    /**
     * Reads whether the IIgs's Mockingboard is on (slot 4 in its battery
     * RAM): after a start, and when SYS → AUDIO opens, since the IIgs's own
     * Control Panel can change it too.
     */
    fun readMockingboard() {
        viewModelScope.launch { fetchMockingboard() }
    }

    private suspend fun fetchMockingboard() {
        if (ui.current.appleModel.mockingboard != AppleModel.Mockingboard.CONTROL_PANEL) return
        val on = when (machine.onControl { nativeGetMockingboard() }) {
            1 -> true
            0 -> false
            else -> null
        }
        ui.update { it.copy(mockingboardOn = on) }
    }

    /**
     * SYS → AUDIO → MOCKINGBOARD on the IIgs: sets slot 4 to Your Card (the
     * Mockingboard) or back to the mouse port, then restarts the IIgs, as
     * the ROM reads slot 4 at power-on. Switched off, it just takes effect
     * at the next start.
     */
    fun setMockingboard(on: Boolean) {
        launchMachineOp {
            if (ui.current.appleModel.mockingboard != AppleModel.Mockingboard.CONTROL_PANEL) return@launchMachineOp
            if (ui.current.mockingboardOn == on) return@launchMachineOp
            if (machine.onControl { nativeSetMockingboard(on) } < 0) {
                ui.report("Start the IIgs once, then switch the Mockingboard.")
                return@launchMachineOp
            }
            ui.update { it.copy(mockingboardOn = on) }
            if (nativeAlive) {
                ui.notice(if (on) "Mockingboard on: restarting the IIgs" else "Mockingboard off: restarting the IIgs")
                ui.report(boot.boot(boot.gameFromDrives()))
            }
        }
    }

    fun selectMockingboardVolume(percent: Int) {
        if (percent == ui.current.mockingboardVolumePercent) return
        applySetting(settings.mockingboardVolume(percent)) { it.copy(mockingboardVolumePercent = percent) }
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
            bridge.nativeStop()
            diskSlots.writeBackAll()
        }
        controlExecutor.shutdown()
    }

    // Kept last on purpose: Kotlin runs property initialisers and init
    // blocks in file order, so everything this touches (roms,
    // bookmarkManager, ...) must already be declared above it.
    init {
        // The kept model's speeds and its speed pick (the state above starts at normal speed).
        useModel(ui.current.appleModel)
        val missing = missingRoms(ui.current.appleModel.nativeId, hardDisk = false)
        if (missing.isNotEmpty()) {
            ui.update { it.copy(
                romSetupMessage = "ROM setup is required before this model can boot.",
                showRomSetup = true
            ) }
        }
        // A new ViewModel means the app was closed: offer the last session.
        offerSessionIfAny(OfferOccasion.APP_START)
    }

    companion object {
        private const val LOG_TAG = "EmulatorViewModel"
    }
}
