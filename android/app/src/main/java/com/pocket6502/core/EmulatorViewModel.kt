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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    val romFolderUri: Uri? = null,
    /** Disks are being saved to the user's files; the emulator must stay paused. */
    val diskSaveBusy: Boolean = false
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

    /** Serialises disk mounting, ejecting and write-back so they never interleave. */
    private val diskOps = Mutex()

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
        val hash: String?
    )

    private fun bookmarkDisks(bookmark: GameBookmark): List<BookmarkDisk> = buildList {
        add(BookmarkDisk(
            DiskSlotManager.DRIVE_1, bookmark.diskName,
            bookmark.diskUri.takeIf { it.isNotEmpty() }?.let(Uri::parse), bookmark.diskHash
        ))
        bookmark.disk2Uri?.let { uri ->
            val name = bookmark.disk2Name ?: Uri.parse(uri).lastPathSegment?.substringAfterLast('/') ?: "disk2.dsk"
            add(BookmarkDisk(DiskSlotManager.DRIVE_2, name, Uri.parse(uri), bookmark.disk2Hash))
        }
        if (bookmark.hdUri != null || bookmark.hdHash != null) {
            val uri = bookmark.hdUri?.let(Uri::parse)
            val name = bookmark.hdName ?: uri?.lastPathSegment?.substringAfterLast('/') ?: "disk.hdv"
            add(BookmarkDisk(DiskSlotManager.DRIVE_HD, name, uri, bookmark.hdHash))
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
        diskOps.withLock {
            // Write back first, so the comparison sees what the user's files
            // really contain, including saves made in the current session.
            if (nativeAlive) EmulatorBridge.nativeFlushDisks()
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
        viewModelScope.launch {
            diskOps.withLock { launchBookmarkLocked(bookmark, allowRollback, confirmedMissing) }
        }
    }

    private suspend fun launchBookmarkLocked(
        bookmark: GameBookmark,
        allowRollback: Boolean,
        confirmedMissing: List<String>
    ) {
        if (_state.value.emuRunning) {
            stopLoops()
            _state.update { it.copy(nativeReady = false) }
            EmulatorBridge.nativeStop()
            nativeAlive = false
            _state.update { it.copy(emuRunning = false) }
        }

        val warnings = mutableListOf<String>()
        // Stopping closed every image, so the working copies are complete.
        warnings += writeBackMessages(withContext(Dispatchers.IO) { diskSlots.writeBackAll() })

        val mountError = withContext(Dispatchers.IO) {
            mountBookmarkDisks(bookmark, allowRollback, confirmedMissing, warnings)
        }
        if (mountError != null) {
            syncDiskPathState()
            _state.update { it.copy(errorMsg = (warnings + mountError).joinToString("\n")) }
            return
        }
        syncDiskPathState()

        val d1Cache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1)
        val hdCache = diskSlots.cachedDisk(DiskSlotManager.DRIVE_HD)
        val statePath = bookmark.saveStatePath

        syncRomFolder {
            bootEmulatorAfterRomSync(d1Cache, hdCache) {
                if (statePath != null && java.io.File(statePath).exists()) {
                    val result = EmulatorBridge.nativeLoadState(statePath)
                    if (result != 0) warnings += "Save state load failed ($result)"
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
            // Boot replaces errorMsg, so add the warnings afterwards.
            if (warnings.isNotEmpty()) {
                _state.update { state ->
                    state.copy(errorMsg = (listOf(state.errorMsg) + warnings)
                        .filter { it.isNotEmpty() }.joinToString("\n"))
                }
            }
        }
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
                        drive, disk.fileName, reachableUri, userHash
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
                            "Anything the game saves to the disk will only be saved to this private copy."
                    }
                } else if (userHash != snapshotHash) {
                    // Confirmed roll back: put the user's file back to the bookmark's disk now.
                    warnings += writeBackMessages(listOf(diskSlots.writeBack(drive)))
                }
            } else {
                val uri = disk.uri ?: return "Disk file not found: ${displayName(disk.fileName)}"
                try {
                    diskSlots.mountFromUri(uri, drive, disk.fileName)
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

    sealed class BookmarkResult(val message: String) {
        class Created(message: String) : BookmarkResult(message)
        class Error(message: String) : BookmarkResult(message)
    }

    fun bookmarkCurrentGame(profileId: String?, inputMode: String?, viewportScale: Float?): BookmarkResult {
        if (!_state.value.emuRunning) return BookmarkResult.Error("Emulator not running")
        val diskName = _state.value.currentDiskPath
            ?: return BookmarkResult.Error("No disk loaded")
        val s = _state.value
        val allBookmarks = bookmarkManager.getAll()
        if (allBookmarks.size >= Pocket6502Constants.MAX_BOOKMARKS) {
            return BookmarkResult.Error(
                "Save state limit reached (${Pocket6502Constants.MAX_BOOKMARKS} max). Delete old states to save new ones."
            )
        }
        val id = java.util.UUID.randomUUID().toString()
        val saveStatePath = bookmarkManager.saveStatePathFor(id)
        val thumbnailPath = bookmarkManager.thumbnailPathFor(id)
        // The emulator is paused while the menu is open. Flush so the working
        // disk files match the machine state captured below.
        EmulatorBridge.nativeFlushDisks()
        val saveResult = EmulatorBridge.nativeSaveState(saveStatePath)
        saveThumbnail(thumbnailPath)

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
            return BookmarkResult.Error("Could not save the disk: ${e.message}")
        }
        val diskUri = diskSlots.lastLoadedUri(DiskSlotManager.DRIVE_1)
        if (diskUri == null && hashes[DiskSlotManager.DRIVE_1] == null) {
            File(saveStatePath).delete()
            File(thumbnailPath).delete()
            return BookmarkResult.Error("No disk loaded")
        }
        bookmarkManager.save(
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
                profileId = profileId,
                inputMode = inputMode,
                appleModelId = s.appleModel.nativeId,
                videoModeIndex = s.videoMode.nativeIndex,
                speedPercent = s.speedPercent,
                speakerVolume = s.speakerVolumePercent,
                mockingboardVolume = s.mockingboardVolumePercent,
                audioMuted = s.audioMuted,
                viewportScale = viewportScale,
                saveStatePath = if (saveResult == 0) saveStatePath else null,
                createdAt = System.currentTimeMillis()
            )
        )
        return BookmarkResult.Created("★ State saved!")
    }

    private fun saveThumbnail(path: String) {
        try {
            val snapshot = EmulatorBridge.nativeSnapshotFrame() ?: return
            if (snapshot.size < 2) return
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

    // --- Disk operations ---

    fun loadDiskFromUri(uri: Uri, name: String?, targetDrive: Int) {
        if (targetDrive == DiskSlotManager.DRIVE_HD) {
            syncRomFolder { launchDiskOp { loadDiskFromUriLocked(uri, name, targetDrive) } }
        } else {
            launchDiskOp { loadDiskFromUriLocked(uri, name, targetDrive) }
        }
    }

    private fun launchDiskOp(block: suspend () -> Unit) {
        viewModelScope.launch { diskOps.withLock { block() } }
    }

    private fun nativeEject(drive: Int) {
        if (drive == DiskSlotManager.DRIVE_HD) {
            EmulatorBridge.nativeEjectHardDisk(1)
        } else {
            EmulatorBridge.nativeEjectDisk(drive)
        }
    }

    private suspend fun loadDiskFromUriLocked(uri: Uri, name: String?, targetDrive: Int) {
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
        val running = _state.value.emuRunning
        val messages = mutableListOf<String>()
        // Swapping disks: take the old one out and save what the game wrote
        // to it before its working copy is replaced.
        if (diskSlots.hasDisk(targetDrive)) {
            if (running) nativeEject(targetDrive)
            messages += writeBackMessages(listOf(withContext(Dispatchers.IO) { diskSlots.writeBack(targetDrive) }))
        }
        val outFile = try {
            withContext(Dispatchers.IO) { diskSlots.mountFromUri(uri, targetDrive, fileName) }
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
            val result = if (isHardDisk) {
                EmulatorBridge.nativeInsertHardDisk(outFile.absolutePath, 1)
            } else {
                EmulatorBridge.nativeInsertDisk(outFile.absolutePath, targetDrive)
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
        launchDiskOp {
            if (_state.value.emuRunning) nativeEject(drive)
            // Ejecting closed the image, so the working copy is complete.
            val result = withContext(Dispatchers.IO) { diskSlots.writeBack(drive) }
            diskSlots.ejectDisk(drive)
            syncDiskPathState()
            reportWriteBack(listOf(result))
        }
    }

    /**
     * Saves changed disks to the user's files when the app goes to the
     * background. The caller must already have paused the emulator.
     */
    fun saveDisksForBackground() {
        _state.update { it.copy(diskSaveBusy = true) }
        launchDiskOp {
            try {
                if (nativeAlive) EmulatorBridge.nativeFlushDisks()
                reportWriteBack(withContext(Dispatchers.IO) { diskSlots.writeBackAll() })
            } finally {
                _state.update { it.copy(diskSaveBusy = false) }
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
        // Stopping closed every image. Best effort: the UI is gone, so
        // failures can't be shown, but rescue copies are still kept.
        diskSlots.writeBackAll()
        _state.update { it.copy(romSetupBusy = false, nativeReady = false, emuRunning = false) }
    }

    companion object {
        val APPLE_MODEL_OPTIONS: List<AppleModel> = AppleModel.entries

        val VIDEO_MODE_LABELS: List<String> = VideoMode.entries.map { it.label }
    }
}
