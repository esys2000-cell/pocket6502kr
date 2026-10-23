package com.pocket6502.core

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.GameBookmarkManager
import com.pocket6502.disk.RunningGame
import com.pocket6502.disk.SaveStateDiskExporter
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyInputHandler
import com.pocket6502.input.PreparedPaste
import com.pocket6502.input.TouchHaptics
import com.pocket6502.Pocket6502Application
import com.pocket6502.BuildConfig
import com.pocket6502.roms.RomFolderEmptyException
import com.pocket6502.roms.RomRepository
import com.pocket6502.roms.RomStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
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
    val speedPercent: Int = 100,
    val audioMuted: Boolean = false,
    val speakerVolumePercent: Int = 50,
    val mockingboardVolumePercent: Int = 50,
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
    /** The last session, offered as RESUME? after the app was closed. */
    val resumeOffer: GameBookmark? = null,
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
            romFolderUri = RomRepository.selectedFolder(application),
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
        bridge = EmulatorBridge,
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
        val value = percent.coerceIn(0, 100)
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
    @Volatile
    var nativeAlive = false
        private set

    /**
     * True when the running machine started with a hard disk in. Only then
     * is the slot 7 card's boot code mapped: AppleWin maps card ROMs at
     * start-up, not when a card is added later. A hard disk put in while the
     * machine runs without one can't boot from a plain reset.
     */
    @Volatile
    private var hdBootMapped = false

    private var diskActivityJob: Job? = null

    /**
     * Serialises everything that starts, stops or changes the machine: boot,
     * model switch, bookmark load/save and disk mount/eject/write-back. One
     * operation at a time, in the order requested, so they never interleave.
     */
    private val machineOps = Mutex()

    /**
     * Native start/stop/save/load run here, off the main thread, one at a time.
     * Even if an operation is cancelled mid-way, onCleared() queues its stop
     * behind it on this same thread.
     */
    private val controlExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "EmulatorControl")
    }
    private val controlDispatcher = controlExecutor.asCoroutineDispatcher()

    /** A boot is queued or running: further RESET taps while not running are ignored. */
    @Volatile
    private var bootQueued = false

    /** The most recent model the user picked; older queued switches are skipped. */
    @Volatile
    private var requestedModelId: Int? = null

    // --- Pause ownership ---
    // Everything that wants the emulator paused says so here, with a reason.
    // It runs only when no reason is left, and a newly started machine picks
    // up the current state before its first frame.

    enum class PauseReason {
        /** The app is in the background. */
        BACKGROUND,
        /** A dialog, overlay, editor or menu is showing. */
        UI,
        /** The toolbar menu is open. */
        MENU
    }

    private val pauseReasons = mutableSetOf<PauseReason>()
    /** Operations (disk saving, save states) that need the machine still. */
    private var pauseHolds = 0

    private fun pauseWanted(): Boolean =
        synchronized(pauseReasons) { pauseReasons.isNotEmpty() || pauseHolds > 0 }

    fun setPaused(reason: PauseReason, paused: Boolean) {
        // A menu or dialog over the game ends a paste (going to the
        // background doesn't: it carries on when the app comes back).
        if (paused && reason != PauseReason.BACKGROUND) cancelPaste()
        synchronized(pauseReasons) {
            if (paused) pauseReasons += reason else pauseReasons -= reason
        }
        applyPause()
    }

    private fun applyPause() {
        if (nativeAlive) EmulatorBridge.nativeSetPaused(pauseWanted())
    }

    /**
     * True when a physical keyboard should type into the game: it's running
     * and no menu, dialog or editor is open. Otherwise keys go to the app
     * (e.g. typing a key label or profile name).
     */
    fun acceptsGameKeys(): Boolean = nativeAlive && synchronized(pauseReasons) {
        PauseReason.UI !in pauseReasons && PauseReason.MENU !in pauseReasons
    }

    /** Keeps the emulator paused while [block] runs. */
    private suspend fun <T> holdingPause(block: suspend () -> T): T {
        synchronized(pauseReasons) { pauseHolds++ }
        applyPause()
        try {
            return block()
        } finally {
            synchronized(pauseReasons) { pauseHolds-- }
            applyPause()
        }
    }

    private val context get() = getApplication<Application>()

    init {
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

    fun missingRoms(modelId: Int, hardDisk: Boolean): List<RomStatus> =
        if (BuildConfig.BUNDLED_ROMS) {
            emptyList()
        } else {
            RomRepository.missingFor(context, modelId, hardDisk)
        }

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
        // In machineOps so it never rewrites ROM files while a boot reads them.
        launchMachineOp {
            runCatching {
                RomRepository.importFolder(context, uri)
            }.onSuccess { result ->
                RomRepository.rememberFolder(context, uri)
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
     * Re-imports the ROMs from the user's ROM folder before a boot. Returns
     * whether booting [modelId] can go ahead. If the folder can't be read,
     * the ROMs imported earlier are kept and used when they are enough.
     */
    private suspend fun syncRomsForBoot(modelId: Int, hardDisk: Boolean): RomSync {
        if (BuildConfig.BUNDLED_ROMS) return RomSync.Ready
        val selectedFolder = _state.value.romFolderUri
        if (selectedFolder == null) {
            refreshRomStatuses()
            return RomSync.Ready
        }
        _state.update { it.copy(romSetupBusy = true) }
        val result = runCatching { RomRepository.importFolder(context, selectedFolder) }
        result.onSuccess { imported ->
            _state.update { it.copy(
                romStatuses = imported.statuses,
                romSetupMessage = null,
                romSetupBusy = false
            ) }
            return RomSync.Ready
        }
        refreshRomStatuses()
        _state.update { it.copy(romSetupBusy = false) }
        val reason = result.exceptionOrNull()?.message ?: "unknown error"
        if (missingRoms(modelId, hardDisk).isEmpty()) {
            val warning = if (result.exceptionOrNull() is RomFolderEmptyException) {
                "Your ROM folder has no ROM files in it. The emulator is using the ROMs " +
                    "copied earlier. To fix this, choose the folder again in SYS → ROMS."
            } else {
                "Your ROM folder can't be opened. The emulator is using the ROMs " +
                    "copied earlier. To fix this, choose the folder again in SYS → ROMS."
            }
            return RomSync.Ready.copy(warning = warning)
        }
        _state.update { it.copy(
            romSetupMessage = "Could not rescan the ROM folder: $reason",
            showRomSetup = true
        ) }
        return RomSync.Blocked
    }

    /**
     * Result of [syncRomsForBoot]. [warning] must be shown after the caller's
     * own messages: anything shown sooner is replaced when the caller reports.
     */
    private data class RomSync(val canBoot: Boolean, val warning: String? = null) {
        companion object {
            val Ready = RomSync(canBoot = true)
            val Blocked = RomSync(canBoot = false)
        }
    }

    private fun appendError(message: String) {
        _state.update { state ->
            state.copy(errorMsg = listOf(state.errorMsg, message)
                .filter { it.isNotEmpty() }.joinToString("\n"))
        }
    }

    // --- Boot & lifecycle ---
    // All of these run inside machineOps, so only one start/stop is ever in
    // flight. The native calls themselves run on controlDispatcher.

    private fun launchMachineOp(block: suspend () -> Unit): Job =
        viewModelScope.launch { machineOps.withLock { block() } }

    /** Stops the running machine, if any. Caller holds machineOps. */
    private suspend fun stopMachineLocked() {
        stopLoops()
        val wasAlive = nativeAlive
        // Stop UI-side native calls first; the native side then waits for any
        // call already inside the machine before tearing it down.
        nativeAlive = false
        _state.update { it.copy(nativeReady = false, emuRunning = false, runningGame = null) }
        if (wasAlive) withContext(controlDispatcher) { EmulatorBridge.nativeStop() }
    }

    /**
     * What a cold boot or RESET starts: the hard disk if there is one (slot 7
     * boots first), else D1. Keeps the current game's title when that disk is
     * one of its own; null when no drive has a disk to boot.
     */
    private fun gameFromDrives(): RunningGame? {
        val drive = if (diskSlots.hasDisk(DiskSlotManager.DRIVE_HD)) DiskSlotManager.DRIVE_HD
        else DiskSlotManager.DRIVE_1
        val name = (if (drive == DiskSlotManager.DRIVE_HD) diskSlots.currentHdPath else diskSlots.currentDiskPath)
            ?: return null
        _state.value.runningGame?.takeIf { it.owns(name) }?.let { return it }
        return RunningGame(title = null, bootDisk = name, bootPath = diskSlots.folderPath(drive))
    }

    /** The game a save was made from; older saves fall back to their disks. */
    private fun gameFromBookmark(b: GameBookmark): RunningGame? {
        val boot = b.bootDisk ?: return gameFromDrives()
        return RunningGame(b.gameTitle, boot, b.bootPath, b.gameDisks.orEmpty().toSet())
    }

    /**
     * Starts a machine with the given disks, replacing any running one.
     * [afterInit] runs on the control thread after settings are applied and
     * before the first frame (e.g. to load a save state); it returns warnings.
     * Caller holds machineOps.
     */
    private suspend fun startMachineLocked(
        diskFile: File?,
        hdFile: File?,
        /** What this start runs (work it out before: stopping clears it). */
        game: RunningGame?,
        afterInit: (() -> List<String>)? = null
    ): List<String> {
        if (nativeAlive) stopMachineLocked()
        val modelId = _state.value.appleModel.nativeId
        val missing = missingRoms(modelId, hardDisk = hdFile != null)
        if (missing.isNotEmpty()) {
            refreshRomStatuses()
            _state.update { it.copy(
                showRomSetup = true,
                romSetupMessage = "Missing required ROMs: " +
                    missing.joinToString { it.spec.canonicalName },
                emuRunning = false
            ) }
            return emptyList()
        }
        _state.update { it.copy(errorMsg = "") }

        val disk2File = diskSlots.cachedDisk(DiskSlotManager.DRIVE_2)
        val settings = _state.value
        val romDirectory = if (BuildConfig.BUNDLED_ROMS) null
        else RomRepository.cacheDir(context).absolutePath
        val result = withContext(controlDispatcher) {
            EmulatorBridge.nativeInit(
                diskPath = diskFile?.absolutePath,
                disk2Path = disk2File?.absolutePath,
                hdPath = hdFile?.absolutePath,
                appleModel = modelId,
                romDirectoryPath = romDirectory
            )
        }
        if (result != 0) {
            val nativeErr = EmulatorBridge.nativeGetLastError()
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

        val warnings = withContext(controlDispatcher) {
            val messages = mutableListOf<String>()
            val settingsErrors = mutableListOf<String>()
            val videoResult = EmulatorBridge.nativeSetVideoMode(settings.videoMode.nativeIndex)
            if (videoResult < 0) settingsErrors += "video $videoResult"
            val speedResult = EmulatorBridge.nativeSetSpeedPercent(settings.speedPercent)
            if (speedResult < 0) settingsErrors += "speed $speedResult"
            val speakerResult = EmulatorBridge.nativeSetSpeakerVolume(settings.speakerVolumePercent)
            if (speakerResult < 0) settingsErrors += "speaker $speakerResult"
            val mbResult = EmulatorBridge.nativeSetMockingboardVolume(settings.mockingboardVolumePercent)
            if (mbResult < 0) settingsErrors += "Mockingboard $mbResult"
            EmulatorBridge.nativeSetAudioMuted(settings.audioMuted)
            if (settingsErrors.isNotEmpty()) {
                messages += "Settings failed: ${settingsErrors.joinToString()}"
            }

            afterInit?.invoke()?.let(messages::addAll)

            // Start in the pause state the UI wants right now (a menu or
            // dialog may have opened while booting), then run.
            EmulatorBridge.nativeSetPaused(pauseWanted())
            EmulatorBridge.nativeRun()
            messages
        }
        nativeAlive = true
        hdBootMapped = hdFile != null
        // Pick up any pause change made while the thread was starting.
        applyPause()
        _state.update { it.copy(nativeReady = true, emuRunning = true, runningGame = game) }
        startDiskActivityLoop()
        return warnings
    }

    fun resetOrBoot() {
        // A hard disk put in after start-up has no boot code mapped (see
        // hdBootMapped), so a reset would boot D1: restart the machine instead.
        val needsRestart = diskSlots.hasDisk(DiskSlotManager.DRIVE_HD) && !hdBootMapped
        if (_state.value.emuRunning && !needsRestart) {
            // RESET starts what's in the drives: that becomes the running game.
            _state.update { it.copy(runningGame = gameFromDrives()) }
            viewModelScope.launch(controlDispatcher) { EmulatorBridge.nativeReset() }
            return
        }
        // A fast double tap must not boot twice.
        if (bootQueued) return
        bootQueued = true
        val restart = _state.value.emuRunning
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

    sealed class BookmarkLaunchCheck {
        object Ready : BookmarkLaunchCheck()
        /**
         * Loading needs the user's OK: [changed] disks will be rolled back to the
         * bookmark's copy; [missing] disks are no longer in the user's folder, so
         * the game runs from the bookmark's copy and its saves can't reach the folder.
         */
        data class NeedsConfirmation(
            val changed: List<String>,
            val missing: List<String>
        ) : BookmarkLaunchCheck()
        data class Error(val message: String) : BookmarkLaunchCheck()
    }

    private data class BookmarkDisk(
        val drive: Int,
        val fileName: String,
        val uri: Uri?,
        val hash: String?,
        val folderPath: String?
    )

    private fun bookmarkDisks(bookmark: GameBookmark): List<BookmarkDisk> = buildList {
        if (bookmark.hasDisk1) {
            add(BookmarkDisk(
                DiskSlotManager.DRIVE_1, bookmark.diskName,
                bookmark.diskUri.takeIf { it.isNotEmpty() }?.let(Uri::parse), bookmark.diskHash,
                bookmark.diskPath
            ))
        }
        bookmark.disk2Uri?.let { uri ->
            val name = bookmark.disk2Name ?: Uri.parse(uri).lastPathSegment?.substringAfterLast('/') ?: "disk2.dsk"
            add(BookmarkDisk(DiskSlotManager.DRIVE_2, name, Uri.parse(uri), bookmark.disk2Hash, bookmark.disk2Path))
        }
        if (bookmark.hdUri != null || bookmark.hdHash != null) {
            val uri = bookmark.hdUri?.let(Uri::parse)
            val name = bookmark.hdName ?: uri?.lastPathSegment?.substringAfterLast('/') ?: "disk.hdv"
            add(BookmarkDisk(DiskSlotManager.DRIVE_HD, name, uri, bookmark.hdHash, bookmark.hdPath))
        }
    }

    private fun hasSnapshot(disk: BookmarkDisk): Boolean =
        disk.hash != null && bookmarkManager.diskSnapshotFile(disk.hash).exists()

    /**
     * Saves the current game's disks, then checks whether loading [bookmark]
     * would roll back any of the user's disk files. The caller must keep the
     * emulator paused until the bookmark is launched or the launch is cancelled.
     */
    suspend fun prepareBookmarkLaunch(bookmark: GameBookmark): BookmarkLaunchCheck =
        machineOps.withLock {
            // Write back first, so the comparison sees what the user's files
            // really contain, including saves made in the current session.
            if (nativeAlive) withContext(controlDispatcher) { EmulatorBridge.nativeFlushDisks() }
            reportWriteBack(withContext(Dispatchers.IO) { diskSlots.writeBackAll() })
            withContext(Dispatchers.IO) {
                val changed = mutableListOf<String>()
                val missing = mutableListOf<String>()
                for (disk in bookmarkDisks(bookmark)) {
                    if (hasSnapshot(disk)) {
                        val userHash = disk.uri?.let(diskSlots::hashOfUri)
                        when {
                            userHash == null -> missing += displayName(disk.fileName)
                            userHash != disk.hash -> changed += displayName(disk.fileName)
                        }
                    } else {
                        // Older bookmark without a snapshot: the user's file is the only copy.
                        val readable = disk.uri?.let(diskSlots::hashOfUri) != null
                        if (!readable) {
                            return@withContext BookmarkLaunchCheck.Error(
                                "Disk file not found: ${displayName(disk.fileName)}"
                            )
                        }
                    }
                }
                if (changed.isEmpty() && missing.isEmpty()) BookmarkLaunchCheck.Ready
                else BookmarkLaunchCheck.NeedsConfirmation(changed, missing)
            }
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
            mountBookmarkDisks(bookmark, allowRollback, confirmedMissing, warnings)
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
                val result = EmulatorBridge.nativeLoadState(statePath)
                if (result != 0) {
                    messages += "The save state could not be loaded, so the disk started " +
                        "from the beginning. (${loadStateErrorText(result)})"
                }
            }
            bookmark.videoModeIndex?.let { EmulatorBridge.nativeSetVideoMode(it) }
            bookmark.speedPercent?.let { EmulatorBridge.nativeSetSpeedPercent(it) }
            bookmark.speakerVolume?.let { EmulatorBridge.nativeSetSpeakerVolume(it) }
            bookmark.mockingboardVolume?.let { EmulatorBridge.nativeSetMockingboardVolume(it) }
            bookmark.audioMuted?.let { EmulatorBridge.nativeSetAudioMuted(it) }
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
        -3 -> EmulatorBridge.nativeGetLastError().ifEmpty { "the file is damaged" }
        else -> "error $code"
    }

    /**
     * Puts exactly the bookmark's disks in the drives; any other drive is
     * emptied. Returns an error message if the bookmark can't be loaded.
     */
    private fun mountBookmarkDisks(
        bookmark: GameBookmark,
        allowRollback: Boolean,
        confirmedMissing: List<String>,
        warnings: MutableList<String>
    ): String? {
        val disks = bookmarkDisks(bookmark).associateBy { it.drive }
        for (drive in listOf(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_HD)) {
            val disk = disks[drive]
            if (disk == null) {
                diskSlots.ejectDisk(drive)
                continue
            }
            if (!diskSlots.isSupportedExtension(disk.fileName)) {
                return "Unsupported: ${disk.fileName}"
            }
            if (hasSnapshot(disk)) {
                val snapshotHash = disk.hash!!
                val userHash = disk.uri?.let(diskSlots::hashOfUri)
                if (userHash != null && userHash != snapshotHash && !allowRollback) {
                    return "${displayName(disk.fileName)} changed since the check. Load the save state again."
                }
                val reachableUri = if (userHash != null) disk.uri else null
                try {
                    diskSlots.mountFromSnapshot(
                        bookmarkManager.diskSnapshotFile(snapshotHash),
                        drive, disk.fileName, reachableUri, userHash, disk.folderPath
                    )
                } catch (e: Exception) {
                    return "Could not load the saved disk ${displayName(disk.fileName)}: ${e.message}"
                }
                if (reachableUri == null) {
                    // Already explained in the confirmation dialog. Only warn if
                    // the file went missing after the user confirmed (rare).
                    if (displayName(disk.fileName) !in confirmedMissing) {
                        warnings += "\"${displayName(disk.fileName)}\" is no longer in your disk folder. " +
                            "This save state has its own private copy of the disk, so you can still play. " +
                            "Anything written to the disk will only be saved to this private copy."
                    }
                } else if (userHash != snapshotHash) {
                    // Confirmed roll back: put the user's file back to the bookmark's disk now.
                    warnings += writeBackMessages(listOf(diskSlots.writeBack(drive)))
                }
            } else {
                val uri = disk.uri ?: return "Disk file not found: ${displayName(disk.fileName)}"
                try {
                    diskSlots.mountFromUri(uri, drive, disk.fileName, disk.folderPath)
                } catch (e: Exception) {
                    diskSlots.ejectDisk(drive)
                    return "Disk file not found: ${displayName(disk.fileName)}"
                }
            }
        }
        return null
    }

    /** The disk's file name exactly as in the user's folder, so it's easy to find. */
    private fun displayName(fileName: String) = fileName

    val bookmarkManager: GameBookmarkManager by lazy {
        GameBookmarkManager(getApplication())
    }

    private val diskExporter by lazy { SaveStateDiskExporter(getApplication(), bookmarkManager) }

    /** EXPORT DISKS, step 1: what would be written and what would be replaced. */
    suspend fun checkDiskExport(bookmark: GameBookmark): SaveStateDiskExporter.Check =
        withContext(Dispatchers.IO) { diskExporter.check(prefs.diskFolderUri, bookmark) }

    /**
     * EXPORT DISKS, step 2: write the save state's disks into the disk folder.
     * Held in machineOps so it never races a write-back to the same file.
     */
    suspend fun exportDisks(items: List<SaveStateDiskExporter.Item>): SaveStateDiskExporter.Result =
        machineOps.withLock {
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
    ): BookmarkResult = holdingPause {
        // Hold the pause first, so the state saved is the moment of the tap
        // even if another operation is still finishing.
        machineOps.withLock { bookmarkCurrentGameLocked(profileId, inputMode, viewportScale) }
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
            is Capture.Failed -> BookmarkResult.Error(captured.message)
            is Capture.Saved -> {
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

    private sealed class Capture {
        class Saved(val bookmark: GameBookmark) : Capture()
        class Failed(val message: String) : Capture()
    }

    /**
     * Writes the running game's machine state, picture and disk copies under
     * [id] and returns the bookmark describing them, without adding it to the
     * list. On failure nothing is left behind. Caller holds machineOps and
     * keeps the machine paused.
     */
    private suspend fun captureGameLocked(
        id: String,
        profileId: String?,
        inputMode: String?,
        viewportScale: Float?,
        hidden: Boolean
    ): Capture {
        val diskName = _state.value.currentDiskPath.orEmpty()
        val s = _state.value
        val saveStatePath = bookmarkManager.saveStatePathFor(id)
        val thumbnailPath = bookmarkManager.thumbnailPathFor(id)

        // Flush so the working disk files match the machine state captured
        // with them, then save the state and grab the picture.
        val (saveResult, frame) = withContext(controlDispatcher) {
            EmulatorBridge.nativeFlushDisks()
            val result = EmulatorBridge.nativeSaveState(saveStatePath)
            result to EmulatorBridge.nativeSnapshotFrame()
        }
        if (saveResult != 0) {
            val reason = EmulatorBridge.nativeGetLastError().ifEmpty { "error $saveResult" }
            File(saveStatePath).delete()
            return Capture.Failed("Couldn't save the state: $reason")
        }

        return withContext(Dispatchers.IO) {
            saveThumbnail(frame, thumbnailPath)
            // Keep a copy of each disk as it is now, so loading this bookmark
            // later puts the disks back too.
            val hashes = mutableMapOf<Int, String>()
            try {
                for (drive in listOf(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_HD)) {
                    val cache = diskSlots.cachedDisk(drive) ?: continue
                    hashes[drive] = bookmarkManager.storeDiskSnapshot(cache)
                }
            } catch (e: Exception) {
                File(saveStatePath).delete()
                File(thumbnailPath).delete()
                bookmarkManager.pruneDiskSnapshots()
                return@withContext Capture.Failed("Could not save the disk: ${e.message}")
            }
            val diskUri = diskSlots.lastLoadedUri(DiskSlotManager.DRIVE_1)
            val game = s.runningGame
            // No disk anywhere is fine when the running game is known: some
            // games run from memory after their disk is taken out.
            if (hashes.isEmpty() && game == null) {
                File(saveStatePath).delete()
                File(thumbnailPath).delete()
                return@withContext Capture.Failed("No disk loaded")
            }
            Capture.Saved(
                GameBookmark(
                    id = id,
                    diskUri = diskUri?.toString() ?: "",
                    diskName = diskName,
                    disk2Uri = diskSlots.lastLoadedUri(DiskSlotManager.DRIVE_2)?.toString(),
                    disk2Name = diskSlots.currentDisk2Path,
                    hdUri = diskSlots.lastLoadedUri(DiskSlotManager.DRIVE_HD)?.toString(),
                    hdName = diskSlots.currentHdPath,
                    diskHash = hashes[DiskSlotManager.DRIVE_1],
                    disk2Hash = hashes[DiskSlotManager.DRIVE_2],
                    hdHash = hashes[DiskSlotManager.DRIVE_HD],
                    diskPath = diskSlots.folderPath(DiskSlotManager.DRIVE_1),
                    disk2Path = diskSlots.folderPath(DiskSlotManager.DRIVE_2),
                    hdPath = diskSlots.folderPath(DiskSlotManager.DRIVE_HD),
                    profileId = profileId,
                    inputMode = inputMode,
                    appleModelId = s.appleModel.nativeId,
                    videoModeIndex = s.videoMode.nativeIndex,
                    videoShaderId = s.videoShader.id,
                    speedPercent = s.speedPercent,
                    speakerVolume = s.speakerVolumePercent,
                    mockingboardVolume = s.mockingboardVolumePercent,
                    audioMuted = s.audioMuted,
                    viewportScale = viewportScale,
                    saveStatePath = saveStatePath,
                    createdAt = System.currentTimeMillis(),
                    hidden = hidden,
                    gameTitle = game?.title,
                    bootDisk = game?.bootDisk,
                    bootPath = game?.bootPath,
                    gameDisks = game?.disks?.toList()?.sorted()
                )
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
     * Saves the running game as the last session, for the RESUME? offer
     * after the app was closed; with no disk in any drive, deletes it instead.
     * Called when the app leaves the screen. Queued behind the disk saving
     * that leaving already started, with the machine held paused.
     */
    fun saveSessionForBackground() {
        val (profileId, inputMode, viewportScale) = sessionControls
        // Take the hold now, not when the operation gets its turn.
        synchronized(pauseReasons) { pauseHolds++ }
        applyPause()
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
                if (captured is Capture.Saved) {
                    withContext(Dispatchers.IO) { bookmarkManager.replaceSession(captured.bookmark) }
                }
                // A failed session save is silent: the user isn't looking, and
                // the previous session (if any) is still intact.
            } finally {
                synchronized(pauseReasons) { pauseHolds-- }
                applyPause()
            }
        }
    }

    /** START FRESH: forget the last session. */
    fun discardSession() {
        _state.update { it.copy(resumeOffer = null) }
        viewModelScope.launch(Dispatchers.IO) { bookmarkManager.deleteSession() }
    }

    /** RESUME was tapped: the offer is done with; the caller loads it. */
    fun consumeResumeOffer() {
        _state.update { it.copy(resumeOffer = null) }
    }

    private fun offerSessionIfAny() {
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { bookmarkManager.getSession() }
            // Only on a cold start: never over a game that's already running.
            if (session != null && !nativeAlive && !_state.value.emuRunning) {
                _state.update { it.copy(resumeOffer = session) }
            }
        }
    }

    private fun saveThumbnail(snapshot: IntArray?, path: String) {
        try {
            if (snapshot == null || snapshot.size < 2) return
            val w = snapshot[0]
            val h = snapshot[1]
            if (w <= 0 || h <= 0 || snapshot.size != 2 + w * h) return
            val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            full.setPixels(snapshot, 2, w, 0, 0, w, h)
            val thumb = Bitmap.createScaledBitmap(full, 280, 192, true)
            full.recycle()
            FileOutputStream(path).use { thumb.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            thumb.recycle()
        } catch (_: Exception) { }
    }

    /**
     * SET AS PICTURE: saves the screen as it is now, as a 280×192 JPEG at
     * [path]. False if nothing is running or the picture couldn't be saved.
     */
    suspend fun saveScreenPicture(path: String): Boolean {
        if (!nativeAlive) return false
        val frame = withContext(controlDispatcher) {
            if (nativeAlive) EmulatorBridge.nativeSnapshotFrame() else null
        } ?: return false
        return withContext(Dispatchers.IO) {
            val file = File(path)
            file.parentFile?.mkdirs()
            val tmp = File(path + ".tmp")
            saveThumbnail(frame, tmp.path)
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
        gameDisks: Set<String>
    ) {
        launchMachineOp {
            val drive = if (hardDisk) DiskSlotManager.DRIVE_HD else DiskSlotManager.DRIVE_1
            val romWarning = if (hardDisk) {
                syncRomsForBoot(_state.value.appleModel.nativeId, hardDisk = true).warning
            } else null
            loadDiskFromUriLocked(uri, name, drive, folderPath)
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
            val restart = hardDisk || DiskSlotManager.DRIVE_HD in others
            val game = RunningGame(title, name, folderPath, gameDisks)
            if (nativeAlive && !restart) {
                withContext(controlDispatcher) { EmulatorBridge.nativeReset() }
                _state.update { it.copy(runningGame = game) }
            } else {
                val d1Cache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
                val hdCache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
                val romSync = syncRomsForBoot(_state.value.appleModel.nativeId, hardDisk = hdCache != null)
                if (!romSync.canBoot) return@launchMachineOp
                val warnings = listOfNotNull(romSync.warning) + startMachineLocked(d1Cache, hdCache, game)
                if (warnings.isNotEmpty()) appendError(warnings.joinToString("\n"))
            }
            romWarning?.let(::appendError)
        }
    }

    private suspend fun nativeEject(drive: Int) = withContext(controlDispatcher) {
        if (drive == DiskSlotManager.DRIVE_HD) {
            EmulatorBridge.nativeEjectHardDisk(1)
        } else {
            EmulatorBridge.nativeEjectDisk(drive)
        }
    }

    private suspend fun loadDiskFromUriLocked(uri: Uri, name: String?, targetDrive: Int, folderPath: String?) {
        val fileName = name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "disk.dsk"
        if (!diskSlots.isSupportedExtension(fileName)) {
            _state.update { it.copy(errorMsg = "Unsupported: $fileName") }
            return
        }
        val isHardDisk = targetDrive == DiskSlotManager.DRIVE_HD
        if (isHardDisk) {
            val missing = missingRoms(_state.value.appleModel.nativeId, hardDisk = true)
            if (missing.isNotEmpty()) {
                refreshRomStatuses()
                _state.update { it.copy(
                    showRomSetup = true,
                    romSetupMessage = "Hard-disk support requires: " +
                        missing.joinToString { it.spec.canonicalName }
                ) }
                return
            }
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
            withContext(Dispatchers.IO) { diskSlots.mountFromUri(uri, targetDrive, fileName, folderPath) }
        } catch (e: Exception) {
            if (running && diskSlots.hasDisk(targetDrive)) {
                // The old disk is already out of the drive; keep slots in step.
                diskSlots.ejectDisk(targetDrive)
            }
            syncDiskPathState()
            _state.update { it.copy(errorMsg = (messages + "File error: ${e.message}").joinToString("\n")) }
            return
        }
        if (running) {
            val result = withContext(controlDispatcher) {
                if (isHardDisk) {
                    EmulatorBridge.nativeInsertHardDisk(outFile.absolutePath, 1)
                } else {
                    EmulatorBridge.nativeInsertDisk(outFile.absolutePath, targetDrive)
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
    }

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
        synchronized(pauseReasons) { pauseHolds++ }
        applyPause()
        launchMachineOp {
            try {
                if (nativeAlive) withContext(controlDispatcher) { EmulatorBridge.nativeFlushDisks() }
                reportWriteBack(withContext(Dispatchers.IO) { diskSlots.writeBackAll() })
            } finally {
                synchronized(pauseReasons) { pauseHolds-- }
                applyPause()
            }
        }
    }

    private fun writeBackMessages(results: List<DiskSlotManager.WriteBackResult>): List<String> =
        results.mapNotNull { result ->
            when (result) {
                is DiskSlotManager.WriteBackResult.Rescued ->
                    "Couldn't save changes to ${displayName(result.fileName)} (${result.reason}). " +
                        "A copy was kept in app storage."
                is DiskSlotManager.WriteBackResult.Failed ->
                    "Couldn't save changes to ${displayName(result.fileName)}: ${result.reason}"
                else -> null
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
                    romSetupMessage = "The requested model requires: " +
                        missing.joinToString { it.spec.canonicalName }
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
        prefs.videoModeIndex = modeIndex
        if (_state.value.emuRunning) {
            val result = EmulatorBridge.nativeSetVideoMode(modeIndex)
            if (result < 0) {
                _state.update { it.copy(errorMsg = "Video mode failed (code $result)") }
            } else {
                _state.update { it.copy(errorMsg = "") }
            }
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
        val value = percent.coerceIn(0, 100)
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
        if (!_state.value.emuRunning) {
            _state.update { it.copy(speedPercent = percent) }
            prefs.speedPercent = percent
            return
        }
        val result = EmulatorBridge.nativeSetSpeedPercent(percent)
        if (result < 0) {
            _state.update { it.copy(errorMsg = "Speed change failed (code $result)") }
        } else {
            _state.update { it.copy(speedPercent = percent, errorMsg = "") }
            prefs.speedPercent = percent
        }
    }

    // --- Clipboard paste ---

    private var pasteJob: Job? = null

    /**
     * Starts typing [paste] into the machine at [PASTE_SPEED_PERCENT],
     * restoring the user's speed when it ends. Returns false if the machine
     * isn't running.
     */
    fun startPaste(paste: PreparedPaste): Boolean {
        if (!nativeAlive || paste.charCount == 0) return false
        cancelPaste()
        if (EmulatorBridge.nativePasteText(paste.keys) < 0) return false
        val total = paste.charCount
        _state.update { it.copy(paste = PasteUi(0, total)) }
        EmulatorBridge.nativeSetSpeedPercent(PASTE_SPEED_PERCENT)
        pasteJob = viewModelScope.launch(Dispatchers.Default) {
            try {
                while (true) {
                    delay(100)
                    if (!nativeAlive) break
                    val remaining = EmulatorBridge.nativeGetPasteRemaining()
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
        if (nativeAlive) EmulatorBridge.nativeCancelPaste()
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
            EmulatorBridge.nativeSetSpeedPercent(_state.value.speedPercent)
        }
    }

    fun setAudioMuted(muted: Boolean) {
        _state.update { it.copy(audioMuted = muted) }
        prefs.audioMuted = muted
        if (_state.value.emuRunning) EmulatorBridge.nativeSetAudioMuted(muted)
    }

    fun selectSpeakerVolume(percent: Int) {
        if (percent == _state.value.speakerVolumePercent) return
        if (!_state.value.emuRunning) {
            _state.update { it.copy(speakerVolumePercent = percent) }
            prefs.speakerVolumePercent = percent
            return
        }
        val result = EmulatorBridge.nativeSetSpeakerVolume(percent)
        if (result < 0) {
            _state.update { it.copy(errorMsg = "Speaker volume failed (code $result)") }
        } else {
            _state.update { it.copy(speakerVolumePercent = percent, errorMsg = "") }
            prefs.speakerVolumePercent = percent
        }
    }

    fun selectMockingboardVolume(percent: Int) {
        if (percent == _state.value.mockingboardVolumePercent) return
        if (!_state.value.emuRunning) {
            _state.update { it.copy(mockingboardVolumePercent = percent) }
            prefs.mockingboardVolumePercent = percent
            return
        }
        val result = EmulatorBridge.nativeSetMockingboardVolume(percent)
        if (result < 0) {
            _state.update { it.copy(
                errorMsg = "Mockingboard volume failed (code $result)"
            ) }
        } else {
            _state.update { it.copy(mockingboardVolumePercent = percent, errorMsg = "") }
            prefs.mockingboardVolumePercent = percent
        }
    }

    // --- Disk activity loop ---

    private fun startDiskActivityLoop() {
        diskActivityJob?.cancel()
        // Polled off the main thread: the native call briefly waits for the
        // emulator lock, which a save/load state can hold for a moment.
        diskActivityJob = viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                if (!nativeAlive) break
                val snap = EmulatorBridge.nativeGetDiskActivity()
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

    private fun stopLoops() {
        diskActivityJob?.cancel()
        _state.update { it.copy(
            diskActivity = DiskActivityUi(0, 0, 0, 0)
        ) }
    }

    override fun onCleared() {
        super.onCleared()
        stopLoops()
        nativeAlive = false
        _state.update { it.copy(romSetupBusy = false, nativeReady = false, emuRunning = false) }
        // Queued on the control thread, so it runs after any native start
        // that was already in flight when the scope was cancelled. Always
        // stop: a cancelled boot may have created a machine without marking
        // it alive. Stopping closes every image, then the disks are saved
        // (best effort: the UI is gone, but rescue copies are still kept).
        controlExecutor.execute {
            EmulatorBridge.nativeStop()
            diskSlots.writeBackAll()
        }
        controlExecutor.shutdown()
    }

    companion object {
        val APPLE_MODEL_OPTIONS: List<AppleModel> = AppleModel.entries

        val VIDEO_MODE_LABELS: List<String> = VideoMode.entries.map { it.label }

        /** The fastest the core runs (see nativeSetSpeedPercent): used while pasting. */
        const val PASTE_SPEED_PERCENT = 390
    }
}
