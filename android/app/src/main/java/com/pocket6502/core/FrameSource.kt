package com.pocket6502.core

import android.graphics.Bitmap

/**
 * Where the screen gets the running machine's frames. Called on the render
 * thread every vsync, outside [MachineController]'s control thread: copying a
 * frame is the one engine call made from there.
 */
fun interface FrameSource {
    /**
     * Copies the latest frame into [bitmap]: as [EmulatorBridgeApi.nativeCopyFrameToBitmap],
     * (width shl 16) or height when copied, 0 when there's none, or minus that
     * when [bitmap] is the wrong size.
     */
    fun copyFrame(bitmap: Bitmap, force: Boolean): Int
}
