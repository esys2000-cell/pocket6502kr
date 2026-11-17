package com.rainbowdev.pocket.saves

import android.graphics.Bitmap
import com.rainbowdev.pocket.core.ScreenGrab
import java.io.File
import java.io.FileOutputStream

/** A save-slot picture's height in pixels; its width follows the picture's shape ([thumbnailWidth]). */
private const val SAVE_THUMB_HEIGHT = 192
private const val SAVE_THUMB_JPEG_QUALITY = 85

/**
 * Writes a screen grab as a save-slot picture: a JPEG [SAVE_THUMB_HEIGHT]
 * high, as wide as the picture's shape on the machine's screen makes it
 * (280 for the Apple II; the IIgs's is wider, not squashed; a C64's
 * pixels narrower than square). Returns false if nothing was written.
 */
fun writeScreenThumbnail(grab: ScreenGrab?, path: String): Boolean {
    val frame = grab?.frame
    if (frame == null || frame.size < 2) return false
    val w = frame[0]
    val h = frame[1]
    if (w <= 0 || h <= 0 || frame.size != 2 + w * h) return false
    return try {
        val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        full.setPixels(frame, 2, w, 0, 0, w, h)
        val thumbHeight = SAVE_THUMB_HEIGHT
        val thumb = Bitmap.createScaledBitmap(full, thumbnailWidth(w, h, grab.pixelAspect), thumbHeight, true)
        full.recycle()
        FileOutputStream(path).use {
            thumb.compress(Bitmap.CompressFormat.JPEG, SAVE_THUMB_JPEG_QUALITY, it)
        }
        thumb.recycle()
        true
    } catch (_: Exception) {
        false
    }
}

/** A save picture's width for a [width] × [height] frame of [pixelAspect] pixels: its shape at [SAVE_THUMB_HEIGHT] high. */
internal fun thumbnailWidth(width: Int, height: Int, pixelAspect: Float): Int =
    Math.round(width * pixelAspect * SAVE_THUMB_HEIGHT / height)

/** [SaveFiles] in the app's save list folders. */
class AppSaveFiles(private val saves: GameBookmarkManager) : SaveFiles {
    override fun saveStatePathFor(id: String) = saves.saveStatePathFor(id)
    override fun thumbnailPathFor(id: String) = saves.thumbnailPathFor(id)
    override fun writeThumbnail(grab: ScreenGrab?, path: String) { writeScreenThumbnail(grab, path) }
    override fun diskCopy(hash: String): File? = saves.diskSnapshotFile(hash).takeIf { it.exists() }
    override fun storeDiskCopy(disk: File): String = saves.storeDiskSnapshot(disk)
    override fun pruneDiskCopies() { saves.pruneDiskSnapshots() }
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
