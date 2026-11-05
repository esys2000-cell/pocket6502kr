package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager
import java.io.File

/**
 * Pretend drives for the boot, disk and save tests: disks by file name, user
 * files by URI, and a [log] of what was done to them in order.
 */
class FakeDrives : Drives {
    class Disk(val name: String, val uri: String, val folderPath: String?, var protected: Boolean = false)

    val disks = mutableMapOf<Int, Disk>()
    /** Real files standing in for a drive's working copy (e.g. a disk image a test built). */
    val workingCopies = mutableMapOf<Int, File>()
    /** User files that can be read, by URI; anything else is gone from the folder. */
    val userFiles = mutableSetOf<String>()
    /** URIs too large to be a disk. */
    val tooLarge = mutableSetOf<String>()
    /** What [writeBack] says for each drive (Unchanged when not set). */
    val writeBackResults = mutableMapOf<Int, DiskSlotManager.WriteBackResult>()
    var failMount = false
    val log = mutableListOf<String>()

    fun insert(drive: Int, name: String, folderPath: String? = null) {
        disks[drive] = Disk(name, "content://games/$name", folderPath)
    }

    override fun fileName(drive: Int) = disks[drive]?.name
    override fun folderPath(drive: Int) = disks[drive]?.folderPath
    override fun hasDisk(drive: Int) = drive in disks
    override fun workingCopy(drive: Int) =
        disks[drive]?.let { workingCopies[drive] ?: File("/work/d$drive/${it.name}") }
    override fun isWriteProtected(drive: Int) = disks[drive]?.protected == true
    override fun setWriteProtected(drive: Int, on: Boolean): Boolean {
        val disk = disks[drive] ?: return false
        disk.protected = on
        log += "protect $drive $on"
        return true
    }
    override fun isSupported(fileName: String) = !fileName.endsWith(".txt")
    override fun fileNameOf(uri: String) = uri.substringAfterLast('/')

    override fun stage(uri: String, drive: Int, fileName: String): Drives.Staged {
        if (uri in tooLarge) throw DiskSlotManager.DiskTooLargeException(fileName)
        if (uri !in userFiles) throw DiskSlotManager.DiskUnavailableException(fileName, null)
        log += "stage $drive $fileName"
        return object : Drives.Staged {
            override fun mount(folderPath: String?): File {
                if (failMount) error("storage full")
                disks[drive] = Disk(fileName, uri, folderPath)
                log += "mount $drive $fileName"
                return workingCopy(drive)!!
            }
            override fun discard() { log += "discard $drive" }
        }
    }

    override fun eject(drive: Int) {
        disks.remove(drive)
        workingCopies.remove(drive)
        log += "eject $drive"
    }

    /** User files' content hashes, by URI (a file not here can't be read). */
    val userHashes = mutableMapOf<String, String>()

    override fun sourceUri(drive: Int) = disks[drive]?.uri
    override fun hashOf(uri: String) = userHashes[uri]

    override fun mount(uri: String, drive: Int, fileName: String, folderPath: String?) {
        if (uri !in userFiles && uri !in userHashes) error("gone")
        disks[drive] = Disk(fileName, uri, folderPath)
        log += "uri $drive $fileName"
    }

    override fun mountCopy(
        copy: File, drive: Int, fileName: String, sourceUri: String?, sourceHash: String?, folderPath: String?
    ) {
        if (failMount) error("disk full")
        disks[drive] = Disk(fileName, sourceUri.orEmpty(), folderPath)
        log += "copy $drive $fileName reach=$sourceUri"
    }

    override fun move(from: Int, to: Int): Boolean {
        if (to in disks) return false
        val disk = disks.remove(from) ?: return false
        disks[to] = disk
        workingCopies.remove(from)?.let { workingCopies[to] = it }
        log += "move $from $to"
        return true
    }

    override fun writeBack(drive: Int): DiskSlotManager.WriteBackResult {
        log += "writeBack $drive"
        return writeBackResults[drive] ?: DiskSlotManager.WriteBackResult.Unchanged
    }

    override fun writeBackAll() =
        listOf(DiskSlotManager.DRIVE_1, DiskSlotManager.DRIVE_2, DiskSlotManager.DRIVE_HD).map(::writeBack)
}
