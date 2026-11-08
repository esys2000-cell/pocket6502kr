package com.pocket6502.disk

import android.net.Uri
import com.pocket6502.core.Drives
import com.pocket6502.core.MachineModel
import com.pocket6502.core.MediaSlot
import com.pocket6502.core.SlotId
import java.io.File

/**
 * [Drives] on the app's [DiskSlotManager], which keeps the family's slots;
 * the machine's are those of [model], the one in use.
 */
class AppDrives(private val manager: DiskSlotManager, private val model: () -> MachineModel) : Drives {
    override val slots: List<MediaSlot> get() = model().slots
    override fun fileName(drive: SlotId) = manager.fileName(drive)
    override fun folderPath(drive: SlotId) = manager.folderPath(drive)
    override fun hasDisk(drive: SlotId) = manager.hasDisk(drive)
    override fun workingCopy(drive: SlotId) = manager.cachedDisk(drive)
    override fun isWriteProtected(drive: SlotId) = manager.isWriteProtected(drive)
    override fun setWriteProtected(drive: SlotId, on: Boolean) = manager.setWriteProtected(drive, on)
    override fun isSupported(fileName: String) = manager.isSupportedExtension(fileName)
    override fun fileNameOf(uri: String) = Uri.parse(uri).lastPathSegment?.substringAfterLast('/')

    override fun stage(uri: String, drive: SlotId, fileName: String): Drives.Staged {
        val parsed = Uri.parse(uri)
        val staged = manager.stageFromUri(parsed, drive, fileName)
        return object : Drives.Staged {
            override fun mount(folderPath: String?) = manager.mountStaged(staged, drive, fileName, parsed, folderPath)
            override fun discard() = manager.discardStaged(staged)
        }
    }

    override fun eject(drive: SlotId) { manager.ejectDisk(drive) }
    override fun sourceUri(drive: SlotId) = manager.lastLoadedUri(drive)?.toString()
    override fun hashOf(uri: String) = manager.hashOfUri(Uri.parse(uri))
    override fun mount(uri: String, drive: SlotId, fileName: String, folderPath: String?) {
        manager.mountFromUri(Uri.parse(uri), drive, fileName, folderPath)
    }
    override fun mountCopy(
        copy: File, drive: SlotId, fileName: String, sourceUri: String?, sourceHash: String?, folderPath: String?
    ) {
        manager.mountFromSnapshot(copy, drive, fileName, sourceUri?.let(Uri::parse), sourceHash, folderPath)
    }
    override fun move(from: SlotId, to: SlotId) = manager.moveDisk(from, to)
    override fun writeBack(drive: SlotId) = manager.writeBack(drive)
    override fun writeBackAll() = manager.writeBackAll()
}
