package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.SlotId
import java.io.File

/**
 * Pretend drives for the boot, disk and save tests, the Orb's unless
 * [slots] says: disks by file name, user files by URI, and a [log] of what
 * was done to them in order.
 */
class FakeDrives(override val slots: List<MediaSlot> = OrbSlots.ALL) : Drives {

    /** [uri]: the user's file it writes back to; null for a save's copy with none. */
    class Disk(val name: String, val uri: String?, val folderPath: String?, var protected: Boolean = false)

    val disks = mutableMapOf<SlotId, Disk>()
    /** Real files standing in for a drive's working copy (e.g. a disk image a test built). */
    val workingCopies = mutableMapOf<SlotId, File>()
    /** User files that can be read, by URI; anything else is gone from the folder. */
    val userFiles = mutableSetOf<String>()
    /** URIs too large to be a disk. */
    val tooLarge = mutableSetOf<String>()
    /** The disk inside each zip, by URI; a zip not here holds none. */
    val zipDisks = mutableMapOf<String, String>()
    /** What [writeBack] says for each drive (Unchanged when not set). */
    val writeBackResults = mutableMapOf<SlotId, WriteBackResult>()
    var failMount = false
    val log = mutableListOf<String>()

    fun insert(drive: SlotId, name: String, folderPath: String? = null) {
        disks[drive] = Disk(name, "content://games/$name", folderPath)
    }

    override fun fileName(drive: SlotId) = disks[drive]?.name
    override fun folderPath(drive: SlotId) = disks[drive]?.folderPath
    override fun hasDisk(drive: SlotId) = drive in disks
    override fun workingCopy(drive: SlotId) =
        disks[drive]?.let { workingCopies[drive] ?: File("/work/d${drive.number}/${it.name}") }
    override fun isWriteProtected(drive: SlotId) = disks[drive]?.protected == true
    override fun setWriteProtected(drive: SlotId, on: Boolean): Boolean {
        val disk = disks[drive] ?: return false
        disk.protected = on
        log += "protect ${drive.number} $on"
        return true
    }
    override fun fileNameOf(uri: String) = uri.substringAfterLast('/')

    override fun stage(uri: String, drive: SlotId, fileName: String): Drives.Staged {
        if (uri in tooLarge) throw DiskTooLargeException(fileName, slot(drive).maxBytes)
        if (uri !in userFiles) throw DiskUnavailableException(fileName, null)
        if (Packing.isZip(fileName) && zipDisks[uri]?.let(slot(drive)::takes) != true) {
            throw DiskUnsupportedException(fileName)
        }
        log += "stage ${drive.number} $fileName"
        return object : Drives.Staged {
            override fun mount(folderPath: String?): File {
                if (failMount) error("storage full")
                disks[drive] = Disk(fileName, uri, folderPath)
                log += "mount ${drive.number} $fileName"
                return workingCopy(drive)!!
            }
            override fun discard() { log += "discard ${drive.number}" }
        }
    }

    override fun eject(drive: SlotId) {
        disks.remove(drive)
        workingCopies.remove(drive)
        log += "eject ${drive.number}"
    }

    /** User files' content hashes, by URI (a file not here can't be read). */
    val userHashes = mutableMapOf<String, String>()

    override fun sourceUri(drive: SlotId) = disks[drive]?.uri
    override fun hashOf(uri: String) = userHashes[uri]

    override fun mount(uri: String, drive: SlotId, fileName: String, folderPath: String?) {
        if (uri !in userFiles && uri !in userHashes) error("gone")
        disks[drive] = Disk(fileName, uri, folderPath)
        log += "uri ${drive.number} $fileName"
    }

    override fun mountCopy(
        copy: File, drive: SlotId, fileName: String, sourceUri: String?, sourceHash: String?, folderPath: String?
    ) {
        if (failMount) error("disk full")
        disks[drive] = Disk(fileName, sourceUri, folderPath)
        log += "copy ${drive.number} $fileName reach=$sourceUri"
    }

    override fun move(from: SlotId, to: SlotId): Boolean {
        if (to in disks) return false
        val disk = disks.remove(from) ?: return false
        disks[to] = disk
        workingCopies.remove(from)?.let { workingCopies[to] = it }
        log += "move ${from.number} ${to.number}"
        return true
    }

    override fun writeBack(drive: SlotId): WriteBackResult {
        log += "writeBack ${drive.number}"
        return writeBackResults[drive] ?: WriteBackResult.Unchanged
    }

    override fun writeBackAll() = slots.map { writeBack(it.id) }
}
