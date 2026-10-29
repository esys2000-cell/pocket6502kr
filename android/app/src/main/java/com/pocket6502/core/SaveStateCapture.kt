package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.RunningGame
import java.io.File

/**
 * What saving a state needs: the drives as they are now and where the
 * save's files go. [AppSaveStateStore] in the app; a fake in tests.
 */
interface SaveStateStore {
    fun saveStatePathFor(id: String): String
    fun thumbnailPathFor(id: String): String
    /** The working copy in [drive], or null when it's empty. */
    fun cachedDisk(drive: Int): File?
    /** Keeps a copy of [disk] with the save; returns its hash. */
    fun storeDiskSnapshot(disk: File): String
    /** Drops disk copies no save uses any more. */
    fun pruneDiskSnapshots()
    fun sourceUri(drive: Int): String?
    fun fileName(drive: Int): String?
    fun folderPath(drive: Int): String?
    /** The user's WRITE PROTECT on [drive]'s disk. */
    fun isWriteProtected(drive: Int): Boolean
    /** Writes the screen [frame] as the save's picture; failures are ignored. */
    fun writeThumbnail(frame: IntArray?, path: String)
}

/** The machine settings a save records, as the screen shows them. */
data class SavedSettings(
    val appleModelId: Int,
    val videoModeIndex: Int,
    val videoShaderId: String,
    val speedPercent: Int,
    val speakerVolume: Int,
    val mockingboardVolume: Int,
    val audioMuted: Boolean
)

/** The controls in use when the state was saved. */
data class SavedControls(
    val profileId: String?,
    val inputMode: String?,
    val viewportScale: Float?,
    /** FULL pulled down with the keyboard button: the input it goes back to. */
    val fullReturnMode: String? = null
)

/**
 * Saving a state, after the machine state itself is written: the picture,
 * a copy of each disk, and the [GameBookmark] describing them. On failure
 * nothing is left behind.
 */
class SaveStateCapture(private val store: SaveStateStore) {

    sealed class Result {
        class Saved(val bookmark: GameBookmark) : Result()
        class Failed(val message: String) : Result()
    }

    fun saveStatePathFor(id: String) = store.saveStatePathFor(id)

    /**
     * [frame] is the screen grabbed with the state at [saveStatePathFor] ([id]).
     * [game] is the running game: with no disk anywhere the save is still
     * fine when it's known, since some games run from memory.
     */
    fun finish(
        id: String,
        frame: IntArray?,
        game: RunningGame?,
        settings: SavedSettings,
        controls: SavedControls,
        hidden: Boolean,
        now: Long = System.currentTimeMillis()
    ): Result {
        val saveStatePath = store.saveStatePathFor(id)
        val thumbnailPath = store.thumbnailPathFor(id)
        fun discard() {
            File(saveStatePath).delete()
            File(thumbnailPath).delete()
        }
        store.writeThumbnail(frame, thumbnailPath)
        val hashes = mutableMapOf<Int, String>()
        try {
            for (drive in DRIVES) {
                val cache = store.cachedDisk(drive) ?: continue
                hashes[drive] = store.storeDiskSnapshot(cache)
            }
        } catch (e: Exception) {
            discard()
            store.pruneDiskSnapshots()
            return Result.Failed("Could not save the disk: ${e.message}")
        }
        if (hashes.isEmpty() && game == null) {
            discard()
            return Result.Failed("No disk loaded")
        }
        return Result.Saved(
            GameBookmark(
                id = id,
                diskUri = store.sourceUri(DiskSlotManager.DRIVE_1).orEmpty(),
                diskName = store.fileName(DiskSlotManager.DRIVE_1).orEmpty(),
                disk2Uri = store.sourceUri(DiskSlotManager.DRIVE_2),
                disk2Name = store.fileName(DiskSlotManager.DRIVE_2),
                hdUri = store.sourceUri(DiskSlotManager.DRIVE_HD),
                hdName = store.fileName(DiskSlotManager.DRIVE_HD),
                diskHash = hashes[DiskSlotManager.DRIVE_1],
                disk2Hash = hashes[DiskSlotManager.DRIVE_2],
                hdHash = hashes[DiskSlotManager.DRIVE_HD],
                diskPath = store.folderPath(DiskSlotManager.DRIVE_1),
                disk2Path = store.folderPath(DiskSlotManager.DRIVE_2),
                hdPath = store.folderPath(DiskSlotManager.DRIVE_HD),
                diskWriteProtected = store.isWriteProtected(DiskSlotManager.DRIVE_1),
                disk2WriteProtected = store.isWriteProtected(DiskSlotManager.DRIVE_2),
                profileId = controls.profileId,
                inputMode = controls.inputMode,
                fullReturnMode = controls.fullReturnMode,
                appleModelId = settings.appleModelId,
                videoModeIndex = settings.videoModeIndex,
                videoShaderId = settings.videoShaderId,
                speedPercent = settings.speedPercent,
                speakerVolume = settings.speakerVolume,
                mockingboardVolume = settings.mockingboardVolume,
                audioMuted = settings.audioMuted,
                viewportScale = controls.viewportScale,
                saveStatePath = saveStatePath,
                createdAt = now,
                lastPlayed = now,
                hidden = hidden,
                gameTitle = game?.title,
                bootDisk = game?.bootDisk,
                bootPath = game?.bootPath,
                gameDisks = game?.disks?.toList()?.sorted()
            )
        )
    }

    private companion object {
        val DRIVES = listOf(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_HD)
    }
}
