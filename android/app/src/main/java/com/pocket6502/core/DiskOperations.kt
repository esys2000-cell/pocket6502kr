package com.pocket6502.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Putting disks in and taking them out, WRITE PROTECT, and saving what the
 * machine wrote back to the user's files. Every function runs inside
 * [MachineController.exclusive] (the caller holds it), so a disk never
 * changes under a boot or a save state.
 */
class DiskOperations(
    private val machine: MachineController,
    private val drives: Drives,
    private val ui: UiFeedback,
    private val display: DriveDisplay,
    /** A hard disk needs its firmware ROM. */
    private val roms: BootRoms,
    private val log: AppLog,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    /**
     * Puts the disk at [uri] in [drive]: [read], then [put]. If it can't be
     * read (renamed, moved or deleted outside the app), the drive keeps its
     * disk and a running game carries on. Returns true if it went in.
     * [folderPath]: where the disk sits in the disk folder ("Games/x.dsk"), if known.
     */
    suspend fun insert(uri: String, name: String?, drive: SlotId, folderPath: String?): Boolean {
        val disk = read(uri, name, drive) ?: return false
        return put(disk, folderPath)
    }

    /** A disk read from the user's file for [drive], not in it yet: [put] it there, or [discard] it. */
    class ReadDisk(val fileName: String, val drive: SlotId, private val staged: Drives.Staged) {
        fun mount(folderPath: String?) = staged.mount(folderPath)
        fun discard() = staged.discard()
    }

    /**
     * Reads the disk at [uri] for [drive] on [model] (a hard disk needs the
     * model's firmware ROM), changing no drive but one already holding it.
     * Null, and the reason said, if it can't be read.
     *
     * A disk is in one drive at most: two working copies of one file would
     * each write back over the other's saves. So a disk already in another
     * drive comes out of it first, what the game wrote to it saved, and the
     * new copy is read with those writes.
     */
    suspend fun read(uri: String, name: String?, drive: SlotId, model: AppleModel = ui.current.appleModel): ReadDisk? {
        val fileName = name ?: drives.fileNameOf(uri) ?: "disk.dsk"
        if (!drives.isSupported(fileName)) {
            ui.report("Unsupported: $fileName")
            return null
        }
        if (drives.slot(drive).kind == MediaKind.HARD_DISK) {
            val missing = roms.missing(model.nativeId, hardDisk = true)
            if (missing.isNotEmpty()) {
                roms.showSetup(RomSetup.missingMessage("Hard-disk support requires: ", missing))
                return null
            }
        }
        drives.slots.map { it.id }.filter { it != drive && drives.sourceUri(it) == uri }.forEach { eject(it) }
        return try {
            ReadDisk(fileName, drive, withContext(io) { drives.stage(uri, drive, fileName) })
        } catch (e: DiskUnavailableException) {
            log.warn("can't open $fileName", e)
            ui.report(unavailableMessage(fileName))
            ui.diskUnavailable(fileName)
            null
        } catch (e: DiskTooLargeException) {
            val limitMb = Drives.MAX_DISK_BYTES / (1024 * 1024)
            ui.report("$fileName is too large to be an Apple II disk (over $limitMb MB).")
            null
        } catch (e: Exception) {
            log.warn("can't read $fileName", e)
            ui.report("Couldn't read $fileName: ${e.message}")
            null
        }
    }

    /** Puts [disk] in its drive, the drive's old disk out (saved first) and into a running machine. True if it went in. */
    suspend fun put(disk: ReadDisk, folderPath: String?): Boolean {
        val drive = disk.drive
        val fileName = disk.fileName
        val isHardDisk = drives.slot(drive).kind == MediaKind.HARD_DISK
        val messages = mutableListOf<String>()
        // Swapping disks: take the old one out and save what the game wrote
        // to it before its working copy is replaced.
        if (drives.hasDisk(drive)) {
            ejectFromMachine(drive)
            messages += writeBackMessages(listOf(withContext(io) { drives.writeBack(drive) }))
        }
        val workingCopy = try {
            withContext(io) { disk.mount(folderPath) }
        } catch (e: Exception) {
            // Only app storage is involved here (e.g. it's full).
            disk.discard()
            if (drives.hasDisk(drive)) drives.eject(drive)
            display.disksChanged()
            ui.report(messages + "File error: ${e.message}")
            return false
        }
        if (machine.alive) {
            // The engine says why it refused (AppleWin's image error, KEGS's "no free drive").
            val refusal = machine.onControl {
                val result = insert(drive, workingCopy.absolutePath)
                if (result == 0) null else lastError().ifEmpty { "error $result" }
            }
            if (refusal != null) {
                drives.eject(drive)
                messages += if (isHardDisk) "Couldn't put $fileName in the hard disk drive: $refusal."
                else "Couldn't put $fileName in the drive: $refusal."
            }
        }
        display.disksChanged()
        ui.report(messages)
        return drives.hasDisk(drive)
    }

    /** Takes [drive]'s disk out, saving what the machine wrote to it first. */
    suspend fun eject(drive: SlotId) {
        ejectFromMachine(drive)
        // Ejecting closed the image, so the working copy is complete.
        val result = withContext(io) { drives.writeBack(drive) }
        drives.eject(drive)
        display.disksChanged()
        ui.report(writeBackMessages(listOf(result)))
    }

    /**
     * Write-protects (or unprotects) the floppy in [drive] until it's
     * ejected or swapped. Works with or without a game running: it's kept with
     * the disk and applied whenever the machine starts. While running it takes
     * effect at once: the next write fails as on a real Apple II with the
     * notch covered.
     */
    suspend fun setWriteProtect(drive: SlotId, on: Boolean) {
        if (drives.slot(drive).kind != MediaKind.FLOPPY) return
        if (!drives.setWriteProtected(drive, on)) return
        if (machine.alive) {
            val result = machine.onControl { capabilities.writeProtect?.set(drive, on) }
            if (result == null) {
                // The drive keeps the setting; an engine with WRITE PROTECT takes it at start.
                log.warn("write protect ${drives.slot(drive).label}: the running machine can't")
                display.showWriteProtect(drive, on)
                return
            }
            val stays = alwaysProtectedMessage(result)
            if (stays != null) {
                drives.setWriteProtected(drive, true)
                display.showWriteProtect(drive, true)
                // The OK dialog: it pauses the game until it's read.
                ui.report(stays)
                return
            }
            // The next drive-light poll shows what the drive really has.
            if (result != 0) log.warn("write protect ${drives.slot(drive).label} failed ($result)")
        }
        display.showWriteProtect(drive, on)
    }

    /**
     * Saves every changed disk to the user's files, the machine carrying on
     * (it flushes its writes first), and says what couldn't be saved.
     */
    suspend fun writeBackAll() {
        if (machine.alive) machine.onControl { flushMedia() }
        ui.report(writeBackMessages(withContext(io) { drives.writeBackAll() }))
    }

    private suspend fun ejectFromMachine(drive: SlotId) {
        if (!machine.alive) return
        machine.onControl { eject(drive) }
    }

    companion object {
        // One line break: MessageDialog shows each line as its own paragraph.

        /** Why the IIgs keeps a disk write-protected ([KegsBridge]'s codes); null for any other result. */
        fun alwaysProtectedMessage(result: Int): String? = when (result) {
            // A .zip/.gz runs from an unpacked copy: writes would never reach the user's file.
            KegsBridge.PACKED_DISK ->
                "This disk is zipped. The IIgs emulator runs it using a temporary unzipped copy. " +
                    "Any writes do not go back to the zip archive thus write-protection stays ON.\n" +
                    "To save games on it, unzip it and put the unzipped disk in the drive."
            KegsBridge.NIB_READ_ONLY ->
                "The IIgs emulator can only read .nib disks, thus write-protection stays ON.\n" +
                    "To save games on it, play it on a II, II Plus or IIe, or use a .dsk or .woz copy of it."
            KegsBridge.READ_ONLY_FILE ->
                "The IIgs emulator can't write to this disk's file, thus write-protection stays ON."
            else -> null
        }

        fun unavailableMessage(fileName: String) =
            "$fileName isn't in the folder any more. It may have been renamed, moved or deleted.\n" +
                "Nothing was changed. Tap UPDATE in the disk library to refresh it."
    }
}
