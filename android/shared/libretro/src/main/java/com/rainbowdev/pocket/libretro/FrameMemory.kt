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

    fun copy(bitmap: Bitmap, force: Boolean): FrameCopy = synchronized(lock) {
        if (handle == 0L) FrameCopy.NONE else FrameCopy(nativeCopy(handle, bitmap, force))
    }

    /** As [com.rainbowdev.pocket.core.Engine.snapshotFrame]. */
    fun snapshot(): IntArray? = synchronized(lock) {
        if (handle == 0L) null else nativeSnapshot(handle)
    }

    /** The machine's lights, bit n the core's LED n; as they last were, after the process has gone. */
    fun lights(): Int = synchronized(lock) {
        if (handle == 0L) 0 else nativeLights(handle)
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
        @JvmStatic private external fun nativeCopy(handle: Long, bitmap: Bitmap, force: Boolean): Int
        @JvmStatic private external fun nativeSnapshot(handle: Long): IntArray?
        @JvmStatic private external fun nativeLights(handle: Long): Int
        @JvmStatic private external fun nativeDetach(handle: Long)
    }
}
