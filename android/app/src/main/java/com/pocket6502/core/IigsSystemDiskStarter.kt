package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Where the IIgs System disk choice lives and how the user's files are read
 * in place ([AppSystemDiskStore] in the app; a fake in tests).
 */
interface SystemDiskStore {
    /** The System disk chosen, kept in the settings; null if none. */
    var chosen: IigsSystemDisk.Ref?
    /** What the user's file at [uri] is, read in place (no copy); null when it can't be opened. */
    fun kindOf(uri: String, name: String): IigsSystemDisk.Kind?
    /** The user's file at [uri] can still be opened. */
    fun canOpen(uri: String): Boolean
}

/**
 * The IIgs System disk (IIGS_DESIGN.md section 7): the GS/OS disk chosen in
 * the disk browser (its GS/OS row, or when a game asks for it), and the step
 * before each IIgs start that puts it in D1 (the game moved to D2) when the
 * game in D1 can't start itself.
 * What a disk is comes from [IigsSystemDisk]; the drives from [Drives].
 */
class IigsSystemDiskStarter(
    private val drives: Drives,
    private val store: SystemDiskStore,
    private val log: AppLog,
    private val io: CoroutineDispatcher = Dispatchers.IO
) : SystemDiskStep {

    /** The System disk chosen, or null. */
    val chosen: IigsSystemDisk.Ref? get() = store.chosen

    /**
     * What [prepareStart] did, and what to tell the user: [question] asks
     * them to choose the System disk (choosing it starts the game again with
     * it, see [gameNeedsIt]), [message] is for the OK dialog, [notice] for a
     * short notice. Null when there's nothing to say.
     */
    sealed class Prepared(
        val question: String? = null,
        val message: String? = null,
        val notice: String? = null
    ) {
        /** Nothing to do: D1 is empty or starts itself. */
        data object Nothing : Prepared()
        /** The System disk is in D1 and the game in D2. */
        data object Moved : Prepared(notice = "Started with the System disk in D1. Your game is in D2.")
        /** The game needs the System disk, but D2 holds a disk, so there's nowhere to move the game. */
        data object DriveTwoTaken : Prepared(
            notice = "Take the disk out of D2 to start with the IIgs System disk, then RESET."
        )
        data class NoneChosen(val game: String) : Prepared(
            question = "$game needs GS/OS to start. Choose your IIgs System disk " +
                "(a GS/OS disk, such as System 6.0.1) and it starts with it."
        )
        data class Missing(val disk: String, val game: String) : Prepared(
            question = "$game needs GS/OS to start, but the IIgs System disk ($disk) isn't in the " +
                "folder any more: it may have been renamed, moved or deleted. Choose it again."
        )
        data class Failed(val disk: String, val game: String) : Prepared(
            message = "Couldn't put the IIgs System disk ($disk) in D1, so $game started without it."
        )
    }

    /** The game in D1 can't start without the System disk (it isn't GS/OS itself). */
    suspend fun gameNeedsIt(): Boolean = withContext(io) {
        drives.workingCopy(DiskSlotManager.DRIVE_1)
            ?.let { IigsSystemDisk.kindOf(it) == IigsSystemDisk.Kind.NEEDS_SYSTEM_DISK } == true
    }

    /**
     * Before a IIgs start, with no machine running: when D1 holds a game that
     * can't start itself and D2 is free, the game moves to D2 and the System
     * disk goes in D1. Otherwise (or if the System disk can't be read) the
     * drives stay as they are and the game starts alone, as it would have.
     * With no System disk chosen, that's said first: D2 doesn't matter yet.
     */
    override suspend fun prepareStart(): Prepared = withContext(io) {
        if (!gameNeedsIt()) return@withContext Prepared.Nothing
        val gameName = drives.fileName(DiskSlotManager.DRIVE_1) ?: "The game in D1"
        val ref = chosen ?: return@withContext Prepared.NoneChosen(gameName)
        if (drives.hasDisk(DiskSlotManager.DRIVE_2)) return@withContext Prepared.DriveTwoTaken
        // Read the System disk before touching the drives.
        val staged = try {
            drives.stage(ref.uri, DiskSlotManager.DRIVE_1, ref.name)
        } catch (e: Exception) {
            log.warn("System disk ${ref.name} unavailable", e)
            return@withContext Prepared.Missing(ref.name, gameName)
        }
        if (!drives.move(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2)) {
            staged.discard()
            return@withContext Prepared.Failed(ref.name, gameName)
        }
        try {
            staged.mount(ref.folderPath)
            Prepared.Moved
        } catch (e: Exception) {
            log.warn("can't mount the System disk", e)
            staged.discard()
            drives.move(DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_1)
            Prepared.Failed(ref.name, gameName)
        }
    }

    /** The System disk in D1 with a disk in D2 is how [prepareStart] leaves a game that needs GS/OS. */
    override fun gameDrive(): Int {
        val inDrive1 = chosen?.uri?.let { it == drives.sourceUri(DiskSlotManager.DRIVE_1) } == true
        return if (inDrive1 && drives.hasDisk(DiskSlotManager.DRIVE_2)) DiskSlotManager.DRIVE_2 else DiskSlotManager.DRIVE_1
    }

    /** What [choose] found. */
    enum class Choice { CHOSEN, NOT_GSOS, UNAVAILABLE }

    /** The disk browser picked [uri] as the System disk: kept if it starts GS/OS. */
    suspend fun choose(uri: String, name: String, folderPath: String?): Choice {
        val kind = withContext(io) { store.kindOf(uri, name) } ?: return Choice.UNAVAILABLE
        if (kind != IigsSystemDisk.Kind.SYSTEM_DISK) return Choice.NOT_GSOS
        store.chosen = IigsSystemDisk.Ref(uri, name, folderPath)
        return Choice.CHOSEN
    }

    fun clear() {
        store.chosen = null
    }

    /** Whether the chosen System disk can still be opened (false if none is chosen). */
    suspend fun chosenIsThere(): Boolean {
        val ref = chosen ?: return false
        return withContext(io) { store.canOpen(ref.uri) }
    }
}
