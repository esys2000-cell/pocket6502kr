package com.rainbowdev.pocket.core

import android.graphics.Bitmap

/**
 * The engine the app talks to: forwards every call to the engine of the
 * machine started last, which [engineFor] picks from the started model.
 * Switching stops the other one first, so only one ever runs. Calls before
 * the first start go to [first].
 *
 * Asking about a model ([speedLimits], [frameSize]) goes to that model's
 * engine, running or not.
 */
class EngineSwitch(private val engineFor: (MachineModel) -> Engine, first: Engine) : Engine {
    @Volatile
    private var current: Engine = first

    @Synchronized
    private fun select(model: MachineModel): Engine {
        val engine = engineFor(model)
        if (engine !== current) {
            current.stop()
            current = engine
        }
        return engine
    }

    override fun start(start: EngineStart): EngineStartResult = select(start.model).start(start)
    override fun run() = current.run()
    override fun stop() = current.stop()
    override fun setPaused(paused: Boolean) = current.setPaused(paused)
    override fun reset() = current.reset()
    override fun setSpeedPercent(percent: Int): Int = current.setSpeedPercent(percent)
    override fun speedLimits(model: MachineModel): IntRange = engineFor(model).speedLimits(model)
    override fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize =
        engineFor(model).frameSize(model, showBorder)
    override fun pixelAspect(model: MachineModel): Float = engineFor(model).pixelAspect(model)
    override fun frameLines(model: MachineModel): FrameLines = engineFor(model).frameLines(model)
    override fun copyFrame(bitmap: Bitmap, force: Boolean): FrameCopy = current.copyFrame(bitmap, force)
    override fun snapshotFrame(): ScreenGrab? = current.snapshotFrame()
    override fun setAudioMuted(muted: Boolean) = current.setAudioMuted(muted)
    override fun setVolume(percent: Int): Int = current.setVolume(percent)
    override fun insert(slot: SlotId, path: String): Int = current.insert(slot, path)
    override fun eject(slot: SlotId): Int = current.eject(slot)
    override fun flushMedia(): Int = current.flushMedia()
    override fun saveState(path: String): SaveStateResult = current.saveState(path)
    override fun loadState(path: String): SaveStateResult = current.loadState(path)
    override fun lastError(): String = current.lastError()
    override val stoppedByItself: Boolean get() = current.stoppedByItself
    override fun releaseAllInput() = current.releaseAllInput()
    override val capabilities: Capabilities get() = current.capabilities
}
