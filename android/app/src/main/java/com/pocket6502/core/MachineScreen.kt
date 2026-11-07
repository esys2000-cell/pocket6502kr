package com.pocket6502.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pocket6502.words.AppleTextScreen
import java.io.File

/**
 * What's on the Apple's screen now: as a picture (SET AS PICTURE) and as
 * text (WORDS). Read on the control thread; null or false with nothing running.
 */
class MachineScreen(
    private val machine: MachineController,
    /** Writes a native screen grab as a JPEG at the path; false if nothing was written ([writeScreenThumbnail]). */
    private val writePicture: (frame: IntArray, path: String) -> Boolean,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    /**
     * Saves the screen as a 280×192 JPEG at [path], replacing the picture
     * there only once the new one is complete. False if nothing is running
     * or the picture couldn't be saved.
     */
    suspend fun savePicture(path: String): Boolean {
        val frame = machine.onControl { if (machine.alive) snapshotFrame() else null } ?: return false
        return withContext(io) {
            val file = File(path)
            file.parentFile?.mkdirs()
            val tmp = File("$path.tmp")
            writePicture(frame, tmp.path) && tmp.length() > 0 &&
                (tmp.renameTo(file) || run { file.delete(); tmp.renameTo(file) })
        }
    }

    /** The Apple's text screen now, or null (nothing running, or graphics only). */
    suspend fun readText(): AppleTextScreen? =
        machine.onControl {
            val text = capabilities.textScreen
            if (machine.alive && text != null) text.read()?.let { AppleTextScreen.from(it, text.area) } else null
        }
}
