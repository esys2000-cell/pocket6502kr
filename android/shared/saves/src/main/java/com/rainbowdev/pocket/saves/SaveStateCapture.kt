package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.ScreenGrab
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.Drives
import java.io.File

/** The machine settings a save records, as the screen shows them. */
data class SavedSettings(
    val modelId: Int,
    /** The alternative ROM the machine runs on (the IIgs's 01 or 03); null for a model with none. */
    val romChoice: RomChoice?,
    val videoModeIndex: Int,
    val videoShaderId: String,
    val speedPercent: Int,
    val speakerVolume: Int,
    val soundCardVolume: Int,
    val audioMuted: Boolean,
    /** The port the stick drives, on a model with a choice of ports. */
    val joystickPort: Int?,
    /** The port device in, on a model that takes them. */
    val portDevice: Int? = null
)

/** The controls in use when the state was saved. */
data class SavedControls(
    val profileId: String?,
    val inputMode: String?,
    val viewportScale: Float?,
    /** FULL pulled down with the keyboard button: the input it goes back to. */
    val fullReturnMode: String? = null,
    /** WORDS's word lists on, as WORDS writes them. */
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

    /** What [slot] holds, with its copy's [hash]; null when it's empty. */
    private fun savedMedium(slot: SlotId, hash: String?): SavedMedium? {
        val name = drives.fileName(slot)
        val uri = drives.sourceUri(slot)
        if (name == null && uri == null && hash == null) return null
        return SavedMedium(name, uri, hash, drives.folderPath(slot), drives.isWriteProtected(slot))
    }

    /**
     * [grab] is the screen grabbed with the state at [saveStatePathFor] ([id]).
     * [game] is the running game: with no disk anywhere the save is still
     * fine when it's known, since some games run from memory. The save holds
     * [machineDrives]' disks: the running model's drives, not other families'.
     */
    fun finish(
        id: String,
        grab: ScreenGrab?,
        game: RunningGame?,
        machineDrives: List<MediaSlot>,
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
        files.writeThumbnail(grab, thumbnailPath)
        val hashes = mutableMapOf<SlotId, String>()
        try {
            for (drive in machineDrives.map { it.id }) {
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
                media = machineDrives.mapNotNull { slot -> savedMedium(slot.id, hashes[slot.id])?.let { slot.id to it } }.toMap(),
                profileId = controls.profileId,
                inputMode = controls.inputMode,
                fullReturnMode = controls.fullReturnMode,
                wordLists = controls.wordLists,
                modelId = settings.modelId,
                videoModeIndex = settings.videoModeIndex,
                videoShaderId = settings.videoShaderId,
                speedPercent = settings.speedPercent,
                speakerVolume = settings.speakerVolume,
                soundCardVolume = settings.soundCardVolume,
                audioMuted = settings.audioMuted,
                joystickPort = settings.joystickPort,
                portDevice = settings.portDevice,
                viewportScale = controls.viewportScale,
                saveStatePath = saveStatePath,
                createdAt = now,
                lastPlayed = now,
                hidden = hidden,
                gameTitle = game?.title,
                bootDisk = game?.bootDisk,
                bootPath = game?.bootPath,
                gameDisks = game?.disks?.toList()?.sorted(),
                romChoice = settings.romChoice?.label
            )
        )
    }
}
