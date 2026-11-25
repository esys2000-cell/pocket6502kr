package com.rainbowdev.pocket.libretro

import android.graphics.Bitmap
import com.rainbowdev.pocket.core.FrameCopy
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The PC tests' engine process: the engine's own native code (engine_jni.c,
 * built for the PC by src/test/pc) in the test's JVM, where the app has a
 * [LibretroService] process. The JVM stands in for the process: it takes one
 * game, and no other after [close] (lr_host.h), so each game is a test class
 * of its own ([PcHostTest]). A core that crashes takes the JVM with it,
 * failing its class.
 *
 * The PC has no bitmaps: frames are read with [snapshotFrame], not [copyFrame].
 */
class PcEngineProcess internal constructor(private val onGone: () -> Unit) : EngineProcess {
    @Volatile
    override var gone = false
        private set

    @Volatile
    private var frames: FrameMemory? = null

    override fun load(load: GameLoad): LoadResult {
        if (gone) return LoadResult.Gone
        val options = load.game.options.entries.toList()
        val code = LibretroHost.nativeLoad(
            load.coreLibrary,
            load.game.content,
            load.game.systemFolder,
            load.saveFolder,
            options.map { it.key }.toTypedArray(),
            options.map { it.value }.toTypedArray(),
            load.typing.hostPairs(),
            load.loadingLightsMask()
        )
        HostCodes.loadProblem(code)?.let { return LoadResult.NotLoaded(it, LibretroHost.nativeLastMessage()) }
        frames = FrameMemory.map(LibretroHost.nativeFramesFd(), LibretroHost.nativeFramesSize())
            ?: return LoadResult.NotLoaded(LoadProblem.NO_FRAME_MEMORY, "")
        return LoadResult.Loaded
    }

    override fun run() = whileRunning(Unit) { LibretroHost.nativeRun() }
    override fun setPaused(paused: Boolean) = whileRunning(Unit) { LibretroHost.nativeSetPaused(paused) }
    override fun drawWhilePaused() = whileRunning(Unit) { LibretroHost.nativeDrawWhilePaused() }
    override fun reset() = whileRunning(Unit) { LibretroHost.nativeReset() }
    override fun setSpeedPercent(percent: Int) = whileRunning(Unit) { LibretroHost.nativeSetSpeed(percent) }
    override fun setFastLoading(on: Boolean) = whileRunning(Unit) { LibretroHost.nativeSetFastLoading(on) }
    override fun setVolume(percent: Int) = whileRunning(Unit) { LibretroHost.nativeSetVolume(percent) }
    override fun setMuted(muted: Boolean) = whileRunning(Unit) { LibretroHost.nativeSetMuted(muted) }

    override fun insert(path: String): MediaResult = whileRunning(MediaResult.Gone) {
        HostCodes.mediaResult(LibretroHost.nativeInsert(path), LibretroHost::nativeLastMessage)
    }

    override fun eject(): MediaResult = whileRunning(MediaResult.Gone) {
        HostCodes.mediaResult(LibretroHost.nativeEject(), LibretroHost::nativeLastMessage)
    }

    override fun pressTapeKey(key: TapeKey): MediaResult = whileRunning(MediaResult.Gone) {
        HostCodes.mediaResult(LibretroHost.nativePressTapeKey(HostCodes.tapeKey(key)), LibretroHost::nativeLastMessage)
    }

    override fun tapeDeck(): TapeDeckNow? = whileRunning(null) { HostCodes.tapeDeck(LibretroHost.nativeTapeDeck()) }

    override fun insertTape(path: String): MediaResult = whileRunning(MediaResult.Gone) {
        HostCodes.mediaResult(LibretroHost.nativeInsertTape(path), LibretroHost::nativeLastMessage)
    }

    override fun ejectTape(): MediaResult = whileRunning(MediaResult.Gone) {
        HostCodes.mediaResult(LibretroHost.nativeEjectTape(), LibretroHost::nativeLastMessage)
    }

    override fun readSectorAs(read: SectorRead): MediaResult = whileRunning(MediaResult.Gone) {
        HostCodes.mediaResult(LibretroHost.nativeReadSectorAs(read.drive, read.sector, read.bytes), LibretroHost::nativeLastMessage)
    }

    override fun saveState(path: String): SaveStateResult = whileRunning(SaveStateResult.NotRunning) {
        HostCodes.stateResult(LibretroHost.nativeSaveState(path), LibretroHost::nativeLastMessage)
    }

    override fun loadState(path: String): SaveStateResult = whileRunning(SaveStateResult.NotRunning) {
        HostCodes.stateResult(LibretroHost.nativeLoadState(path), LibretroHost::nativeLastMessage)
    }

    override fun readMemory(space: String, address: Long, size: Int): ByteArray? =
        whileRunning(null) { LibretroHost.nativeReadMemory(space, address, size) }

    override fun setOptions(options: Map<String, String>): Boolean = whileRunning(false) {
        LibretroHost.nativeSetOptions(options.keys.toTypedArray(), options.values.toTypedArray()) == HostCodes.OK
    }

    override fun key(code: Int, down: Boolean) = whileRunning(Unit) { LibretroHost.nativeKey(code, down) }
    override fun joypad(port: Int, buttons: Int) = whileRunning(Unit) { LibretroHost.nativeJoypad(port, buttons) }
    override fun analog(port: Int, stick: Int, x: Int, y: Int) = whileRunning(Unit) { LibretroHost.nativeAnalog(port, stick, x, y) }
    override fun mouse(dx: Int, dy: Int, buttons: Int) = whileRunning(Unit) { LibretroHost.nativeMouse(dx, dy, buttons) }
    override fun type(keys: ByteArray): Int = whileRunning(0) { LibretroHost.nativeType(keys) }
    override fun cancelTyping() = whileRunning(Unit) { LibretroHost.nativeCancelTyping() }
    override fun typingRemaining(): Int = whileRunning(-1) { LibretroHost.nativeTypingRemaining() }

    override fun copyFrame(bitmap: Bitmap, crop: FrameCrop, force: Boolean): FrameCopy =
        error("the PC has no bitmaps: read frames with snapshotFrame")

    override fun snapshotFrame(crop: FrameCrop): IntArray? = frames?.snapshot(crop)
    override fun lights(): Int = frames?.lights() ?: 0
    override fun head(drive: Int): DriveHead? = frames?.head(drive)

    override fun close() {
        if (gone) return
        gone = true
        LibretroHost.nativeClose()
        frames?.detach()
        frames = null
        onGone()
    }

    private inline fun <T> whileRunning(ifGone: T, call: () -> T): T = if (gone) ifGone else call()
}

/**
 * Launches the PC tests' [PcEngineProcess] for [EngineProcesses]: one a JVM,
 * as the host takes one game a process. A second is a test class with two
 * games, so it fails saying so.
 */
class PcProcessLauncher : ProcessLauncher {
    override fun launch(onGone: () -> Unit): EngineProcess {
        check(launched.compareAndSet(false, true)) {
            "one game a JVM: give the second game a test class of its own (PcHostTest)"
        }
        return PcEngineProcess(onGone)
    }

    private companion object {
        val launched = AtomicBoolean(false)
    }
}
