package com.pocket6502.core

import android.graphics.Bitmap
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.GameBookmarkManager
import java.io.File
import java.io.FileOutputStream

/**
 * Writes a native screen grab ([width, height, pixels…]) as a save-slot
 * picture: a JPEG scaled to [Pocket6502Constants.SAVE_THUMB_WIDTH] ×
 * [Pocket6502Constants.SAVE_THUMB_HEIGHT]. Returns false if nothing was written.
 */
fun writeScreenThumbnail(frame: IntArray?, path: String): Boolean {
    if (frame == null || frame.size < 2) return false
    val w = frame[0]
    val h = frame[1]
    if (w <= 0 || h <= 0 || frame.size != 2 + w * h) return false
    return try {
        val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        full.setPixels(frame, 2, w, 0, 0, w, h)
        val thumb = Bitmap.createScaledBitmap(
            full, Pocket6502Constants.SAVE_THUMB_WIDTH, Pocket6502Constants.SAVE_THUMB_HEIGHT, true
        )
        full.recycle()
        FileOutputStream(path).use {
            thumb.compress(Bitmap.CompressFormat.JPEG, Pocket6502Constants.SAVE_THUMB_JPEG_QUALITY, it)
        }
        thumb.recycle()
        true
    } catch (_: Exception) {
        false
    }
}

/** [SaveStateStore] on the app's drives and save list. */
class AppSaveStateStore(
    private val slots: DiskSlotManager,
    private val saves: GameBookmarkManager
) : SaveStateStore {
    override fun saveStatePathFor(id: String) = saves.saveStatePathFor(id)
    override fun thumbnailPathFor(id: String) = saves.thumbnailPathFor(id)
    override fun cachedDisk(drive: Int): File? = slots.cachedDisk(drive)
    override fun storeDiskSnapshot(disk: File): String = saves.storeDiskSnapshot(disk)
    override fun pruneDiskSnapshots() { saves.pruneDiskSnapshots() }
    override fun sourceUri(drive: Int): String? = slots.lastLoadedUri(drive)?.toString()
    override fun fileName(drive: Int): String? = when (drive) {
        DiskSlotManager.DRIVE_1 -> slots.currentDiskPath
        DiskSlotManager.DRIVE_2 -> slots.currentDisk2Path
        DiskSlotManager.DRIVE_HD -> slots.currentHdPath
        else -> null
    }
    override fun folderPath(drive: Int): String? = slots.folderPath(drive)
    override fun isWriteProtected(drive: Int): Boolean = slots.isWriteProtected(drive)
    override fun writeThumbnail(frame: IntArray?, path: String) { writeScreenThumbnail(frame, path) }
}

/** [SaveList] on the app's save list. */
class AppSaveList(private val saves: GameBookmarkManager) : SaveList {
    override fun count() = saves.getAll().size
    override fun save(bookmark: GameBookmark) { saves.save(bookmark) }
    override fun markPlayed(id: String) { saves.updateLastPlayed(id) }
    override fun newSessionId() = saves.newSessionId()
    override fun session() = saves.getSession()
    override fun replaceSession(session: GameBookmark) { saves.replaceSession(session) }
    override fun deleteSession() { saves.deleteSession() }
}
