package com.rainbowdev.pocket.core

import android.graphics.Bitmap

/**
 * Where the screen gets the running machine's frames. Called on the render
 * thread every vsync, outside [MachineController]'s control thread: copying a
 * frame is the one engine call made from there.
 */
fun interface FrameSource {
    /** Copies the latest frame into [bitmap], as [Engine.copyFrame]. */
    fun copyFrame(bitmap: Bitmap, force: Boolean): FrameCopy
}
