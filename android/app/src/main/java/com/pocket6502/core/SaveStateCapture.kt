package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.RunningGame
import java.io.File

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
    val fullReturnMode: String? = null,
    /** WORDS's word lists on ([com.pocket6502.words.WordListChoice.serialize]). */
    val wordLists: String? = null
)

/**
 * Saving a state, after the machine state itself is written: the picture,
 * a copy of each disk, and the [GameBookmark] describing them. On failure
 * nothing is left behind.
 */
class SaveStateCapture(private val drives: Drives, private val files: SaveFiles) {

    sealed class Result {
        class Saved(val bookmark: GameBookmark) : Result()
        class Failed(val message: String) : Result()
    }

    fun saveStatePathFor(id: String) = files.saveStatePathFor(id)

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
        val saveStatePath = files.saveStatePathFor(id)
        val thumbnailPath = files.thumbnailPathFor(id)
        fun discard() {
            File(saveStatePath).delete()
            File(thumbnailPath).delete()
        }
        files.writeThumbnail(frame, thumbnailPath)
        val hashes = mutableMapOf<Int, String>()
        try {
            for (drive in DRIVES) {
                val cache = drives.workingCopy(drive) ?: continue
                hashes[drive] = files.storeDiskCopy(cache)
            }
        } catch (e: Exception) {
            discard()
            files.pruneDiskCopies()
            return Result.Failed("Could not save the disk: ${e.message}")
        }
        if (hashes.isEmpty() && game == null) {
            discard()
            return Result.Failed("No disk loaded")
        }
        return Result.Saved(
            GameBookmark(
                id = id,
                diskUri = drives.sourceUri(DiskSlotManager.DRIVE_1).orEmpty(),
                diskName = drives.fileName(DiskSlotManager.DRIVE_1).orEmpty(),
                disk2Uri = drives.sourceUri(DiskSlotManager.DRIVE_2),
                disk2Name = drives.fileName(DiskSlotManager.DRIVE_2),
                hdUri = drives.sourceUri(DiskSlotManager.DRIVE_HD),
                hdName = drives.fileName(DiskSlotManager.DRIVE_HD),
                diskHash = hashes[DiskSlotManager.DRIVE_1],
                disk2Hash = hashes[DiskSlotManager.DRIVE_2],
                hdHash = hashes[DiskSlotManager.DRIVE_HD],
                diskPath = drives.folderPath(DiskSlotManager.DRIVE_1),
                disk2Path = drives.folderPath(DiskSlotManager.DRIVE_2),
                hdPath = drives.folderPath(DiskSlotManager.DRIVE_HD),
                diskWriteProtected = drives.isWriteProtected(DiskSlotManager.DRIVE_1),
                disk2WriteProtected = drives.isWriteProtected(DiskSlotManager.DRIVE_2),
                profileId = controls.profileId,
                inputMode = controls.inputMode,
                fullReturnMode = controls.fullReturnMode,
                wordLists = controls.wordLists,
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
                gameDisks = game?.disks?.toList()?.sorted(),
                iigsRom = game?.iigsRom?.label
            )
        )
    }

    private companion object {
        val DRIVES = listOf(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_HD)
    }
}
