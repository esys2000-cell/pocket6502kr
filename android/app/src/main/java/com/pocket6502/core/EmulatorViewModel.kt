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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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

    private val _state = MutableStateFlow(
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
    val state: StateFlow<EmulatorUiState> = _state.asStateFlow()

    /**
     * Every key press, fire button and joystick move goes through here (touch
     * controls today; physical keyboards and controllers later). Kept in the
     * ViewModel so the Activity can reach it too, e.g. to let go of all keys
     * when the app goes to the background.
     */
    val keyInput = KeyInputHandler(
        bridge = bridge,
        keyboardFamily = { _state.value.keyboardFamily },
        touchHaptic = {
            val h = _state.value.haptics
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
        _state.update { it.copy(haptics = it.haptics.copy(enabled = enabled)) }
        prefs.hapticsEnabled = enabled
        if (enabled) testHaptic()
    }

    fun setHapticStrength(percent: Int) {
        val value = percent.coerceIn(Pocket6502Constants.PERCENT_RANGE)
        _state.update { it.copy(haptics = it.haptics.copy(strengthPercent = value)) }
        prefs.hapticStrengthPercent = value
    }

    fun setHapticLength(ms: Int) {
        val value = ms.coerceIn(TouchHaptics.MIN_LENGTH_MS, TouchHaptics.MAX_LENGTH_MS)
        _state.update { it.copy(haptics = it.haptics.copy(lengthMs = value)) }
        prefs.hapticLengthMs = value
    }

    /** One buzz with the current settings, e.g. when a slider is let go. */
    fun testHaptic() {
        val h = _state.value.haptics
        touchHaptics.buzz(h.strengthPercent, h.lengthMs)
    }

    /** One on-screen key press outside the Apple keyboard (INPUT → WORDS), if haptics are on. */
    fun keyHaptic() {
        val h = _state.value.haptics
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

    /** Drive lights and START A PROGRAM's progress (see [MachinePolls]). */
    private val polls = MachinePolls(
        bridge = bridge,
        scope = viewModelScope + Dispatchers.Default,
        alive = { nativeAlive },
        onDiskActivity = { activity -> _state.update { it.copy(diskActivity = activity) } },
        onNotice = { text -> notices.tryEmit(Notice(text, long = true)) }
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
        _state.update { it.copy(
            romStatuses = RomRepository.statuses(context)
        ) }
    }

    fun dismissRomSetup() {
        _state.update { it.copy(showRomSetup = false) }
    }

    fun dismissError() {
        _state.update { it.copy(errorMsg = "") }
    }

    fun showRomSetup(message: String? = null) {
        refreshRomStatuses()
        _state.update { it.copy(
            showRomSetup = true,
            romSetupMessage = message
        ) }
    }

    fun importRomFolder(uri: Uri) {
        _state.update { it.copy(romSetupBusy = true, romSetupMessage = null) }
        // In machine.exclusive so it never rewrites ROM files while a boot reads them.
        launchMachineOp {
            runCatching {
                RomRepository.importFolder(context, uri)
            }.onSuccess { result ->
                prefs.romFolderUri = uri
                _state.update { it.copy(
                    romFolderUri = uri,
                    romStatuses = result.statuses,
                    romSetupMessage = null,
                    romSetupBusy = false
                ) }
            }.onFailure { failure ->
                refreshRomStatuses()
                _state.update { it.copy(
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
        val folder = _state.value.romFolderUri
        val reimport: (suspend () -> List<RomStatus>)? =
            folder?.let { f -> suspend { RomRepository.importFolder(context, f).statuses } }
        val rescanning = reimport != null && !BuildConfig.BUNDLED_ROMS
        if (rescanning) _state.update { it.copy(romSetupBusy = true) }
        val check = roms.beforeBoot(modelId, hardDisk, reimport)
        _state.update { s -> s.copy(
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

    /**
     * Adds [messages] to the OK dialog. Messages are only ever added (a line
     * already showing isn't repeated); only OK ([dismissError]) clears them,
     * so one step can't wipe what an earlier one reported.
     */
    private fun report(messages: List<String>) {
        val lines = messages.flatMap { it.lines() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return
        _state.update { s ->
            val showing = s.errorMsg.lines().filter { it.isNotBlank() }
            s.copy(errorMsg = (showing + lines.filter { it !in showing }).joinToString("\n"))
        }
    }

    private fun report(message: String) = report(listOf(message))

    // --- Boot & lifecycle ---
    // All of these run inside machine.exclusive, so only one start/stop is
    // ever in flight. MachineController runs the native calls on the control thread.

    private fun launchMachineOp(block: suspend () -> Unit): Job =
        viewModelScope.launch { machine.exclusive { block() } }

    /** Stops the running machine, if any. Call inside machine.exclusive. */
    private suspend fun stopMachineLocked() {
        polls.stop()
        _state.update { it.copy(nativeReady = false, emuRunning = false, runningGame = null) }
        machine.stop()
        // The poll's last word was "idle": show what the disks keep instead.
        showKeptWriteProtect()
    }

    /**
     * Stops the machine and writes the disks back to the user's files: with
     * every image closed, the working copies are complete. Returns what to
     * tell the user about the write-back. Call inside machine.exclusive.
     */
    private suspend fun stopMachineAndWriteBackLocked(): List<String> {
        stopMachineLocked()
        return writeBackMessages(withContext(Dispatchers.IO) { diskSlots.writeBackAll() })
    }

    /** What a cold boot or RESET starts (see [RunningGame.fromDrives]). */
    private fun gameFromDrives(): RunningGame? = RunningGame.fromDrives(
        hdDisk = diskSlots.currentHdPath, hdPath = diskSlots.folderPath(DiskSlotManager.DRIVE_HD),
        d1Disk = diskSlots.currentDiskPath, d1Path = diskSlots.folderPath(DiskSlotManager.DRIVE_1),
        current = _state.value.runningGame
    )

    /** The game a save was made from; older saves fall back to their disks. */
    private fun gameFromBookmark(b: GameBookmark): RunningGame? = RunningGame.fromBookmark(b, ::gameFromDrives)

    /**
     * Checks the ROMs (see [syncRomsForBoot]), then boots the drives
     * ([bootLocked]). Returns the warnings to show, or null when the ROMs
     * stopped the boot. Call inside machine.exclusive.
     */
    private suspend fun bootDrivesLocked(
        game: RunningGame?,
        autoStart: AutoStart.Target? = null,
        afterInit: (EmulatorBridgeApi.() -> List<String>)? = null
    ): List<String>? = withRomsLocked { bootLocked(game, autoStart, afterInit) }

    /**
     * Checks the ROMs for the machine and its drives (see [syncRomsForBoot]),
     * then runs [start]. Its warnings after the ROMs', or null when the ROMs
     * stop it.
     */
    private suspend fun withRomsLocked(start: suspend () -> List<String>): List<String>? {
        val hardDisk = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD) != null
        val romSync = syncRomsForBoot(_state.value.appleModel.nativeId, hardDisk)
        if (!romSync.canBoot) return null
        return listOfNotNull(romSync.warning) + start()
    }

    /**
     * Powers on with the disks the user put in the drives, replacing any
     * running machine. On the IIgs a game that can't start itself gets the
     * System disk in D1 first ([prepareIigsStartLocked]). Not for a save
     * state: that starts with the drives it was saved with
     * ([startMachineLocked]). Call inside machine.exclusive.
     */
    private suspend fun bootLocked(
        game: RunningGame?,
        autoStart: AutoStart.Target? = null,
        afterInit: (EmulatorBridgeApi.() -> List<String>)? = null
    ): List<String> {
        // The System disk step reads and moves the drives' disks: no machine may have them open.
        if (nativeAlive) stopMachineLocked()
        val systemDiskWarnings = if (_state.value.appleModel == AppleModel.IIGS) {
            prepareIigsStartLocked()
        } else emptyList()
        return systemDiskWarnings + startMachineLocked(game, autoStart, afterInit)
    }

    /**
     * Starts a machine with the disks in the drives as they are, replacing
     * any running one. [afterInit] runs on the control thread after settings
     * are applied and before the first frame (e.g. to load a save state); it
     * returns warnings. Call inside machine.exclusive.
     */
    private suspend fun startMachineLocked(
        /** What this start runs (work it out before: stopping clears it). */
        game: RunningGame?,
        /** START A PROGRAM: the file to start instead of the disk's menu, this boot only. */
        autoStart: AutoStart.Target? = null,
        afterInit: (EmulatorBridgeApi.() -> List<String>)? = null
    ): List<String> {
        if (nativeAlive) stopMachineLocked()
        val diskFile = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
        val hdFile = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
        val modelId = _state.value.appleModel.nativeId
        val missing = missingRoms(modelId, hardDisk = hdFile != null)
        if (missing.isNotEmpty()) {
            _state.update { it.copy(emuRunning = false) }
            showRomSetup(RomSetup.missingMessage("Missing required ROMs: ", missing))
            return emptyList()
        }
        val current = _state.value
        val config = MachineConfig(
            diskPath = diskFile?.absolutePath,
            disk2Path = diskSlots.cachedDisk(DiskSlotManager.DRIVE_2)?.absolutePath,
            hdPath = hdFile?.absolutePath,
            modelId = modelId,
            // The IIgs ROM is never bundled: KEGS always reads it from the ROM folder.
            romDirectory = if (BuildConfig.BUNDLED_ROMS && modelId != AppleModel.IIGS.nativeId) null
                else RomRepository.cacheDir(context).absolutePath,
            videoModeIndex = current.videoMode.nativeIndex,
            speedPercent = current.speedPercent,
            speakerVolumePercent = current.speakerVolumePercent,
            mockingboardVolumePercent = current.mockingboardVolumePercent,
            audioMuted = current.audioMuted,
            autoStart = autoStart,
            drive1Protected = diskSlots.isWriteProtected(DiskSlotManager.DRIVE_1),
            drive2Protected = diskSlots.isWriteProtected(DiskSlotManager.DRIVE_2),
            capsLock = keyInput.capsLockActive
        )
        when (val result = machine.start(config, afterInit)) {
            is StartResult.Failed -> {
                val nativeErr = result.error
                if (nativeErr.startsWith("Missing required user-supplied ROM:")) {
                    _state.update { it.copy(emuRunning = false) }
                    showRomSetup(nativeErr)
                } else {
                    _state.update { it.copy(emuRunning = false) }
                    report("Emulator initialization failed: $nativeErr")
                }
                return emptyList()
            }
            is StartResult.Started -> {
                // A game is running: the CONTINUE offer has had its chance
                // (the session is still in ▶ LOAD as AUTOSAVE SESSION).
                _state.update { it.copy(
                    nativeReady = true, emuRunning = true, runningGame = game,
                    sessionOffer = null
                ) }
                polls.startDiskActivity()
                if (autoStart != null) polls.watchAutoStart(autoStart)
                fetchMockingboard()
                return result.warnings
            }
        }
    }

    // --- IIgs System disk (IIGS_DESIGN.md section 7) ---

    /**
     * Before a IIgs start: a game that can't start itself gets the System
     * disk in D1 ([IigsSystemDiskStarter]). Returns what to show in the OK dialog.
     */
    private suspend fun prepareIigsStartLocked(): List<String> {
        val prepared = systemDisk.prepareStart()
        // Only a start that used the System disk learns whether it's there.
        when (prepared) {
            is IigsSystemDiskStarter.Prepared.Missing -> _state.update { it.copy(iigsSystemDiskMissing = true) }
            IigsSystemDiskStarter.Prepared.Moved -> {
                _state.update { it.copy(iigsSystemDiskMissing = false) }
                syncDiskPathState()
                showKeptWriteProtect()
            }
            else -> Unit
        }
        prepared.question?.let { q -> _state.update { it.copy(iigsSystemDiskQuestion = q) } }
        prepared.notice?.let { notices.tryEmit(Notice(it, long = true)) }
        return listOfNotNull(prepared.message)
    }

    /** The System disk question was answered (either way): the game goes on as it started. */
    fun dismissIigsSystemDiskQuestion() {
        _state.update { it.copy(iigsSystemDiskQuestion = null) }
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
                    _state.update { it.copy(iigsSystemDisk = systemDisk.chosen, iigsSystemDiskMissing = false) }
                    notices.tryEmit(Notice("IIgs System disk: $name"))
                    if (nativeAlive && _state.value.appleModel == AppleModel.IIGS && systemDisk.gameNeedsIt()) {
                        bootDrivesLocked(gameFromDrives())?.let(::report)
                    }
                }
                IigsSystemDiskStarter.Choice.NOT_GSOS -> report(
                    "$name doesn't start GS/OS, so it can't be the IIgs System disk.\n" +
                        "Choose a GS/OS system disk, such as System 6.0.1."
                )
                IigsSystemDiskStarter.Choice.UNAVAILABLE -> report(diskUnavailableMessage(name))
            }
        }
    }

    /** The GS/OS row's eject: no System disk any more. */
    fun clearIigsSystemDisk() {
        systemDisk.clear()
        _state.update { it.copy(iigsSystemDisk = null, iigsSystemDiskMissing = false) }
    }

    /** The disk browser opened: say if the chosen System disk has gone since. */
    fun checkIigsSystemDisk() {
        val ref = systemDisk.chosen ?: return
        viewModelScope.launch {
            val missing = !systemDisk.chosenIsThere()
            if (systemDisk.chosen == ref) _state.update { it.copy(iigsSystemDiskMissing = missing) }
        }
    }

    fun resetOrBoot() {
        val action = machine.resetAction(
            running = _state.value.emuRunning,
            hardDiskInDrive = diskSlots.hasDisk(DiskSlotManager.DRIVE_HD)
        )
        if (action == ResetAction.WARM_RESET) {
            // RESET starts what's in the drives: that becomes the running game.
            _state.update { it.copy(runningGame = gameFromDrives()) }
            viewModelScope.launch { machine.warmReset() }
            return
        }
        // A fast double tap must not boot twice.
        if (bootQueued) return
        bootQueued = true
        val restart = action == ResetAction.RESTART
        launchMachineOp {
            try {
                // Something else (a bookmark load) may have booted meanwhile.
                if (!restart && _state.value.emuRunning) return@launchMachineOp
                bootDrivesLocked(gameFromDrives())?.let(::report)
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
            if (nativeAlive) machine.onControl { nativeFlushDisks() }
            reportWriteBack(withContext(Dispatchers.IO) { diskSlots.writeBackAll() })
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
        warnings += stopMachineAndWriteBackLocked()

        val mountError = withContext(Dispatchers.IO) {
            saveStateDisks.mount(bookmark, allowRollback, confirmedMissing, warnings)
        }
        syncDiskPathState()
        if (mountError != null) {
            report(warnings + mountError)
            return
        }

        bookmark.appleModelId?.let { modelId -> useModel(AppleModel.fromNativeIdOrDefault(modelId)) }
        // A speed the model doesn't offer (a bookmark from another machine) keeps the model's own.
        val bookmarkSpeed = bookmark.speedPercent?.takeIf { it in _state.value.speedPresets }
        val statePath = bookmark.saveStatePath
        val game = gameFromBookmark(bookmark)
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
        val bootWarnings = withRomsLocked {
            if (statePath != null) startMachineLocked(game, afterInit = applyBookmark)
            else bootLocked(game, afterInit = applyBookmark)
        }
        // The ROMs stopped the boot (the ROM screen says why): still show
        // what happened to the disks.
        if (bootWarnings == null) {
            report(warnings)
            return
        }
        warnings += bootWarnings
        if (nativeAlive) {
            _state.update { it.copy(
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
        report(warnings)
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
        val s = _state.value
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
        val s = _state.value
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
            report(stopMachineAndWriteBackLocked())
            offerSessionIfAny(OfferOccasion.POWERED_OFF)
        }
    }

    /** The CONTINUE panel's ✕: hides it. The session stays in ▶ LOAD as AUTOSAVE SESSION. */
    fun hideSessionOffer() {
        _state.update { it.copy(sessionOffer = null) }
    }

    /**
     * GAME → AUTOSAVE SESSION. Takes effect at once. OFF leaves a session already
     * saved where it is: it's in ▶ LOAD as AUTOSAVE SESSION, to resume or delete.
     */
    fun setSessionOnStart(mode: SessionOnStart) {
        if (mode == _state.value.sessionOnStart) return
        prefs.sessionOnStart = mode
        _state.update { it.copy(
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
        _state.update { it.copy(sessionOffer = null) }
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
            if (session != null && !nativeAlive && !_state.value.emuRunning) {
                _state.update { it.copy(sessionOffer = SessionOffer(session, atOnce = atOnce)) }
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

    // --- Disk operations ---

    /** [folderPath]: where the disk sits in the disk folder ("Games/x.dsk"), if known. */
    fun loadDiskFromUri(uri: Uri, name: String?, targetDrive: Int, folderPath: String? = null) {
        launchMachineOp {
            // Hard disks need the HDD firmware ROM: pick up a newly added one.
            if (targetDrive == DiskSlotManager.DRIVE_HD) {
                syncRomsForBoot(_state.value.appleModel.nativeId, hardDisk = true).warning?.let(::report)
            }
            loadDiskFromUriLocked(uri, name, targetDrive, folderPath)
        }
    }

    /**
     * BOOT a game: puts the disk in D1 (or the hard disk), takes out disks of
     * other games from the other drives (those not in [keepDrives]), then
     * restarts the machine, or starts it if it isn't running. A hard disk
     * left in slot 7 would boot instead of D1, so it's taken out too.
     * [title] and [gameDisks] (the card's title and disk file names) become
     * the running game, so saves are named after it whatever is swapped in.
     */
    fun bootDisk(
        uri: Uri,
        name: String,
        folderPath: String?,
        hardDisk: Boolean,
        keepDrives: Set<Int>,
        title: String?,
        gameDisks: Set<String>,
        /** A IIgs game (the catalog says so): it starts on the IIgs, any other on a II / IIe. */
        isIIgsGame: Boolean,
        /** START A PROGRAM: start this file instead of the disk's menu. */
        autoStart: AutoStart.Target? = null
    ) {
        launchMachineOp {
            val drive = if (hardDisk) DiskSlotManager.DRIVE_HD else DiskSlotManager.DRIVE_1
            // The machine follows the game (AppleModel.forGame). Switching
            // engines stops the old machine first, so the new disk isn't put in
            // a drive that can't take it (an 800K disk in AppleWin's Disk II).
            val model = AppleModel.forGame(isIIgsGame, _state.value.appleIIModel)
            val switching = model != _state.value.appleModel
            if (switching) {
                if (!switchModelLocked(model, hardDisk)) return@launchMachineOp
                if (nativeAlive) stopMachineLocked()
            } else if (hardDisk) {
                syncRomsForBoot(_state.value.appleModel.nativeId, hardDisk = true).warning?.let(::report)
            }
            if (!loadDiskFromUriLocked(uri, name, drive, folderPath)) return@launchMachineOp
            if (!diskSlots.hasDisk(drive)) return@launchMachineOp
            val others = listOf(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_HD)
                .filter { it != drive && it !in keepDrives && diskSlots.hasDisk(it) }
            for (other in others) {
                if (nativeAlive) nativeEject(other)
                val result = withContext(Dispatchers.IO) { diskSlots.writeBack(other) }
                diskSlots.ejectDisk(other)
                syncDiskPathState()
                reportWriteBack(listOf(result))
            }
            // A reset is enough for a floppy. A hard disk needs a full restart:
            // the HDD card added to a running machine has no slot 7 ROM mapped
            // (AppleWin maps card ROMs at start-up only), so a reset would
            // boot the floppy in slot 6 instead. Taking a hard disk out also
            // restarts, so the machine comes up without the HDD card.
            // START A PROGRAM is armed when the machine is built, so it always restarts.
            // The IIgs's reset doesn't start the disks (MachineController.resetStartsDisks).
            // A new model is a new machine.
            val restart = switching || hardDisk || DiskSlotManager.DRIVE_HD in others || autoStart != null ||
                !machine.resetStartsDisks
            val game = RunningGame(title, name, folderPath, gameDisks)
            if (nativeAlive && !restart) {
                machine.warmReset()
                _state.update { it.copy(runningGame = game) }
            } else if (switching) {
                // switchModelLocked checked the new model's ROMs just now.
                report(bootLocked(game, autoStart))
            } else {
                bootDrivesLocked(game, autoStart)?.let(::report)
            }
        }
    }

    private suspend fun nativeEject(drive: Int) = machine.onControl {
        if (drive == DiskSlotManager.DRIVE_HD) {
            nativeEjectHardDisk(1)
        } else {
            nativeEjectDisk(drive)
        }
    }

    /**
     * Write-protects (or unprotects) the floppy in drive 1 or 2 until it's
     * ejected or swapped. Works with or without a game running: it's kept with
     * the disk and applied whenever the machine starts. While running it takes
     * effect at once: the next write fails as on a real Apple II with the
     * notch covered.
     */
    fun setWriteProtect(drive: Int, on: Boolean) {
        if (drive != DiskSlotManager.DRIVE_1 && drive != DiskSlotManager.DRIVE_2) return
        launchMachineOp {
            if (!diskSlots.setWriteProtected(drive, on)) return@launchMachineOp
            if (nativeAlive) {
                val result = machine.onControl { nativeSetWriteProtect(drive, on) }
                if (result == KegsBridge.ALWAYS_PROTECTED) {
                    // A .zip/.gz on the IIgs runs from an unpacked copy, so
                    // writes would never reach the user's file: stays protected.
                    diskSlots.setWriteProtected(drive, true)
                    showWriteProtect(drive, true)
                    // The OK dialog: it pauses the game until it's read.
                    report(
                        "This disk is zipped. The IIgs emulator runs it using a temporary unzipped copy. " +
                            "Any writes do not go back to the zip archive thus write-protection stays ON.\n" +
                            "To save games on it, unzip it and put the unzipped disk in the drive."
                    )
                    return@launchMachineOp
                }
                // The next drive-light poll shows what the drive really has.
                if (result != 0) Log.w(LOG_TAG, "write protect D$drive failed ($result)")
            }
            showWriteProtect(drive, on)
        }
    }

    /** Shows [drive]'s WRITE PROTECT now rather than at the next drive-light poll. */
    private fun showWriteProtect(drive: Int, on: Boolean) {
        _state.update { state ->
            val activity = state.diskActivity
            state.copy(
                diskActivity = if (drive == DiskSlotManager.DRIVE_1) activity.copy(drive1Protected = on)
                else activity.copy(drive2Protected = on)
            )
        }
    }

    /**
     * No machine running, so no drive-light poll: the drives show the
     * WRITE PROTECT kept with their disks.
     */
    private fun showKeptWriteProtect() {
        if (nativeAlive) return
        _state.update { it.copy(diskActivity = it.diskActivity.copy(
            drive1Protected = diskSlots.isWriteProtected(DiskSlotManager.DRIVE_1),
            drive2Protected = diskSlots.isWriteProtected(DiskSlotManager.DRIVE_2)
        )) }
    }

    /**
     * Puts the disk at [uri] in [targetDrive]. The new disk is read first: if
     * it can't be (renamed, moved or deleted outside the app), the drive keeps
     * its disk and a running game carries on. Returns true if it was mounted.
     */
    private suspend fun loadDiskFromUriLocked(uri: Uri, name: String?, targetDrive: Int, folderPath: String?): Boolean {
        val fileName = name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "disk.dsk"
        if (!diskSlots.isSupportedExtension(fileName)) {
            report("Unsupported: $fileName")
            return false
        }
        val isHardDisk = targetDrive == DiskSlotManager.DRIVE_HD
        if (isHardDisk) {
            val missing = missingRoms(_state.value.appleModel.nativeId, hardDisk = true)
            if (missing.isNotEmpty()) {
                showRomSetup(RomSetup.missingMessage("Hard-disk support requires: ", missing))
                return false
            }
        }
        // Read the new disk before touching the drive.
        val staged = try {
            withContext(Dispatchers.IO) { diskSlots.stageFromUri(uri, targetDrive, fileName) }
        } catch (e: DiskSlotManager.DiskUnavailableException) {
            Log.w(LOG_TAG, "can't open $fileName", e)
            report(diskUnavailableMessage(fileName))
            diskUnavailable.tryEmit(fileName)
            return false
        } catch (e: DiskSlotManager.DiskTooLargeException) {
            val limitMb = DiskSlotManager.MAX_DISK_BYTES / (1024 * 1024)
            report("$fileName is too large to be an Apple II disk (over $limitMb MB).")
            return false
        } catch (e: Exception) {
            Log.w(LOG_TAG, "can't read $fileName", e)
            report("Couldn't read $fileName: ${e.message}")
            return false
        }
        val running = nativeAlive
        val messages = mutableListOf<String>()
        // Swapping disks: take the old one out and save what the game wrote
        // to it before its working copy is replaced.
        if (diskSlots.hasDisk(targetDrive)) {
            if (running) nativeEject(targetDrive)
            messages += writeBackMessages(listOf(withContext(Dispatchers.IO) { diskSlots.writeBack(targetDrive) }))
        }
        val outFile = try {
            withContext(Dispatchers.IO) { diskSlots.mountStaged(staged, targetDrive, fileName, uri, folderPath) }
        } catch (e: Exception) {
            // Only app storage is involved here (e.g. it's full).
            diskSlots.discardStaged(staged)
            if (diskSlots.hasDisk(targetDrive)) diskSlots.ejectDisk(targetDrive)
            syncDiskPathState()
            report(messages + "File error: ${e.message}")
            return false
        }
        if (running) {
            val result = machine.onControl {
                if (isHardDisk) {
                    nativeInsertHardDisk(outFile.absolutePath, 1)
                } else {
                    nativeInsertDisk(outFile.absolutePath, targetDrive)
                }
            }
            if (result != 0) {
                diskSlots.ejectDisk(targetDrive)
                // The engine says why (AppleWin's image error, KEGS's "no free drive").
                val why = bridge.nativeGetLastError().ifEmpty { "error $result" }
                messages += if (isHardDisk) "Couldn't put $fileName in the hard disk drive: $why."
                else "Couldn't put $fileName in the drive: $why."
            }
        }
        syncDiskPathState()
        report(messages)
        return diskSlots.hasDisk(targetDrive)
    }

    // One line break: MessageDialog shows each line as its own paragraph.
    private fun diskUnavailableMessage(fileName: String) =
        "$fileName isn't in the folder any more. It may have been renamed, moved or deleted.\n" +
            "Nothing was changed. Tap UPDATE in the disk library to refresh it."

    /**
     * File names of disks that couldn't be opened: the disk library shows
     * "Folder changed. UPDATE" when one is emitted.
     */
    val diskUnavailable = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** Short notes shown over the game (a toast that goes by itself): START A PROGRAM's progress. */
    val notices = MutableSharedFlow<Notice>(extraBufferCapacity = 4)

    /** A toast: [long] stays about 3.5 s, else about 2 s. */
    data class Notice(val text: String, val long: Boolean = false)

    fun ejectDrive(drive: Int) {
        launchMachineOp {
            if (nativeAlive) nativeEject(drive)
            // Ejecting closed the image, so the working copy is complete.
            val result = withContext(Dispatchers.IO) { diskSlots.writeBack(drive) }
            diskSlots.ejectDisk(drive)
            syncDiskPathState()
            reportWriteBack(listOf(result))
        }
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
                if (nativeAlive) machine.onControl { nativeFlushDisks() }
                reportWriteBack(withContext(Dispatchers.IO) { diskSlots.writeBackAll() })
            } finally {
                machine.release()
            }
        }
    }

    private fun reportWriteBack(results: List<DiskSlotManager.WriteBackResult>) {
        report(writeBackMessages(results))
    }

    private fun syncDiskPathState() {
        _state.update { it.copy(
            currentDiskPath = diskSlots.currentDiskPath,
            currentDisk2Path = diskSlots.currentDisk2Path,
            currentHdPath = diskSlots.currentHdPath
        ) }
        // A disk put in or taken out: a new disk starts without WRITE PROTECT.
        showKeptWriteProtect()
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
        _state.update { it.copy(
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
            if (modelId == _state.value.appleModel.nativeId) return@launchMachineOp
            val model = AppleModel.fromNativeIdOrDefault(modelId)
            if (!switchModelLocked(model, hardDisk = diskSlots.currentHdPath != null)) return@launchMachineOp
            if (nativeAlive) report(bootLocked(gameFromDrives()))
        }
    }

    /**
     * Makes [model] the current one, once its ROMs are there; false, with ROM
     * setup open, when they aren't. Doesn't restart the machine: the caller
     * does. Call inside machine.exclusive.
     */
    private suspend fun switchModelLocked(model: AppleModel, hardDisk: Boolean): Boolean {
        val romSync = syncRomsForBoot(model.nativeId, hardDisk)
        if (!romSync.canBoot) return false
        val missing = missingRoms(model.nativeId, hardDisk)
        if (missing.isNotEmpty()) {
            showRomSetup(RomSetup.missingMessage("The ${model.label} requires: ", missing))
            return false
        }
        useModel(model)
        romSync.warning?.let(::report)
        return true
    }

    fun selectVideoMode(modeIndex: Int) {
        if (modeIndex == _state.value.videoMode.nativeIndex) return
        _state.update { it.copy(videoMode = VideoMode.fromIndexOrDefault(modeIndex)) }
        val change = settings.videoMode(modeIndex)
        if (change is MachineSettings.Change.Failed) report(change.message)
    }

    fun selectVideoShader(id: String) {
        val spec = ShaderCatalog.byIdOrOff(id)
        if (spec == _state.value.videoShader) return
        _state.update { it.copy(videoShader = spec) }
        prefs.videoShaderId = spec.id
    }

    /** Saved while dragging, so it survives the app closing mid-adjustment. */
    fun setShaderSettingPercent(key: String, percent: Int) {
        val value = percent.coerceIn(Pocket6502Constants.PERCENT_RANGE)
        if (_state.value.shaderSettingPercents[key] == value) return
        _state.update { it.copy(shaderSettingPercents = it.shaderSettingPercents + (key to value)) }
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
        if (percent == _state.value.speedPercent) return
        applySetting(settings.speed(_state.value.appleModel, percent)) { it.copy(speedPercent = percent) }
    }

    /** Shows [change]: the new value, or why the machine refused it. */
    private fun applySetting(change: MachineSettings.Change, saved: (EmulatorUiState) -> EmulatorUiState) {
        when (change) {
            is MachineSettings.Change.Failed -> report(change.message)
            MachineSettings.Change.Saved -> _state.update(saved)
        }
    }

    // --- Clipboard paste ---

    private val clipboardPaste = ClipboardPaste(
        bridge = bridge,
        scope = viewModelScope + Dispatchers.Default,
        alive = { nativeAlive },
        fastestSpeedPercent = { settings.fastestSpeedPercent(_state.value.appleModel) },
        userSpeedPercent = { _state.value.speedPercent },
        onProgress = { progress -> _state.update { it.copy(paste = progress) } }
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
        _state.update { it.copy(audioMuted = muted) }
        settings.audioMuted(muted)
    }

    fun selectSpeakerVolume(percent: Int) {
        if (percent == _state.value.speakerVolumePercent) return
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
        if (_state.value.appleModel.mockingboard != AppleModel.Mockingboard.CONTROL_PANEL) return
        val on = when (machine.onControl { nativeGetMockingboard() }) {
            1 -> true
            0 -> false
            else -> null
        }
        _state.update { it.copy(mockingboardOn = on) }
    }

    /**
     * SYS → AUDIO → MOCKINGBOARD on the IIgs: sets slot 4 to Your Card (the
     * Mockingboard) or back to the mouse port, then restarts the IIgs, as
     * the ROM reads slot 4 at power-on. Switched off, it just takes effect
     * at the next start.
     */
    fun setMockingboard(on: Boolean) {
        launchMachineOp {
            if (_state.value.appleModel.mockingboard != AppleModel.Mockingboard.CONTROL_PANEL) return@launchMachineOp
            if (_state.value.mockingboardOn == on) return@launchMachineOp
            if (machine.onControl { nativeSetMockingboard(on) } < 0) {
                report("Start the IIgs once, then switch the Mockingboard.")
                return@launchMachineOp
            }
            _state.update { it.copy(mockingboardOn = on) }
            if (nativeAlive) {
                notices.tryEmit(Notice(
                    if (on) "Mockingboard on: restarting the IIgs" else "Mockingboard off: restarting the IIgs"
                ))
                report(bootLocked(gameFromDrives()))
            }
        }
    }

    fun selectMockingboardVolume(percent: Int) {
        if (percent == _state.value.mockingboardVolumePercent) return
        applySetting(settings.mockingboardVolume(percent)) { it.copy(mockingboardVolumePercent = percent) }
    }

    override fun onCleared() {
        super.onCleared()
        polls.stop()
        machine.abandon()
        _state.update { it.copy(romSetupBusy = false, nativeReady = false, emuRunning = false) }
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
        useModel(_state.value.appleModel)
        val missing = missingRoms(_state.value.appleModel.nativeId, hardDisk = false)
        if (missing.isNotEmpty()) {
            _state.update { it.copy(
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
