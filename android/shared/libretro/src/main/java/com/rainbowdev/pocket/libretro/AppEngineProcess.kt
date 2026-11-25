package com.rainbowdev.pocket.libretro

import android.graphics.Bitmap
import android.os.DeadObjectException
import com.rainbowdev.pocket.core.FrameCopy
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey

/**
 * An [EngineProcess] that's a [LibretroService] in its own process: each
 * call goes across to [engine], its codes become named results, and a
 * process found dead makes [gone] true. [unbind] lets go of the service.
 */
internal class AppEngineProcess(
    private val engine: ILibretroEngine,
    private val unbind: () -> Unit
) : EngineProcess {
    @Volatile
    override var gone = false
        private set

    @Volatile
    private var frames: FrameMemory? = null

    /** The process has died (its binder's death notice). */
    fun markGone() {
        gone = true
    }

    override fun load(load: GameLoad): LoadResult = across(LoadResult.Gone) {
        val options = load.game.options.entries.toList()
        val code = engine.load(
            load.coreLibrary,
            load.game.content,
            load.game.systemFolder,
            load.saveFolder,
            options.map { it.key }.toTypedArray(),
            options.map { it.value }.toTypedArray(),
            load.typing.hostPairs(),
            load.loadingLightsMask()
        )
        HostCodes.loadProblem(code)?.let { LoadResult.NotLoaded(it, engine.lastMessage()) } ?: attachFrames()
    }

    private fun attachFrames(): LoadResult {
        val memory = engine.frames()?.let { FrameMemory.attach(it, engine.framesSize()) }
            ?: return LoadResult.NotLoaded(LoadProblem.NO_FRAME_MEMORY, "")
        frames = memory
        return LoadResult.Loaded
    }

    override fun run() = across(Unit) { engine.run() }
    override fun setPaused(paused: Boolean) = across(Unit) { engine.setPaused(paused) }
    override fun drawWhilePaused() = across(Unit) { engine.drawWhilePaused() }
    override fun reset() = across(Unit) { engine.reset() }
    override fun setSpeedPercent(percent: Int) = across(Unit) { engine.setSpeedPercent(percent) }
    override fun setFastLoading(on: Boolean) = across(Unit) { engine.setFastLoading(on) }
    override fun setVolume(percent: Int) = across(Unit) { engine.setVolume(percent) }
    override fun setMuted(muted: Boolean) = across(Unit) { engine.setMuted(muted) }

    override fun insert(path: String): MediaResult =
        across(MediaResult.Gone) { HostCodes.mediaResult(engine.insert(path), engine::lastMessage) }

    override fun eject(): MediaResult =
        across(MediaResult.Gone) { HostCodes.mediaResult(engine.eject(), engine::lastMessage) }

    override fun pressTapeKey(key: TapeKey): MediaResult =
        across(MediaResult.Gone) { HostCodes.mediaResult(engine.pressTapeKey(HostCodes.tapeKey(key)), engine::lastMessage) }

    override fun tapeDeck(): TapeDeckNow? = across(null) { HostCodes.tapeDeck(engine.tapeDeck()) }

    override fun insertTape(path: String): MediaResult =
        across(MediaResult.Gone) { HostCodes.mediaResult(engine.insertTape(path), engine::lastMessage) }

    override fun readSectorAs(read: SectorRead): MediaResult =
        across(MediaResult.Gone) { HostCodes.mediaResult(engine.readSectorAs(read.drive, read.sector, read.bytes), engine::lastMessage) }

    override fun ejectTape(): MediaResult =
        across(MediaResult.Gone) { HostCodes.mediaResult(engine.ejectTape(), engine::lastMessage) }

    override fun saveState(path: String): SaveStateResult =
        across(SaveStateResult.NotRunning) { HostCodes.stateResult(engine.saveState(path), engine::lastMessage) }

    override fun loadState(path: String): SaveStateResult =
        across(SaveStateResult.NotRunning) { HostCodes.stateResult(engine.loadState(path), engine::lastMessage) }

    override fun readMemory(space: String, address: Long, size: Int): ByteArray? =
        across(null) { engine.readMemory(space, address, size) }

    override fun setOptions(options: Map<String, String>): Boolean = across(false) {
        engine.setOptions(options.keys.toTypedArray(), options.values.toTypedArray()) == HostCodes.OK
    }

    override fun key(code: Int, down: Boolean) = across(Unit) { engine.key(code, down) }
    override fun joypad(port: Int, buttons: Int) = across(Unit) { engine.joypad(port, buttons) }
    override fun analog(port: Int, stick: Int, x: Int, y: Int) = across(Unit) { engine.analog(port, stick, x, y) }
    override fun mouse(dx: Int, dy: Int, buttons: Int) = across(Unit) { engine.mouse(dx, dy, buttons) }
    override fun type(keys: ByteArray): Int = across(0) { engine.type(keys) }
    override fun cancelTyping() = across(Unit) { engine.cancelTyping() }
    override fun typingRemaining(): Int = across(-1) { engine.typingRemaining() }

    override fun copyFrame(bitmap: Bitmap, crop: FrameCrop, force: Boolean): FrameCopy =
        frames?.copy(bitmap, crop, force) ?: FrameCopy.NONE
    override fun snapshotFrame(crop: FrameCrop): IntArray? = frames?.snapshot(crop)
    override fun lights(): Int = frames?.lights() ?: 0
    override fun head(drive: Int): DriveHead? = frames?.head(drive)

    override fun close() {
        across(Unit) { engine.close() }
        unbind()
        frames?.detach()
        frames = null
    }

    /** [call] across to the process; [ifGone] when it's dead (or found to be now). */
    private inline fun <T> across(ifGone: T, call: () -> T): T {
        if (gone) return ifGone
        return try {
            call()
        } catch (dead: DeadObjectException) {
            gone = true
            ifGone
        }
    }
}
