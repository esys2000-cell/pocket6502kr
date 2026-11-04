package com.pocket6502.core

import android.content.Context
import android.net.Uri
import android.util.Log
import com.pocket6502.core.settings.PreferencesManager
import com.pocket6502.disk.DiskSlotManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The IIgs System disk (IIGS_DESIGN.md section 7): the GS/OS disk chosen in
 * SYS ▸ IIgs SYSTEM DISK, and the step before each IIgs start that puts it
 * in D1 (the game moved to D2) when the game in D1 can't start itself.
 * What a disk is comes from [IigsSystemDisk]; the drives from [DiskSlotManager].
 */
class IigsSystemDiskStarter(
    private val context: Context,
    private val diskSlots: DiskSlotManager,
    private val prefs: PreferencesManager
) {

    /** The System disk chosen, or null. */
    val chosen: IigsSystemDisk.Ref? get() = prefs.iigsSystemDisk

    /**
     * What [prepareStart] did. [message] is for the OK dialog and [notice]
     * for a short notice; null when there's nothing to say.
     */
    sealed class Prepared(val message: String? = null, val notice: String? = null) {
        /** Nothing to do: D1 is empty or starts itself. */
        data object Nothing : Prepared()
        /** The System disk is in D1 and the game in D2. */
        data object Moved : Prepared(notice = "Started with the System disk in D1. Your game is in D2.")
        /** The game needs the System disk, but D2 holds a disk, so there's nowhere to move the game. */
        data object DriveTwoTaken : Prepared(
            notice = "Take the disk out of D2 to start with the IIgs System disk, then RESET."
        )
        data class NoneChosen(val game: String) : Prepared(
            "$game can't start by itself: it needs GS/OS (the IIgs system disk).\n" +
                "Choose a GS/OS disk in SYS ▸ IIgs SYSTEM DISK, then RESET."
        )
        data class Missing(val disk: String, val game: String) : Prepared(
            "The IIgs System disk ($disk) isn't in the folder any more. " +
                "It may have been renamed, moved or deleted, so $game started without it.\n" +
                "Choose the System disk again in SYS ▸ IIgs SYSTEM DISK, then RESET."
        )
        data class Failed(val disk: String, val game: String) : Prepared(
            "Couldn't put the IIgs System disk ($disk) in D1, so $game started without it."
        )
    }

    /**
     * Before a IIgs start, with no machine running: when D1 holds a game that
     * can't start itself and D2 is free, the game moves to D2 and the System
     * disk goes in D1. Otherwise (or if the System disk can't be read) the
     * drives stay as they are and the game starts alone, as it would have.
     * With no System disk chosen, that's said first: D2 doesn't matter yet.
     */
    suspend fun prepareStart(): Prepared = withContext(Dispatchers.IO) {
        val game = diskSlots.cachedDisk(DiskSlotManager.DRIVE_1) ?: return@withContext Prepared.Nothing
        if (IigsSystemDisk.kindOf(game) != IigsSystemDisk.Kind.NEEDS_SYSTEM_DISK) return@withContext Prepared.Nothing
        val gameName = diskSlots.currentDiskPath ?: game.name
        val ref = chosen ?: return@withContext Prepared.NoneChosen(gameName)
        if (diskSlots.hasDisk(DiskSlotManager.DRIVE_2)) return@withContext Prepared.DriveTwoTaken
        val uri = Uri.parse(ref.uri)
        // Read the System disk before touching the drives.
        val staged = try {
            diskSlots.stageFromUri(uri, DiskSlotManager.DRIVE_1, ref.name)
        } catch (e: Exception) {
            Log.w(TAG, "System disk ${ref.name} unavailable", e)
            return@withContext Prepared.Missing(ref.name, gameName)
        }
        if (!diskSlots.moveDisk(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2)) {
            diskSlots.discardStaged(staged)
            return@withContext Prepared.Failed(ref.name, gameName)
        }
        try {
            diskSlots.mountStaged(staged, DiskSlotManager.DRIVE_1, ref.name, uri, ref.folderPath)
            Prepared.Moved
        } catch (e: Exception) {
            Log.w(TAG, "can't mount the System disk", e)
            diskSlots.discardStaged(staged)
            diskSlots.moveDisk(DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_1)
            Prepared.Failed(ref.name, gameName)
        }
    }

    /** What [choose] found. */
    enum class Choice { CHOSEN, NOT_GSOS, UNAVAILABLE }

    /** SYS ▸ IIgs SYSTEM DISK ▸ CHOOSE DISK picked [uri]: kept if it starts GS/OS. */
    suspend fun choose(uri: Uri, name: String, folderPath: String?): Choice {
        val kind = withContext(Dispatchers.IO) { kindAt(uri, name) } ?: return Choice.UNAVAILABLE
        if (kind != IigsSystemDisk.Kind.SYSTEM_DISK) return Choice.NOT_GSOS
        prefs.iigsSystemDisk = IigsSystemDisk.Ref(uri.toString(), name, folderPath)
        return Choice.CHOSEN
    }

    fun clear() {
        prefs.iigsSystemDisk = null
    }

    /** Whether the chosen System disk can still be opened (false if none is chosen). */
    suspend fun chosenIsThere(): Boolean {
        val ref = chosen ?: return false
        return withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openFileDescriptor(Uri.parse(ref.uri), "r")?.use { true } }
                .getOrNull() == true
        }
    }

    /** What the user's file at [uri] is, read in place (no copy); null when it can't be opened. */
    private fun kindAt(uri: Uri, name: String): IigsSystemDisk.Kind? {
        val fd = try {
            context.contentResolver.openFileDescriptor(uri, "r")
        } catch (e: Exception) {
            null
        } ?: return null
        // The stream owns the descriptor: closing it closes the descriptor.
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).channel.use { channel ->
            IigsSystemDisk.kindOf(name, channel)
        }
    }

    private companion object {
        const val TAG = "IigsSystemDisk"
    }
}
