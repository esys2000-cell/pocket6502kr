package com.pocket6502.core

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import com.pocket6502.Pocket6502Application
import com.pocket6502.BuildConfig
import com.pocket6502.roms.RomRepository
import com.pocket6502.roms.RomStatus
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

data class DiskActivityUi(
    val drive1Status: Int,
    val drive2Status: Int,
    val activeDrive: Int,
    val track: Int
)

/** Touch-control vibration settings, shown in KEYS → HAPTICS. */
data class HapticsUi(
    val enabled: Boolean = false,
    val strengthPercent: Int = TouchHaptics.DEFAULT_STRENGTH_PERCENT,
    val lengthMs: Int = TouchHaptics.DEFAULT_LENGTH_MS,
    /** False on devices with no vibration motor: the menu says so. */
    val available: Boolean = true,
    /** False when the phone can only buzz at one strength: STRENGTH is greyed out. */
    val strengthAdjustable: Boolean = true
)

/** Progress of a clipboard paste: [typed] of [total] characters taken so far. */
data class PasteUi(val typed: Int, val total: Int)

data class EmulatorUiState(
    val emuRunning: Boolean = false,
    val nativeReady: Boolean = false,
    val errorMsg: String = "",
    val speedPercent: Int = Pocket6502Constants.DEFAULT_SPEED_PERCENT,
    /** Speed menu choices the core can run (see MachineSettings.speedPresets). */
    val speedPresets: List<Int> = emptyList(),
    val audioMuted: Boolean = false,
    val speakerVolumePercent: Int = Pocket6502Constants.DEFAULT_VOLUME_PERCENT,
    val mockingboardVolumePercent: Int = Pocket6502Constants.DEFAULT_VOLUME_PERCENT,
    val appleModel: AppleModel = AppleModel.DEFAULT,
    val videoMode: VideoMode = VideoMode.DEFAULT,
    val videoShader: ShaderSpec = ShaderCatalog.OFF,
    /** Slider percent per shader setting, keyed by [ShaderCatalog.settingKey]. */
    val shaderSettingPercents: Map<String, Int> = emptyMap(),
    val currentDiskPath: String? = null,
    val currentDisk2Path: String? = null,
    val currentHdPath: String? = null,
    val diskActivity: DiskActivityUi = DiskActivityUi(0, 0, 0, 0),
    val romStatuses: List<RomStatus> = emptyList(),
    val showRomSetup: Boolean = false,
    val romSetupBusy: Boolean = false,
    val romSetupMessage: String? = null,
    val romFolderUri: Uri? = null,
    val haptics: HapticsUi = HapticsUi(),
    /** Set while clipboard text is being typed into the machine. */
    val paste: PasteUi? = null,
    /** The last session, offered after the app was closed (CONTINUE, or resumed at once). */
    val resumeOffer: GameBookmark? = null,
    /** [resumeOffer] is to be loaded straight away (ON START: RESUME AT ONCE). */
    val resumeAtOnce: Boolean = false,
    /** GAME → ON START. */
    val sessionOnStart: SessionOnStart = SessionOnStart.DEFAULT,
    /** Turning session saving off, with this session saved: KEEP AS SAVE / DELETE / CANCEL. */
    val sessionOffQuestion: GameBookmark? = null,
    /**
     * The game last started by BOOT, RESET or a load; null when nothing
     * runs. Disk swaps don't change it. See [RunningGame].
     */
    val runningGame: RunningGame? = null
) {
    val keyboardFamily: AppleKeyboardFamily
        get() = appleModel.keyboardFamily
}

class EmulatorViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as Pocket6502Application
    private val prefs = app.preferencesManager
    val diskSlots = app.diskSlotManager
    private val touchHaptics = TouchHaptics(application)

    /** The native emulator. Only [machine] and [keyInput] talk to it. */
    private val bridge: EmulatorBridgeApi = EmulatorBridge

    private val _state = MutableStateFlow(
        EmulatorUiState(
            speedPercent = prefs.speedPercent,
            audioMuted = prefs.audioMuted,
            speakerVolumePercent = prefs.speakerVolumePercent,
            mockingboardVolumePercent = prefs.mockingboardVolumePercent,
            appleModel = AppleModel.fromNativeIdOrDefault(prefs.appleModelId),
            videoMode = VideoMode.fromIndexOrDefault(prefs.videoModeIndex),
            videoShader = ShaderCatalog.byIdOrOff(prefs.videoShaderId),
            shaderSettingPercents = prefs.shaderSettingPercents(),
            romStatuses = RomRepository.statuses(application),
            romFolderUri = prefs.romFolderUri,
            sessionOnStart = prefs.sessionOnStart,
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

    /** True while a native machine exists and accepts calls. */
    val nativeAlive: Boolean get() = machine.alive

    private var diskActivityJob: Job? = null
    private var autoStartJob: Job? = null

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

    fun createSplashBitmap(splashResource: Int): Bitmap {
        val bmp = Bitmap.createBitmap(Pocket6502Constants.VIEWPORT_WIDTH, Pocket6502Constants.VIEWPORT_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(android.graphics.Color.BLACK)
        val source = android.graphics.BitmapFactory.decodeResource(
            context.resources, splashResource
        ) ?: return bmp
        try {
            val scale = minOf(
                bmp.width.toFloat() / source.width,
                bmp.height.toFloat() / source.height
            )
            val renderedWidth = source.width * scale
            val renderedHeight = source.height * scale
            val destination = android.graphics.RectF(
                (bmp.width - renderedWidth) / 2f,
                (bmp.height - renderedHeight) / 2f,
                (bmp.width + renderedWidth) / 2f,
                (bmp.height + renderedHeight) / 2f
            )
            canvas.drawBitmap(
                source, null, destination,
                android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            )
        } finally {
            source.recycle()
        }
        return bmp
    }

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

    private fun appendError(message: String) {
        _state.update { state ->
            state.copy(errorMsg = listOf(state.errorMsg, message)
                .filter { it.isNotEmpty() }.joinToString("\n"))
        }
    }

    // --- Boot & lifecycle ---
    // All of these run inside machine.exclusive, so only one start/stop is
    // ever in flight. MachineController runs the native calls on the control thread.

    private fun launchMachineOp(block: suspend () -> Unit): Job =
        viewModelScope.launch { machine.exclusive { block() } }

    /** Stops the running machine, if any. Call inside machine.exclusive. */
    private suspend fun stopMachineLocked() {
        stopLoops()
        _state.update { it.copy(nativeReady = false, emuRunning = false, runningGame = null) }
        machine.stop()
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
     * Starts a machine with the given disks, replacing any running one.
     * [afterInit] runs on the control thread after settings are applied and
     * before the first frame (e.g. to load a save state); it returns warnings.
     * Call inside machine.exclusive.
     */
    private suspend fun startMachineLocked(
        diskFile: File?,
        hdFile: File?,
        /** What this start runs (work it out before: stopping clears it). */
        game: RunningGame?,
        /** START A TITLE: the file to start instead of the disk's menu, this boot only. */
        autoStart: AutoStart.Target? = null,
        afterInit: (EmulatorBridgeApi.() -> List<String>)? = null
    ): List<String> {
        if (nativeAlive) stopMachineLocked()
        val modelId = _state.value.appleModel.nativeId
        val missing = missingRoms(modelId, hardDisk = hdFile != null)
        if (missing.isNotEmpty()) {
            refreshRomStatuses()
            _state.update { it.copy(
                showRomSetup = true,
                romSetupMessage = RomSetup.missingMessage("Missing required ROMs: ", missing),
                emuRunning = false
            ) }
            return emptyList()
        }
        _state.update { it.copy(errorMsg = "") }

        val current = _state.value
        val config = MachineConfig(
            diskPath = diskFile?.absolutePath,
            disk2Path = diskSlots.cachedDisk(DiskSlotManager.DRIVE_2)?.absolutePath,
            hdPath = hdFile?.absolutePath,
            modelId = modelId,
            romDirectory = if (BuildConfig.BUNDLED_ROMS) null else RomRepository.cacheDir(context).absolutePath,
            videoModeIndex = current.videoMode.nativeIndex,
            speedPercent = current.speedPercent,
            speakerVolumePercent = current.speakerVolumePercent,
            mockingboardVolumePercent = current.mockingboardVolumePercent,
            audioMuted = current.audioMuted,
            autoStart = autoStart
        )
        when (val result = machine.start(config, afterInit)) {
            is StartResult.Failed -> {
                val nativeErr = result.error
                if (nativeErr.startsWith("Missing required user-supplied ROM:")) {
                    refreshRomStatuses()
                    _state.update { it.copy(
                        showRomSetup = true,
                        romSetupMessage = nativeErr,
                        errorMsg = "",
                        emuRunning = false
                    ) }
                } else {
                    _state.update { it.copy(
                        errorMsg = "Emulator initialization failed: $nativeErr",
                        emuRunning = false
                    ) }
                }
                return emptyList()
            }
            is StartResult.Started -> {
                // A game is running: the CONTINUE offer has had its chance
                // (the session is still in ▶ LOAD as LAST SESSION).
                _state.update { it.copy(
                    nativeReady = true, emuRunning = true, runningGame = game,
                    resumeOffer = null, resumeAtOnce = false
                ) }
                startDiskActivityLoop()
                if (autoStart != null) watchAutoStart(autoStart)
                return result.warnings
            }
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
                val d1Cache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
                val hdCache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
                val modelId = _state.value.appleModel.nativeId
                val romSync = syncRomsForBoot(modelId, hardDisk = hdCache != null)
                if (!romSync.canBoot) return@launchMachineOp
                val game = gameFromDrives()
                val warnings = listOfNotNull(romSync.warning) + startMachineLocked(d1Cache, hdCache, game)
                if (warnings.isNotEmpty()) appendError(warnings.joinToString("\n"))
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
        stopMachineLocked()

        val warnings = mutableListOf<String>()
        // Stopping closed every image, so the working copies are complete.
        warnings += writeBackMessages(withContext(Dispatchers.IO) { diskSlots.writeBackAll() })

        val mountError = withContext(Dispatchers.IO) {
            saveStateDisks.mount(bookmark, allowRollback, confirmedMissing, warnings)
        }
        syncDiskPathState()
        if (mountError != null) {
            _state.update { it.copy(errorMsg = (warnings + mountError).joinToString("\n")) }
            return
        }

        bookmark.appleModelId?.let { modelId ->
            _state.update { it.copy(appleModel = AppleModel.fromNativeIdOrDefault(modelId)) }
            prefs.appleModelId = modelId
        }
        val d1Cache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
        val hdCache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
        val statePath = bookmark.saveStatePath
        val romSync = syncRomsForBoot(_state.value.appleModel.nativeId, hardDisk = hdCache != null)
        if (!romSync.canBoot) return
        romSync.warning?.let { warnings += it }

        warnings += startMachineLocked(d1Cache, hdCache, gameFromBookmark(bookmark)) {
            val messages = mutableListOf<String>()
            if (statePath != null) {
                val result = nativeLoadState(statePath)
                if (result != 0) {
                    messages += "The save state could not be loaded, so the disk started " +
                        "from the beginning. (${loadStateErrorText(result)})"
                }
            }
            bookmark.videoModeIndex?.let { nativeSetVideoMode(it) }
            bookmark.speedPercent?.let { nativeSetSpeedPercent(it) }
            bookmark.speakerVolume?.let { nativeSetSpeakerVolume(it) }
            bookmark.mockingboardVolume?.let { nativeSetMockingboardVolume(it) }
            bookmark.audioMuted?.let { nativeSetAudioMuted(it) }
            messages
        }
        if (nativeAlive) {
            _state.update { it.copy(
                videoMode = bookmark.videoModeIndex?.let { idx -> VideoMode.fromIndexOrDefault(idx) } ?: it.videoMode,
                // Older saves, and ids from a newer version, keep the current shader.
                videoShader = ShaderCatalog.byId(bookmark.videoShaderId) ?: it.videoShader,
                speedPercent = bookmark.speedPercent ?: it.speedPercent,
                speakerVolumePercent = bookmark.speakerVolume ?: it.speakerVolumePercent,
                mockingboardVolumePercent = bookmark.mockingboardVolume ?: it.mockingboardVolumePercent,
                audioMuted = bookmark.audioMuted ?: it.audioMuted
            ) }
            withContext(Dispatchers.IO) { bookmarkManager.updateLastPlayed(bookmark.id) }
        }
        // Boot replaces errorMsg, so add the warnings afterwards.
        if (warnings.isNotEmpty()) appendError(warnings.joinToString("\n"))
    }

    private fun loadStateErrorText(code: Int): String = when (code) {
        -2 -> "the save state file is missing"
        -3 -> bridge.nativeGetLastError().ifEmpty { "the file is damaged" }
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
    suspend fun bookmarkCurrentGame(
        profileId: String?,
        inputMode: String?,
        viewportScale: Float?
    ): BookmarkResult = machine.holdingPause {
        // Hold the pause first, so the state saved is the moment of the tap
        // even if another operation is still finishing.
        machine.exclusive { bookmarkCurrentGameLocked(profileId, inputMode, viewportScale) }
    }

    private suspend fun bookmarkCurrentGameLocked(
        profileId: String?,
        inputMode: String?,
        viewportScale: Float?
    ): BookmarkResult {
        if (!nativeAlive) return BookmarkResult.Error("Emulator not running")
        // D1 can be empty: hard-disk games boot from HD with no floppy.
        if (!anyDiskMounted()) return BookmarkResult.Error("No disk loaded")
        val allBookmarks = withContext(Dispatchers.IO) { bookmarkManager.getAll() }
        if (allBookmarks.size >= Pocket6502Constants.MAX_BOOKMARKS) {
            return BookmarkResult.Error(
                "Save state limit reached (${Pocket6502Constants.MAX_BOOKMARKS} max). Delete old states to save new ones."
            )
        }
        val captured = captureGameLocked(
            java.util.UUID.randomUUID().toString(), profileId, inputMode, viewportScale, hidden = false
        )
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
        profileId: String?,
        inputMode: String?,
        viewportScale: Float?,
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
        if (saveResult != 0) {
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
                id, frame, s.runningGame, settings, SavedControls(profileId, inputMode, viewportScale), hidden
            )
        }
    }

    // --- Resume where you left off ---

    /**
     * The controls in use, kept up to date by the screen, so a session saved
     * when the app leaves the screen restores them too.
     */
    @Volatile
    private var sessionControls = Triple<String?, String?, Float?>(null, null, null)

    fun setSessionControls(profileId: String?, inputMode: String?, viewportScale: Float?) {
        sessionControls = Triple(profileId, inputMode, viewportScale)
    }

    /**
     * Saves the running game as the last session, for CONTINUE (or LAST
     * SESSION in ▶ LOAD) after the app was closed; with no disk in any
     * drive, deletes it instead. Nothing when ON START is OFF.
     * Called when the app leaves the screen. Queued behind the disk saving
     * that leaving already started, with the machine held paused.
     */
    fun saveSessionForBackground() {
        // ON START: OFF saves nothing. Read from the settings, not the screen
        // state, so a change made just now counts.
        if (!prefs.sessionOnStart.saves) return
        val (profileId, inputMode, viewportScale) = sessionControls
        // Take the hold now, not when the operation gets its turn.
        machine.hold()
        launchMachineOp {
            try {
                if (!nativeAlive) return@launchMachineOp
                if (!anyDiskMounted()) {
                    withContext(Dispatchers.IO) { bookmarkManager.deleteSession() }
                    return@launchMachineOp
                }
                val captured = captureGameLocked(
                    bookmarkManager.newSessionId(), profileId, inputMode, viewportScale, hidden = true
                )
                if (captured is SaveStateCapture.Result.Saved) {
                    withContext(Dispatchers.IO) { bookmarkManager.replaceSession(captured.bookmark) }
                }
                // A failed session save is silent: the user isn't looking, and
                // the previous session (if any) is still intact.
            } finally {
                machine.release()
            }
        }
    }

    /** The CONTINUE panel's ✕: hides it. The session stays in ▶ LOAD as LAST SESSION. */
    fun hideResumeOffer() {
        _state.update { it.copy(resumeOffer = null, resumeAtOnce = false) }
    }

    /**
     * GAME → ON START. Turning saving off with a session saved asks first
     * ([EmulatorUiState.sessionOffQuestion]); the setting only changes once
     * that's answered.
     */
    fun setSessionOnStart(mode: SessionOnStart) {
        if (mode == _state.value.sessionOnStart) return
        if (mode != SessionOnStart.OFF) {
            applySessionOnStart(mode)
            return
        }
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { bookmarkManager.getSession() }
            if (session == null) applySessionOnStart(SessionOnStart.OFF)
            else _state.update { it.copy(sessionOffQuestion = session) }
        }
    }

    /** The TURN OFF SESSION SAVING? answer: true KEEP AS SAVE, false DELETE, null CANCEL. */
    fun answerSessionOff(keep: Boolean?) {
        _state.update { it.copy(sessionOffQuestion = null) }
        if (keep == null) return
        viewModelScope.launch {
            val done = withContext(Dispatchers.IO) {
                if (keep) bookmarkManager.keepSessionAsSave()
                else { bookmarkManager.deleteSession(); true }
            }
            if (done) {
                applySessionOnStart(SessionOnStart.OFF)
            } else {
                // Saving stays on, so the session is never left behind unasked.
                appendError("The last session couldn't be kept as a save, so session saving is still on.")
            }
        }
    }

    private fun applySessionOnStart(mode: SessionOnStart) {
        prefs.sessionOnStart = mode
        _state.update { it.copy(
            sessionOnStart = mode,
            // Only CONTINUE shows the panel; switching away hides it.
            resumeOffer = it.resumeOffer.takeIf { _ -> mode == SessionOnStart.CONTINUE },
            resumeAtOnce = false
        ) }
    }

    /** Reads the save list into bookmarkManager.saves (off the main thread). */
    fun refreshSaves() {
        viewModelScope.launch(Dispatchers.IO) { bookmarkManager.refreshSaves() }
    }

    /** Deletes a save state and its files; the list updates by itself. */
    fun deleteSave(id: String) {
        viewModelScope.launch(Dispatchers.IO) { bookmarkManager.delete(id) }
    }

    /** CONTINUE was tapped (or the session resumes at once): the offer is done with; the caller loads it. */
    fun consumeResumeOffer() {
        _state.update { it.copy(resumeOffer = null, resumeAtOnce = false) }
    }

    private fun offerSessionIfAny() {
        // The setting first: OFF and DON'T OFFER never look for a session,
        // so an old one left behind can't be offered.
        val mode = prefs.sessionOnStart
        if (mode != SessionOnStart.CONTINUE && mode != SessionOnStart.RESUME_AT_ONCE) return
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { bookmarkManager.getSession() }
            // Only on a cold start: never over a game that's already running.
            if (session != null && !nativeAlive && !_state.value.emuRunning) {
                _state.update { it.copy(
                    resumeOffer = session,
                    resumeAtOnce = mode == SessionOnStart.RESUME_AT_ONCE
                ) }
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

    // --- Disk operations ---

    /** [folderPath]: where the disk sits in the disk folder ("Games/x.dsk"), if known. */
    fun loadDiskFromUri(uri: Uri, name: String?, targetDrive: Int, folderPath: String? = null) {
        launchMachineOp {
            // Hard disks need the HDD firmware ROM: pick up a newly added one.
            val romWarning = if (targetDrive == DiskSlotManager.DRIVE_HD) {
                syncRomsForBoot(_state.value.appleModel.nativeId, hardDisk = true).warning
            } else null
            loadDiskFromUriLocked(uri, name, targetDrive, folderPath)
            // Loading replaces errorMsg, so add the warning afterwards.
            romWarning?.let(::appendError)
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
        /** START A TITLE: start this file instead of the disk's menu. */
        autoStart: AutoStart.Target? = null
    ) {
        launchMachineOp {
            val drive = if (hardDisk) DiskSlotManager.DRIVE_HD else DiskSlotManager.DRIVE_1
            val romWarning = if (hardDisk) {
                syncRomsForBoot(_state.value.appleModel.nativeId, hardDisk = true).warning
            } else null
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
            // START A TITLE is armed when the machine is built, so it always restarts.
            val restart = hardDisk || DiskSlotManager.DRIVE_HD in others || autoStart != null
            val game = RunningGame(title, name, folderPath, gameDisks)
            if (nativeAlive && !restart) {
                machine.warmReset()
                _state.update { it.copy(runningGame = game) }
            } else {
                val d1Cache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
                val hdCache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
                val romSync = syncRomsForBoot(_state.value.appleModel.nativeId, hardDisk = hdCache != null)
                if (!romSync.canBoot) return@launchMachineOp
                val warnings = listOfNotNull(romSync.warning) +
                    startMachineLocked(d1Cache, hdCache, game, autoStart = autoStart)
                if (warnings.isNotEmpty()) appendError(warnings.joinToString("\n"))
            }
            romWarning?.let(::appendError)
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
     * Puts the disk at [uri] in [targetDrive]. The new disk is read first: if
     * it can't be (renamed, moved or deleted outside the app), the drive keeps
     * its disk and a running game carries on. Returns true if it was mounted.
     */
    private suspend fun loadDiskFromUriLocked(uri: Uri, name: String?, targetDrive: Int, folderPath: String?): Boolean {
        val fileName = name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "disk.dsk"
        if (!diskSlots.isSupportedExtension(fileName)) {
            _state.update { it.copy(errorMsg = "Unsupported: $fileName") }
            return false
        }
        val isHardDisk = targetDrive == DiskSlotManager.DRIVE_HD
        if (isHardDisk) {
            val missing = missingRoms(_state.value.appleModel.nativeId, hardDisk = true)
            if (missing.isNotEmpty()) {
                refreshRomStatuses()
                _state.update { it.copy(
                    showRomSetup = true,
                    romSetupMessage = RomSetup.missingMessage("Hard-disk support requires: ", missing)
                ) }
                return false
            }
        }
        // Read the new disk before touching the drive.
        val staged = try {
            withContext(Dispatchers.IO) { diskSlots.stageFromUri(uri, targetDrive, fileName) }
        } catch (e: DiskSlotManager.DiskUnavailableException) {
            android.util.Log.w(LOG_TAG, "can't open $fileName", e)
            _state.update { it.copy(errorMsg = diskUnavailableMessage(fileName)) }
            diskUnavailable.tryEmit(fileName)
            return false
        } catch (e: DiskSlotManager.DiskTooLargeException) {
            val limitMb = DiskSlotManager.MAX_DISK_BYTES / (1024 * 1024)
            _state.update { it.copy(errorMsg = "$fileName is too large to be an Apple II disk (over $limitMb MB).") }
            return false
        } catch (e: Exception) {
            android.util.Log.w(LOG_TAG, "can't read $fileName", e)
            _state.update { it.copy(errorMsg = "Couldn't read $fileName: ${e.message}") }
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
            _state.update { it.copy(errorMsg = (messages + "File error: ${e.message}").joinToString("\n")) }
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
                messages += if (isHardDisk) "HD insert failed (code $result)"
                else "Disk insert failed (code $result)"
            }
        }
        syncDiskPathState()
        _state.update { it.copy(errorMsg = messages.joinToString("\n")) }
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

    /** Short notes shown over the game (a toast that goes by itself): START A TITLE's progress. */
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
        val messages = writeBackMessages(results)
        if (messages.isNotEmpty()) {
            _state.update { it.copy(errorMsg = messages.joinToString("\n")) }
        }
    }

    private fun syncDiskPathState() {
        _state.update { it.copy(
            currentDiskPath = diskSlots.currentDiskPath,
            currentDisk2Path = diskSlots.currentDisk2Path,
            currentHdPath = diskSlots.currentHdPath
        ) }
    }

    // --- Settings ---

    fun setAppleModelForRestore(modelId: Int) {
        _state.update { it.copy(appleModel = AppleModel.fromNativeIdOrDefault(modelId)) }
        prefs.appleModelId = modelId
    }

    fun selectAppleModel(modelId: Int) {
        // Taps queue up in order; only the latest pick is applied, so a quick
        // A -> B -> A ends on A with at most one reboot per applied switch.
        requestedModelId = modelId
        launchMachineOp {
            if (requestedModelId != modelId) return@launchMachineOp
            if (modelId == _state.value.appleModel.nativeId) return@launchMachineOp
            val hardDisk = diskSlots.currentHdPath != null
            val romSync = syncRomsForBoot(modelId, hardDisk)
            if (!romSync.canBoot) return@launchMachineOp
            val missing = missingRoms(modelId, hardDisk)
            if (missing.isNotEmpty()) {
                refreshRomStatuses()
                _state.update { it.copy(
                    showRomSetup = true,
                    romSetupMessage = RomSetup.missingMessage("The requested model requires: ", missing)
                ) }
                return@launchMachineOp
            }
            _state.update { it.copy(appleModel = AppleModel.fromNativeIdOrDefault(modelId)) }
            prefs.appleModelId = modelId
            if (nativeAlive) {
                val d1Cache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
                val hdCache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
                val warnings = listOfNotNull(romSync.warning) + startMachineLocked(d1Cache, hdCache, gameFromDrives())
                if (warnings.isNotEmpty()) appendError(warnings.joinToString("\n"))
            } else {
                romSync.warning?.let(::appendError)
            }
        }
    }

    fun selectVideoMode(modeIndex: Int) {
        if (modeIndex == _state.value.videoMode.nativeIndex) return
        _state.update { it.copy(videoMode = VideoMode.fromIndexOrDefault(modeIndex)) }
        when (val change = settings.videoMode(modeIndex)) {
            is MachineSettings.Change.Failed -> _state.update { it.copy(errorMsg = change.message) }
            MachineSettings.Change.Saved -> if (nativeAlive) _state.update { it.copy(errorMsg = "") }
        }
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
        applySetting(settings.speed(percent)) { it.copy(speedPercent = percent) }
    }

    /** Shows [change]: the new value, or why the machine refused it. */
    private fun applySetting(change: MachineSettings.Change, saved: (EmulatorUiState) -> EmulatorUiState) {
        when (change) {
            is MachineSettings.Change.Failed -> _state.update { it.copy(errorMsg = change.message) }
            MachineSettings.Change.Saved -> _state.update {
                // A running machine took it: any earlier settings error is over.
                saved(it).let { s -> if (nativeAlive) s.copy(errorMsg = "") else s }
            }
        }
    }

    // --- Clipboard paste ---

    private var pasteJob: Job? = null

    /**
     * Starts typing [paste] into the machine at the fastest set speed,
     * restoring the user's speed when it ends. Returns false if the machine
     * isn't running.
     */
    fun startPaste(paste: PreparedPaste): Boolean {
        if (!nativeAlive || paste.charCount == 0) return false
        cancelPaste()
        if (bridge.nativePasteText(paste.keys) < 0) return false
        val total = paste.charCount
        _state.update { it.copy(paste = PasteUi(0, total)) }
        bridge.nativeSetSpeedPercent(settings.fastestSpeedPercent)
        pasteJob = viewModelScope.launch(Dispatchers.Default) {
            try {
                while (true) {
                    delay(Pocket6502Constants.PASTE_POLL_MS)
                    if (!nativeAlive) break
                    val remaining = bridge.nativeGetPasteRemaining()
                    if (remaining < 0) break
                    _state.update { it.copy(paste = PasteUi(total - remaining, total)) }
                }
            } finally {
                finishPaste()
            }
        }
        return true
    }

    /** Stops a paste; characters already typed stay on the Apple's screen. */
    fun cancelPaste() {
        val job = pasteJob ?: return
        pasteJob = null
        if (nativeAlive) bridge.nativeCancelPaste()
        job.cancel()
        finishPaste()
    }

    private fun finishPaste() {
        var wasPasting = false
        _state.update {
            wasPasting = it.paste != null
            it.copy(paste = null)
        }
        if (wasPasting && nativeAlive) {
            bridge.nativeSetSpeedPercent(_state.value.speedPercent)
        }
    }

    fun setAudioMuted(muted: Boolean) {
        _state.update { it.copy(audioMuted = muted) }
        settings.audioMuted(muted)
    }

    fun selectSpeakerVolume(percent: Int) {
        if (percent == _state.value.speakerVolumePercent) return
        applySetting(settings.speakerVolume(percent)) { it.copy(speakerVolumePercent = percent) }
    }

    fun selectMockingboardVolume(percent: Int) {
        if (percent == _state.value.mockingboardVolumePercent) return
        applySetting(settings.mockingboardVolume(percent)) { it.copy(mockingboardVolumePercent = percent) }
    }

    // --- Disk activity loop ---

    private fun startDiskActivityLoop() {
        diskActivityJob?.cancel()
        // Polled off the main thread: the native call briefly waits for the
        // emulator lock, which a save/load state can hold for a moment.
        diskActivityJob = viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                if (!nativeAlive) break
                val snap = bridge.nativeGetDiskActivity()
                if (snap != null && snap.size >= 4) {
                    _state.update { it.copy(
                        diskActivity = DiskActivityUi(
                            drive1Status = snap[0],
                            drive2Status = snap[1],
                            activeDrive = snap[2],
                            track = snap[3]
                        )
                    ) }
                }
                delay(Pocket6502Constants.DISK_ACTIVITY_POLL_MS)
            }
        }
    }

    /**
     * START A TITLE: says "Starting …" at once, then waits for the bridge's
     * outcome (it gives up by itself after about 10 emulated seconds) and
     * logs it. No second toast: it could come well into the disk's intro,
     * and when the title can't be started the disk just boots normally.
     * Polled off the main thread, like the drive lights.
     */
    private fun watchAutoStart(target: AutoStart.Target) {
        autoStartJob?.cancel()
        autoStartJob = viewModelScope.launch(Dispatchers.Default) {
            notices.tryEmit(Notice("Starting ${target.title}… (best effort: standard DOS 3.3 disks only)", long = true))
            while (nativeAlive) {
                val result = AutoStart.Result.of(bridge.nativeGetAutoStartResult())
                if (result != AutoStart.Result.WAITING) {
                    android.util.Log.i(LOG_TAG, "start a title ${target.file}: $result")
                    break
                }
                delay(AUTO_START_POLL_MS)
            }
        }
    }

    private fun stopLoops() {
        autoStartJob?.cancel()
        diskActivityJob?.cancel()
        _state.update { it.copy(
            diskActivity = DiskActivityUi(0, 0, 0, 0)
        ) }
    }

    override fun onCleared() {
        super.onCleared()
        stopLoops()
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
        _state.update { it.copy(speedPresets = settings.speedPresets) }
        settings.rejectedSpeedPresets.takeIf { it.isNotEmpty() }?.let { rejected ->
            android.util.Log.w(
                "EmulatorViewModel",
                "speed presets $rejected are outside the core's ${machine.speedLimits}; left out of the menu"
            )
        }
        val missing = missingRoms(_state.value.appleModel.nativeId, hardDisk = false)
        if (missing.isNotEmpty()) {
            _state.update { it.copy(
                romSetupMessage = "ROM setup is required before this model can boot.",
                showRomSetup = true
            ) }
        }
        // A new ViewModel means the app was closed: offer the last session.
        offerSessionIfAny()
    }

    companion object {
        private const val LOG_TAG = "EmulatorViewModel"
        private const val AUTO_START_POLL_MS = 250L
        val APPLE_MODEL_OPTIONS: List<AppleModel> = AppleModel.entries
    }
}
