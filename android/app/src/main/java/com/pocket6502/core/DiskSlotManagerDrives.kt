package com.pocket6502.core

import android.net.Uri
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmarkManager

/** What the user is told when a disk's changes didn't reach their file; null when all is well. */
fun writeBackMessage(result: DiskSlotManager.WriteBackResult): String? = when (result) {
    is DiskSlotManager.WriteBackResult.Rescued ->
        "Couldn't save changes to ${result.fileName} (${result.reason}). A copy was kept in app storage."
    is DiskSlotManager.WriteBackResult.Failed ->
        "Couldn't save changes to ${result.fileName}: ${result.reason}"
    else -> null
}

fun writeBackMessages(results: List<DiskSlotManager.WriteBackResult>): List<String> =
    results.mapNotNull(::writeBackMessage)

/** [SaveStateDrives] on the app's real drives and the save list's disk copies. */
class DiskSlotManagerDrives(
    private val slots: DiskSlotManager,
    private val saves: GameBookmarkManager
) : SaveStateDrives {
    override fun hashOf(uri: String): String? = slots.hashOfUri(Uri.parse(uri))
    override fun hasSnapshot(hash: String): Boolean = saves.diskSnapshotFile(hash).exists()
    override fun isSupported(fileName: String): Boolean = slots.isSupportedExtension(fileName)
    override fun fileNameOf(uri: String): String? = Uri.parse(uri).lastPathSegment?.substringAfterLast('/')
    override fun eject(drive: Int) { slots.ejectDisk(drive) }

    override fun mountFromSnapshot(
        hash: String, drive: Int, fileName: String, reachableUri: String?, userHash: String?, folderPath: String?
    ) {
        slots.mountFromSnapshot(saves.diskSnapshotFile(hash), drive, fileName, reachableUri?.let(Uri::parse), userHash, folderPath)
    }

    override fun mountFromUri(uri: String, drive: Int, fileName: String, folderPath: String?) {
        slots.mountFromUri(Uri.parse(uri), drive, fileName, folderPath)
    }

    override fun writeBack(drive: Int): String? = writeBackMessage(slots.writeBack(drive))
    override fun setWriteProtected(drive: Int, on: Boolean) { slots.setWriteProtected(drive, on) }
}
