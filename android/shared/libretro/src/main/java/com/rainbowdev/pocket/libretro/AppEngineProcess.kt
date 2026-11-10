package com.rainbowdev.pocket.libretro

import android.graphics.Bitmap
import android.os.DeadObjectException
import com.rainbowdev.pocket.core.FrameCopy
import com.rainbowdev.pocket.core.SaveStateResult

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
            load.typing.strokes.flatMap { listOf(it.key, it.modifier) }.toIntArray()
        )
        when (code) {
            HostCodes.OK -> attachFrames()
            HostCodes.NO_CORE -> notLoaded(LoadProblem.NO_CORE)
            HostCodes.NOT_A_CORE -> notLoaded(LoadProblem.NOT_A_CORE)
            HostCodes.UNREADABLE -> notLoaded(LoadProblem.UNREADABLE)
            HostCodes.REFUSED -> notLoaded(LoadProblem.REFUSED)
            HostCodes.NO_FRAME_MEMORY -> notLoaded(LoadProblem.NO_FRAME_MEMORY)
            else -> error("the engine process answered a load with $code")
        }
    }

    private fun attachFrames(): LoadResult {
        val memory = engine.frames()?.let { FrameMemory.attach(it, engine.framesSize()) }
            ?: return LoadResult.NotLoaded(LoadProblem.NO_FRAME_MEMORY, "")
        frames = memory
        return LoadResult.Loaded
    }

    private fun notLoaded(problem: LoadProblem) = LoadResult.NotLoaded(problem, engine.lastMessage())

    override fun run() = across(Unit) { engine.run() }
    override fun setPaused(paused: Boolean) = across(Unit) { engine.setPaused(paused) }
    override fun reset() = across(Unit) { engine.reset() }
    override fun setSpeedPercent(percent: Int) = across(Unit) { engine.setSpeedPercent(percent) }
    override fun setVolume(percent: Int) = across(Unit) { engine.setVolume(percent) }
    override fun setMuted(muted: Boolean) = across(Unit) { engine.setMuted(muted) }
    override fun setOption(key: String, value: String) = across(Unit) { engine.setOption(key, value) }

    override fun insert(path: String): MediaResult = across(MediaResult.Gone) { media(engine.insert(path)) }
    override fun eject(): MediaResult = across(MediaResult.Gone) { media(engine.eject()) }

    private fun media(code: Int): MediaResult =
        if (code == HostCodes.OK) MediaResult.Done else MediaResult.Refused(engine.lastMessage())

    override fun saveState(path: String): SaveStateResult =
        across(SaveStateResult.NotRunning) { state(engine.saveState(path)) }

    override fun loadState(path: String): SaveStateResult =
        across(SaveStateResult.NotRunning) { state(engine.loadState(path)) }

    private fun state(code: Int): SaveStateResult = when (code) {
        HostCodes.STATE_DONE -> SaveStateResult.Done
        HostCodes.STATE_NO_FILE -> SaveStateResult.NoFile
        HostCodes.STATE_REFUSED -> SaveStateResult.Refused(engine.lastMessage())
        HostCodes.STATE_NOT_WRITTEN -> SaveStateResult.NotWritten(engine.lastMessage())
        else -> error("the engine process answered a state with $code")
    }

    override fun key(code: Int, down: Boolean) = across(Unit) { engine.key(code, down) }
    override fun joypad(port: Int, buttons: Int) = across(Unit) { engine.joypad(port, buttons) }
    override fun type(keys: ByteArray): Int = across(0) { engine.type(keys) }
    override fun cancelTyping() = across(Unit) { engine.cancelTyping() }
    override fun typingRemaining(): Int = across(-1) { engine.typingRemaining() }

    override fun copyFrame(bitmap: Bitmap, force: Boolean): FrameCopy = frames?.copy(bitmap, force) ?: FrameCopy.NONE
    override fun snapshotFrame(): IntArray? = frames?.snapshot()
    override fun lights(): Int = frames?.lights() ?: 0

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
