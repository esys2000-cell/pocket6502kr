package com.rainbowdev.pocket.libretro

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.Process
import java.io.File

/**
 * The engine process (SHARED_MODULES_DESIGN.md 9.10): runs in its own
 * process (`:libretro`, the manifest), so a core that crashes takes only
 * itself down. It takes one game, and the process ends when the game is
 * closed or the app lets go of it: a core can't be trusted to start a
 * second game, so the next game gets a new process.
 */
class LibretroService : Service() {
    private val lock = Any()
    private var ended = false

    private val engine = object : ILibretroEngine.Stub() {
        override fun load(
            coreLibrary: String,
            content: String,
            systemFolder: String,
            saveFolder: String,
            optionKeys: Array<String>,
            optionValues: Array<String>,
            typing: IntArray,
            loadingLights: Int
        ): Int {
            // By name alone: the app's libraries stay in its APK, where the linker finds them.
            val core = File(coreLibrary).name
            return LibretroHost.nativeLoad(core, content, systemFolder, saveFolder, optionKeys, optionValues, typing, loadingLights)
        }

        override fun lastMessage(): String = LibretroHost.nativeLastMessage()

        override fun frames(): ParcelFileDescriptor? =
            LibretroHost.nativeFramesFd().takeIf { it >= 0 }?.let(ParcelFileDescriptor::fromFd)

        override fun framesSize(): Long = LibretroHost.nativeFramesSize()

        override fun run() = LibretroHost.nativeRun()
        override fun setPaused(paused: Boolean) = LibretroHost.nativeSetPaused(paused)
        override fun drawWhilePaused() = LibretroHost.nativeDrawWhilePaused()
        override fun reset() = LibretroHost.nativeReset()
        override fun setSpeedPercent(percent: Int) = LibretroHost.nativeSetSpeed(percent)
        override fun setFastLoading(on: Boolean) = LibretroHost.nativeSetFastLoading(on)
        override fun setVolume(percent: Int) = LibretroHost.nativeSetVolume(percent)
        override fun setMuted(muted: Boolean) = LibretroHost.nativeSetMuted(muted)

        override fun insert(path: String): Int = LibretroHost.nativeInsert(path)
        override fun eject(): Int = LibretroHost.nativeEject()
        override fun pressTapeKey(key: Int): Int = LibretroHost.nativePressTapeKey(key)
        override fun tapeDeck(): IntArray? = LibretroHost.nativeTapeDeck()
        override fun insertTape(path: String): Int = LibretroHost.nativeInsertTape(path)
        override fun readSectorAs(drive: Int, sector: Int, bytes: ByteArray): Int = LibretroHost.nativeReadSectorAs(drive, sector, bytes)
        override fun ejectTape(): Int = LibretroHost.nativeEjectTape()
        override fun saveState(path: String): Int = LibretroHost.nativeSaveState(path)
        override fun loadState(path: String): Int = LibretroHost.nativeLoadState(path)
        override fun readMemory(space: String, address: Long, size: Int): ByteArray? =
            LibretroHost.nativeReadMemory(space, address, size)
        override fun setOptions(keys: Array<String>, values: Array<String>): Int =
            LibretroHost.nativeSetOptions(keys, values)

        override fun key(code: Int, down: Boolean) = LibretroHost.nativeKey(code, down)
        override fun joypad(port: Int, buttons: Int) = LibretroHost.nativeJoypad(port, buttons)
        override fun analog(port: Int, stick: Int, x: Int, y: Int) = LibretroHost.nativeAnalog(port, stick, x, y)
        override fun mouse(dx: Int, dy: Int, buttons: Int) = LibretroHost.nativeMouse(dx, dy, buttons)
        override fun type(keys: ByteArray): Int = LibretroHost.nativeType(keys)
        override fun cancelTyping() = LibretroHost.nativeCancelTyping()
        override fun typingRemaining(): Int = LibretroHost.nativeTypingRemaining()

        override fun close() = end()
    }

    override fun onBind(intent: Intent): IBinder = engine

    /** The app let go without closing (it died, or gave up on the process). */
    override fun onUnbind(intent: Intent): Boolean {
        end()
        return false
    }

    private fun end() {
        synchronized(lock) {
            if (ended) return
            ended = true
            LibretroHost.nativeClose()
        }
        Process.killProcess(Process.myPid())
    }
}
