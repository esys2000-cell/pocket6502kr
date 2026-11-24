package com.rainbowdev.pocket.libretro

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import com.rainbowdev.pocket.core.FrameCopy

/**
 * The engine process's frames, in the app's process (frames_jni.c): its
 * shared memory, mapped read-only. The mapping outlives the process, so
 * after a crash the last frame stays. [copy] is the render thread's,
 * [snapshot] the control thread's; [detach] may come from either.
 */
internal class FrameMemory private constructor(private var handle: Long) {
    private val lock = Any()

    /** The newest frame, less [crop], into [bitmap], which must be the cropped frame's size. */
    fun copy(bitmap: Bitmap, crop: FrameCrop, force: Boolean): FrameCopy = synchronized(lock) {
        if (handle == 0L) {
            FrameCopy.NONE
        } else {
            FrameCopy(nativeCopy(handle, bitmap, crop.left, crop.top, crop.right, crop.bottom, force))
        }
    }

    /** As [com.rainbowdev.pocket.core.Engine.snapshotFrame], less [crop]. */
    fun snapshot(crop: FrameCrop): IntArray? = synchronized(lock) {
        if (handle == 0L) null else nativeSnapshot(handle, crop.left, crop.top, crop.right, crop.bottom)
    }

    /** The machine's lights, bit n the core's LED n; as they last were, after the process has gone. */
    fun lights(): Int = synchronized(lock) {
        if (handle == 0L) 0 else nativeLights(handle)
    }

    /** Where the head of the core's [drive] (from 1) is; null when the core doesn't say. As they last were, after the process has gone. */
    fun head(drive: Int): DriveHead? = synchronized(lock) {
        if (handle == 0L) null else nativeHead(handle, drive)?.let { (track, side) -> DriveHead(track, side.takeIf { it >= 0 }) }
    }

    fun detach() = synchronized(lock) {
        if (handle != 0L) nativeDetach(handle)
        handle = 0L
    }

    companion object {
        init {
            System.loadLibrary("pocketframes")
        }

        /** Maps [frames] ([size] bytes), closing it; null if it isn't the frames' memory. */
        fun attach(frames: ParcelFileDescriptor, size: Long): FrameMemory? = frames.use { map(it.fd, size) }

        /** Maps the frames' memory at [fd] ([size] bytes), which stays its owner's to close; null as [attach]. */
        fun map(fd: Int, size: Long): FrameMemory? =
            nativeAttach(fd, size).takeIf { handle -> handle != 0L }?.let(::FrameMemory)

        @JvmStatic private external fun nativeAttach(fd: Int, size: Long): Long
        @JvmStatic private external fun nativeCopy(
            handle: Long, bitmap: Bitmap, left: Int, top: Int, right: Int, bottom: Int, force: Boolean
        ): Int
        @JvmStatic private external fun nativeSnapshot(handle: Long, left: Int, top: Int, right: Int, bottom: Int): IntArray?
        @JvmStatic private external fun nativeLights(handle: Long): Int
        /** [track, side (-1: one-sided)]; null when not known. */
        @JvmStatic private external fun nativeHead(handle: Long, drive: Int): IntArray?
        @JvmStatic private external fun nativeDetach(handle: Long)
    }
}
