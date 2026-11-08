package com.pocket6502.core

import android.graphics.Bitmap
import com.pocket6502.roms.RomChoice
import com.pocket6502.words.TextGrid

/**
 * A pretend engine for MachineController tests: records the lifecycle calls
 * made and on which thread, and can be told to fail a start. Its capabilities
 * call the open functions below, so a test can change one by overriding it.
 * [resetStartsMedia]: false for one like KEGS ([Capabilities.resetStartsMedia]).
 * [startsPrograms]: false for one with no START A PROGRAM, like KEGS.
 */
open class FakeEngine(resetStartsMedia: Boolean = true, startsPrograms: Boolean = true) : Engine {
    val calls = mutableListOf<String>()
    val threads = mutableListOf<String>()
    var initResult: EngineStartResult = EngineStartResult.Started
    var errorText = ""
    var paused: Boolean? = null
    var running = false

    protected fun record(call: String) {
        calls += call
        threads += Thread.currentThread().name
    }

    /** The IIgs ROM the last machine was started on. */
    var initIigsRom: RomChoice? = null
    override fun start(start: EngineStart): EngineStartResult {
        record("init")
        initIigsRom = start.romChoice
        return initResult
    }
    override fun run() { record("run"); running = true }
    override fun stop() { record("stop"); running = false }
    /** When set, the next setPaused(true) waits here until it's counted down. */
    @Volatile var pauseGate: java.util.concurrent.CountDownLatch? = null
    /** Counted down when a call has reached [pauseGate]. */
    val atPauseGate = java.util.concurrent.CountDownLatch(1)
    override fun setPaused(paused: Boolean) {
        val gate = pauseGate
        if (paused && gate != null) {
            pauseGate = null
            atPauseGate.countDown()
            gate.await()
        }
        synchronized(calls) { record("paused=$paused") }
        this.paused = paused
    }
    override fun reset() = record("reset")
    override fun lastError(): String = errorText

    var speedPercent: Int? = null
    override fun setSpeedPercent(percent: Int): Int = percent.also { record("speed"); speedPercent = it }
    override fun speedLimits(model: MachineModel): IntRange = 50..390
    override fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize = FrameSize.APPLE_II
    override fun setVolume(percent: Int): Int = percent.also { record("speaker") }
    override fun setAudioMuted(muted: Boolean) = record("muted")
    open fun setVideoMode(index: Int): Int = 0.also { record("video") }
    open fun setMockingboardVolume(percent: Int): Int = percent.also { record("mockingboard") }
    open fun showBorder(on: Boolean) = Unit

    /** Slot 4 in the IIgs battery RAM: 1 Mockingboard, 0 mouse port, -1 no IIgs to ask. */
    var mockingboard = -1

    /** What loadState / saveState return. */
    var loadStateResult: SaveStateResult = SaveStateResult.Done
    var saveStateResult: SaveStateResult = SaveStateResult.Done
    override fun loadState(path: String): SaveStateResult = loadStateResult.also { record("loadState") }
    override fun saveState(path: String): SaveStateResult = saveStateResult.also { record("saveState") }
    /** What the write protect capability returns. */
    var writeProtectResult: WriteProtectResult = WriteProtectResult.Set

    /** What insert returns (0 = in). */
    var insertResult = 0
    override fun insert(slot: SlotId, path: String): Int =
        insertResult.also { record(if (slot == AppleSlots.HD.id) "insert hd" else "insert ${slot.number}") }
    override fun eject(slot: SlotId): Int =
        0.also { record(if (slot == AppleSlots.HD.id) "eject hd" else "eject ${slot.number}") }
    override fun flushMedia(): Int = 0.also { record("flush") }

    override fun copyFrame(bitmap: Bitmap, force: Boolean): FrameCopy = FrameCopy.NONE
    /** What the screen shows: a native screen grab ([width, height, pixels…]) and the text on it. */
    var frame: IntArray? = null
    var textScreen: TextGrid? = null
    override fun snapshotFrame(): IntArray? = frame

    // Input: nothing recorded but CAPS LOCK (see FakeInputEngine).
    open fun keyDown(pressToken: Long, code: Int) = Unit
    open fun keyUp(pressToken: Long) = Unit
    open fun releaseAllKeys() = Unit
    open fun setCapsLock(on: Boolean) = record("caps=$on")
    open fun setFireButtons(mask: Int) = Unit
    open fun setMachineButtons(mask: Int) = Unit
    open fun setAxes(x: Float, y: Float) = Unit
    override fun releaseAllInput() = Unit

    /** What START A PROGRAM's outcome() answers, one per call; Waiting once they're used up. */
    val programStartOutcomes = ArrayDeque<ProgramStartOutcome>()
    var programStartPolls = 0

    // Clipboard paste: [pasteRemaining] is what the paste capability's remaining() returns.
    var pasteAccepted = true
    var pasteRemaining = -1
    var pasteCancelled = false

    override val capabilities = Capabilities(
        keyboard = object : KeyboardPort {
            override fun keyDown(pressToken: Long, code: Int) = this@FakeEngine.keyDown(pressToken, code)
            override fun keyUp(pressToken: Long) = this@FakeEngine.keyUp(pressToken)
            override fun releaseAll() = releaseAllKeys()
            override fun setCapsLock(on: Boolean) = this@FakeEngine.setCapsLock(on)
        },
        machineButtons = MachineButtons(::setMachineButtons),
        analogueJoystick = object : AnalogueJoystick {
            override fun setAxes(x: Float, y: Float) = this@FakeEngine.setAxes(x, y)
            override fun setButtons(mask: Int) = setFireButtons(mask)
        },
        paste = object : PastePort {
            override fun start(keys: ByteArray): Int = if (pasteAccepted) keys.size else -1
            override fun cancel() { pasteCancelled = true }
            override fun remaining(): Int = pasteRemaining
        },
        textScreen = TextScreenPort { textScreen },
        mediaActivity = MediaActivity { null },
        writeProtect = WriteProtect { slot, on -> writeProtectResult.also { record("protect ${slot.number} $on") } },
        border = BorderPort(::showBorder),
        videoModes = VideoModePort(::setVideoMode),
        soundCard = SoundCardPort(::setMockingboardVolume),
        soundCardSwitch = object : SoundCardSwitch {
            override fun isOn(): Boolean? = when (mockingboard) {
                1 -> true
                0 -> false
                else -> null
            }
            override fun set(on: Boolean): Int {
                if (mockingboard < 0) return -1
                mockingboard = if (on) 1 else 0
                record("set mockingboard $on")
                return 0
            }
        },
        programStart = if (startsPrograms) ProgramStartPort {
            programStartPolls++
            programStartOutcomes.removeFirstOrNull() ?: ProgramStartOutcome.Waiting
        } else null,
        resetStartsMedia = resetStartsMedia
    )
}
