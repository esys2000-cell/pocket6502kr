package com.pocket6502.core

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.GameBookmarkManager
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.Pocket6502Application
import com.pocket6502.BuildConfig
import com.pocket6502.roms.RomRepository
import com.pocket6502.roms.RomStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class DiskActivityUi(
    val drive1Status: Int,
    val drive2Status: Int,
    val activeDrive: Int,
    val track: Int
)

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
    val currentDiskPath: String? = null,
    val currentDisk2Path: String? = null,
    val currentHdPath: String? = null,
    val diskActivity: DiskActivityUi = DiskActivityUi(0, 0, 0, 0),
    val romStatuses: List<RomStatus> = emptyList(),
    val showRomSetup: Boolean = false,
    val romSetupBusy: Boolean = false,
    val romSetupMessage: String? = null,
    val romFolderUri: Uri? = null
) {
    val keyboardFamily: AppleKeyboardFamily
        get() = appleModel.keyboardFamily
}

class EmulatorViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as Pocket6502Application
    private val prefs = app.preferencesManager
    val diskSlots = app.diskSlotManager

    private val _state = MutableStateFlow(
        EmulatorUiState(
            speedPercent = prefs.speedPercent,
            audioMuted = prefs.audioMuted,
            speakerVolumePercent = prefs.speakerVolumePercent,
            mockingboardVolumePercent = prefs.mockingboardVolumePercent,
            appleModel = AppleModel.fromNativeIdOrDefault(prefs.appleModelId),
            videoMode = VideoMode.fromIndexOrDefault(prefs.videoModeIndex),
            romStatuses = RomRepository.statuses(application),
            romFolderUri = RomRepository.selectedFolder(application)
        )
    )
    val state: StateFlow<EmulatorUiState> = _state.asStateFlow()

    @Volatile
    private var booting = false

    @Volatile
    var nativeAlive = false
        private set

    private var diskActivityJob: Job? = null
    private var modelSwitchJob: Job? = null

    private val context get() = getApplication<Application>()

    init {
        val missing = missingRoms(_state.value.appleModel.nativeId, hardDisk = false)
        if (missing.isNotEmpty()) {
            _state.update { it.copy(
                romSetupMessage = "ROM setup is required before this model can boot.",
                showRomSetup = true
            ) }
        }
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

    fun showRomSetup(message: String? = null) {
        refreshRomStatuses()
        _state.update { it.copy(
            showRomSetup = true,
            romSetupMessage = message
        ) }
    }

    fun importRomFolder(uri: Uri) {
        _state.update { it.copy(romSetupBusy = true, romSetupMessage = null) }
        viewModelScope.launch {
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

    fun syncRomFolder(onSynced: () -> Unit): Job? {
        if (BuildConfig.BUNDLED_ROMS) {
            onSynced()
            return null
        }
        val selectedFolder = _state.value.romFolderUri
        if (selectedFolder == null) {
            refreshRomStatuses()
            onSynced()
            return null
        }
        _state.update { it.copy(romSetupBusy = true) }
        return viewModelScope.launch {
            runCatching {
                RomRepository.importFolder(context, selectedFolder)
            }.onSuccess { result ->
                _state.update { it.copy(
                    romStatuses = result.statuses,
                    romSetupMessage = null,
                    romSetupBusy = false
                ) }
                onSynced()
            }.onFailure { failure ->
                refreshRomStatuses()
                _state.update { it.copy(
                    romSetupMessage = "Could not rescan the ROM folder: ${failure.message}",
                    romSetupBusy = false
                ) }
                if (BuildConfig.BUNDLED_ROMS) {
                    onSynced()
                } else {
                    _state.update { it.copy(showRomSetup = true) }
                }
            }
        }
    }

    // --- Boot & lifecycle ---

    fun bootEmulator(diskFile: File? = null, hdFile: File? = null) {
        syncRomFolder {
            bootEmulatorAfterRomSync(diskFile, hdFile)
        }
    }

    fun bootEmulatorAfterRomSync(
        diskFile: File?,
        hdFile: File? = null,
        afterInit: (() -> Unit)? = null
    ) {
        if (booting) return
        booting = true
        try {
            bootEmulatorInternal(diskFile, hdFile, afterInit)
        } finally {
            booting = false
        }
    }

    private fun bootEmulatorInternal(
        diskFile: File?,
        hdFile: File?,
        afterInit: (() -> Unit)?
    ) {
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
            return
        }
        _state.update { it.copy(errorMsg = "") }

        val disk2File = diskSlots.cachedDisk(DiskSlotManager.DRIVE_2)
        val result = EmulatorBridge.nativeInit(
            diskPath = diskFile?.absolutePath,
            disk2Path = disk2File?.absolutePath,
            hdPath = hdFile?.absolutePath,
            appleModel = modelId,
            romDirectoryPath = if (BuildConfig.BUNDLED_ROMS) null
            else RomRepository.cacheDir(context).absolutePath
        )
        if (result == 0) {
            val settingsErrors = mutableListOf<String>()
            val videoResult = EmulatorBridge.nativeSetVideoMode(_state.value.videoMode.nativeIndex)
            if (videoResult < 0) settingsErrors += "video $videoResult"
            val speedResult = EmulatorBridge.nativeSetSpeedPercent(_state.value.speedPercent)
            if (speedResult < 0) settingsErrors += "speed $speedResult"
            val speakerResult = EmulatorBridge.nativeSetSpeakerVolume(_state.value.speakerVolumePercent)
            if (speakerResult < 0) settingsErrors += "speaker $speakerResult"
            val mbResult = EmulatorBridge.nativeSetMockingboardVolume(_state.value.mockingboardVolumePercent)
            if (mbResult < 0) settingsErrors += "Mockingboard $mbResult"
            EmulatorBridge.nativeSetAudioMuted(_state.value.audioMuted)

            afterInit?.invoke()

            EmulatorBridge.nativeRun()
            nativeAlive = true
            _state.update { it.copy(
                nativeReady = true,
                errorMsg = if (settingsErrors.isEmpty()) ""
                else "Settings failed: ${settingsErrors.joinToString()}",
                emuRunning = true
            ) }
            startDiskActivityLoop()
        } else {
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
        }
    }

    fun resetOrBoot() {
        if (_state.value.emuRunning) {
            EmulatorBridge.nativeReset()
        } else {
            val d1Cache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
            val hdCache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
            bootEmulator(d1Cache, hdCache)
        }
    }

    fun launchBookmark(bookmark: GameBookmark) {
        if (_state.value.emuRunning) {
            stopLoops()
            _state.update { it.copy(nativeReady = false) }
            EmulatorBridge.nativeStop()
            nativeAlive = false
            _state.update { it.copy(emuRunning = false) }
        }

        val uri = Uri.parse(bookmark.diskUri)
        cacheDiskForBookmark(uri, bookmark.diskName, DiskSlotManager.DRIVE_1)
        bookmark.disk2Uri?.let { d2 ->
            cacheDiskForBookmark(Uri.parse(d2), null, DiskSlotManager.DRIVE_2)
        }
        bookmark.hdUri?.let { hd ->
            cacheDiskForBookmark(Uri.parse(hd), null, DiskSlotManager.DRIVE_HD)
        }

        val d1Cache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
        val hdCache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
        val statePath = bookmark.saveStatePath

        syncRomFolder {
            bootEmulatorAfterRomSync(d1Cache, hdCache) {
                if (statePath != null && java.io.File(statePath).exists()) {
                    val result = EmulatorBridge.nativeLoadState(statePath)
                    if (result != 0) {
                        _state.update { it.copy(
                            errorMsg = "Save state load failed ($result)"
                        ) }
                    }
                }
                bookmark.videoModeIndex?.let { EmulatorBridge.nativeSetVideoMode(it) }
                bookmark.speedPercent?.let { EmulatorBridge.nativeSetSpeedPercent(it) }
                bookmark.speakerVolume?.let { EmulatorBridge.nativeSetSpeakerVolume(it) }
                bookmark.mockingboardVolume?.let { EmulatorBridge.nativeSetMockingboardVolume(it) }
                bookmark.audioMuted?.let { EmulatorBridge.nativeSetAudioMuted(it) }
                _state.update { it.copy(
                    videoMode = bookmark.videoModeIndex?.let { idx -> VideoMode.fromIndexOrDefault(idx) } ?: it.videoMode,
                    speedPercent = bookmark.speedPercent ?: it.speedPercent,
                    speakerVolumePercent = bookmark.speakerVolume ?: it.speakerVolumePercent,
                    mockingboardVolumePercent = bookmark.mockingboardVolume ?: it.mockingboardVolumePercent,
                    audioMuted = bookmark.audioMuted ?: it.audioMuted
                ) }
                bookmarkManager.updateLastPlayed(bookmark.id)
            }
        }
    }

    val bookmarkManager: GameBookmarkManager by lazy {
        GameBookmarkManager(getApplication())
    }

    sealed class BookmarkResult(val message: String) {
        class Created(message: String) : BookmarkResult(message)
        class Updated(message: String) : BookmarkResult(message)
        class Error(message: String) : BookmarkResult(message)
    }

    fun bookmarkCurrentGame(profileId: String?, inputMode: String?, viewportScale: Float?): BookmarkResult {
        if (!_state.value.emuRunning) return BookmarkResult.Error("Emulator not running")
        val diskName = _state.value.currentDiskPath
            ?: return BookmarkResult.Error("No disk loaded")
        val diskUri = diskSlots.lastLoadedUri(DiskSlotManager.DRIVE_1)
            ?: return BookmarkResult.Error("No disk loaded")
        val s = _state.value
        val existing = bookmarkManager.findByDiskUri(diskUri.toString())
        if (existing != null) {
            val path = existing.saveStatePath ?: bookmarkManager.saveStatePathFor(existing.id)
            EmulatorBridge.nativeSaveState(path)
            bookmarkManager.save(existing.copy(
                saveStatePath = path,
                profileId = profileId,
                inputMode = inputMode,
                appleModelId = s.appleModel.nativeId,
                videoModeIndex = s.videoMode.nativeIndex,
                speedPercent = s.speedPercent,
                speakerVolume = s.speakerVolumePercent,
                mockingboardVolume = s.mockingboardVolumePercent,
                audioMuted = s.audioMuted,
                viewportScale = viewportScale,
                lastPlayed = System.currentTimeMillis()
            ))
            return BookmarkResult.Updated("★ Save state updated!")
        }
        val id = java.util.UUID.randomUUID().toString()
        val allBookmarks = bookmarkManager.getAll()
        if (allBookmarks.size >= Pocket6502Constants.MAX_BOOKMARKS) {
            return BookmarkResult.Error(
                "Bookmark limit reached (${Pocket6502Constants.MAX_BOOKMARKS} max). Delete old bookmarks to save new ones."
            )
        }
        val name = diskName.substringBeforeLast('.').replace('_', ' ')
        val saveStatePath = bookmarkManager.saveStatePathFor(id)
        val saveResult = EmulatorBridge.nativeSaveState(saveStatePath)
        bookmarkManager.save(
            GameBookmark(
                id = id,
                name = name,
                diskUri = diskUri.toString(),
                diskName = diskName,
                disk2Uri = diskSlots.lastLoadedUri(DiskSlotManager.DRIVE_2)?.toString(),
                hdUri = diskSlots.lastLoadedUri(DiskSlotManager.DRIVE_HD)?.toString(),
                profileId = profileId,
                inputMode = inputMode,
                appleModelId = s.appleModel.nativeId,
                videoModeIndex = s.videoMode.nativeIndex,
                speedPercent = s.speedPercent,
                speakerVolume = s.speakerVolumePercent,
                mockingboardVolume = s.mockingboardVolumePercent,
                audioMuted = s.audioMuted,
                viewportScale = viewportScale,
                saveStatePath = if (saveResult == 0) saveStatePath else null
            )
        )
        return BookmarkResult.Created("★ Bookmarked!")
    }

    // --- Disk operations ---

    fun loadDiskFromUri(uri: Uri, name: String?, targetDrive: Int) {
        if (targetDrive == DiskSlotManager.DRIVE_HD) {
            syncRomFolder { loadDiskFromUriInternal(uri, name, targetDrive) }
        } else {
            loadDiskFromUriInternal(uri, name, targetDrive)
        }
    }

    private fun cacheDiskForBookmark(uri: Uri, name: String?, targetDrive: Int) {
        val fileName = name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "disk.dsk"
        if (!diskSlots.isSupportedExtension(fileName)) return
        diskSlots.recordUri(targetDrive, uri)
        try {
            diskSlots.copyUriToCache(uri, targetDrive, fileName)
            diskSlots.recordDisk(targetDrive, fileName)
            syncDiskPathState()
        } catch (e: Exception) {
            _state.update { it.copy(errorMsg = "Disk cache failed: ${e.message ?: "unknown error"}") }
        }
    }

    private fun loadDiskFromUriInternal(uri: Uri, name: String?, targetDrive: Int) {
        val fileName = name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "disk.dsk"
        if (!diskSlots.isSupportedExtension(fileName)) {
            _state.update { it.copy(errorMsg = "Unsupported: $fileName") }
            return
        }
        diskSlots.recordUri(targetDrive, uri)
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
        try {
            val outFile = diskSlots.copyUriToCache(uri, targetDrive, fileName)
            if (!_state.value.emuRunning) {
                diskSlots.recordDisk(targetDrive, fileName)
                syncDiskPathState()
            } else if (isHardDisk) {
                val result = EmulatorBridge.nativeInsertHardDisk(outFile.absolutePath, 1)
                if (result == 0) {
                    diskSlots.recordDisk(DiskSlotManager.DRIVE_HD, fileName)
                    syncDiskPathState()
                    _state.update { it.copy(errorMsg = "") }
                } else {
                    _state.update { it.copy(errorMsg = "HD insert failed (code $result)") }
                }
            } else {
                val result = EmulatorBridge.nativeInsertDisk(outFile.absolutePath, targetDrive)
                if (result == 0) {
                    diskSlots.recordDisk(targetDrive, fileName)
                    syncDiskPathState()
                    _state.update { it.copy(errorMsg = "") }
                } else {
                    _state.update { it.copy(
                        errorMsg = "Disk insert failed (code $result)"
                    ) }
                }
            }
        } catch (e: Exception) {
            _state.update { it.copy(errorMsg = "File error: ${e.message}") }
        }
    }

    fun ejectDrive(drive: Int) {
        if (_state.value.emuRunning) {
            if (drive == DiskSlotManager.DRIVE_HD) {
                EmulatorBridge.nativeEjectHardDisk(1)
            } else {
                EmulatorBridge.nativeEjectDisk(drive)
            }
        }
        diskSlots.ejectDisk(drive)
        syncDiskPathState()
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
        if (modelId == _state.value.appleModel.nativeId) return
        modelSwitchJob?.cancel()
        modelSwitchJob = syncRomFolder {
            val missing = missingRoms(modelId, hardDisk = diskSlots.currentHdPath != null)
            if (missing.isNotEmpty()) {
                refreshRomStatuses()
                _state.update { it.copy(
                    showRomSetup = true,
                    romSetupMessage = "The requested model requires: " +
                        missing.joinToString { it.spec.canonicalName }
                ) }
                return@syncRomFolder
            }
            _state.update { it.copy(appleModel = AppleModel.fromNativeIdOrDefault(modelId)) }
            prefs.appleModelId = modelId
            if (_state.value.emuRunning) {
                if (_state.value.appleModel.nativeId != modelId) return@syncRomFolder
                stopLoops()
                _state.update { it.copy(nativeReady = false) }
                EmulatorBridge.nativeStop()
                nativeAlive = false
                _state.update { it.copy(emuRunning = false) }
                val d1Cache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
                val hdCache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
                bootEmulatorAfterRomSync(d1Cache, hdCache)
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
        diskActivityJob = viewModelScope.launch {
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
        if (nativeAlive) {
            EmulatorBridge.nativeStop()
            nativeAlive = false
        }
        _state.update { it.copy(romSetupBusy = false, nativeReady = false, emuRunning = false) }
    }

    companion object {
        val APPLE_MODEL_OPTIONS: List<AppleModel> = AppleModel.entries

        val VIDEO_MODE_LABELS: List<String> = VideoMode.entries.map { it.label }
    }
}
