package com.rainbowdev.pocket.core

import android.graphics.Bitmap

/**
 * A pretend engine for MachineController tests: records the lifecycle calls
 * made and on which thread, and can be told to fail a start. Its capabilities
 * call the open functions below, so a test can change one by overriding it.
 * [resetStartsMedia]: false for one like KEGS ([Capabilities.resetStartsMedia]).
 * [startsPrograms]: false for one with no START A PROGRAM, like KEGS.
 * [hasAnalogueJoystick]: false for one whose stick is digital only, like the C64's.
 * [hasDial]: true for one whose paddles are a device of their own ([Capabilities.dial]), like the C64's.
 */
open class FakeEngine(
    resetStartsMedia: Boolean = true,
    startsPrograms: Boolean = true,
    hasAnalogueJoystick: Boolean = true,
    hasDial: Boolean = false
) : Engine {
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

    /** What the last machine was started with. */
    var lastStart: EngineStart? = null
    override fun start(start: EngineStart): EngineStartResult {
        record("init")
        lastStart = start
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
    /** Set to play a process that ended by itself. */
    override var stoppedByItself = false

    var speedPercent: Int? = null
    override fun setSpeedPercent(percent: Int): Int = percent.also { record("speed"); speedPercent = it }
    override fun speedLimits(model: MachineModel): IntRange = 50..390
    override fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize = FrameSize(560, 384)
    /** What [pixelAspect] answers, and [snapshotFrame]'s grabs have. */
    var pixelShape = 1f
    override fun pixelAspect(model: MachineModel): Float = pixelShape
    /** What [frameLines] answers. */
    var lines = FrameLines.PLAIN
    override fun frameLines(model: MachineModel): FrameLines = lines
    override fun setVolume(percent: Int): Int = percent.also { record("speaker") }
    override fun setAudioMuted(muted: Boolean) = record("muted")
    open fun setVideoMode(index: Int): Int = 0.also { record("video") }
    open fun setSoundCardVolume(percent: Int): Int = percent.also { record("soundCard") }
    open fun showBorder(on: Boolean): SettingResult = SettingResult.Set
    open fun setFastLoading(on: Boolean): SettingResult = SettingResult.Set
    open fun setDial(turn: Float, firing: Boolean) = Unit

    /** What [wire] answers: false for a machine that refuses what's in its ports. */
    var wireTaken = true
    open fun wire(ports: ControlPorts): Boolean {
        record("wire ${ports.stored}")
        return wireTaken
    }

    /** The switched sound card, as the machine's settings keep it: 1 in, 0 out, -1 no switch to ask. */
    var soundCardIn = -1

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
        insertResult.also { record(if (ownDrive(slot) == OrbSlots.HD.id) "insert hd" else "insert ${slot.number}") }
    override fun eject(slot: SlotId): Int =
        0.also { record(if (ownDrive(slot) == OrbSlots.HD.id) "eject hd" else "eject ${slot.number}") }

    /** [slot], one of the started model's drives: a real engine has no other (AppleWin throws, as this does). */
    private fun ownDrive(slot: SlotId): SlotId = slot.also {
        val model = lastStart?.model
        require(model == null || model.slots.any { it.id == slot }) { "${model?.label} has no drive for slot ${slot.number}" }
    }
    override fun flushMedia(): Int = 0.also { record("flush") }

    override fun copyFrame(bitmap: Bitmap, force: Boolean): FrameCopy = FrameCopy.NONE
    /** What the screen shows: a native screen grab ([width, height, pixels…]) and the text on it. */
    var frame: IntArray? = null
    var textScreen: TextGrid? = null
    override fun snapshotFrame(): ScreenGrab? = frame?.let { ScreenGrab(it, pixelShape) }

    // Input: nothing recorded but CAPS LOCK (see FakeInputEngine).
    open fun keyDown(pressToken: Long, code: Int) = Unit
    open fun keyUp(pressToken: Long) = Unit
    open fun releaseAllKeys() = Unit
    open fun setCapsLock(on: Boolean) = record("caps=$on")
    open fun setFireButtons(mask: Int) = Unit
    open fun setMachineButtons(mask: Int) = Unit
    open fun setAxes(x: Float, y: Float) = Unit
    open fun setJoystick(port: Int, held: JoystickState) = Unit
    override fun releaseAllInput() = Unit

    /** What START A PROGRAM's outcome() answers, one per call; Waiting once they're used up. */
    val programStartOutcomes = ArrayDeque<ProgramStartOutcome>()
    var programStartPolls = 0

    // Clipboard paste: [pasteRemaining] is what the paste capability's remaining() returns.
    var pasteAccepted = true
    /** The tape deck's ([OrbSlots.TAPE]'s): what [TapeDeck.now] answers, and [TapeDeck.press]'s result. */
    @Volatile var deck: TapeDeckNow? = null
    var tapeKeyResult: TapeKeyResult = TapeKeyResult.Pressed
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
        dial = if (!hasDial) null else DialPort(::setDial),
        analogueJoystick = if (!hasAnalogueJoystick) null else object : AnalogueJoystick {
            override fun setAxes(x: Float, y: Float) = this@FakeEngine.setAxes(x, y)
            override fun setButtons(mask: Int) = setFireButtons(mask)
        },
        digitalJoysticks = object : DigitalJoysticks {
            override val ports = 2
            override fun set(port: Int, held: JoystickState) = setJoystick(port, held)
        },
        paste = object : PastePort {
            override fun start(keys: ByteArray): Int = if (pasteAccepted) keys.size else -1
            override fun cancel() { pasteCancelled = true }
            override fun remaining(): Int = pasteRemaining
        },
        textScreen = TextScreenPort { textScreen },
        mediaActivity = MediaActivity { null },
        writeProtect = WriteProtect { slot, on -> writeProtectResult.also { record("protect ${ownDrive(slot).number} $on") } },
        tapeDeck = object : TapeDeck {
            override val slot = OrbSlots.TAPE.id
            override fun press(key: TapeKey): TapeKeyResult = tapeKeyResult.also { record("tape $key") }
            override fun now(): TapeDeckNow? = deck
        },
        border = BorderPort(::showBorder),
        fastLoading = FastLoadingPort(::setFastLoading),
        controlPortWiring = ControlPortWiring(::wire),
        videoModes = VideoModePort(::setVideoMode),
        soundCard = SoundCardPort(::setSoundCardVolume),
        soundCardSwitch = object : SoundCardSwitch {
            override fun isOn(): Boolean? = when (soundCardIn) {
                1 -> true
                0 -> false
                else -> null
            }
            override fun set(on: Boolean): Int {
                if (soundCardIn < 0) return -1
                soundCardIn = if (on) 1 else 0
                record("set soundCard $on")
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
