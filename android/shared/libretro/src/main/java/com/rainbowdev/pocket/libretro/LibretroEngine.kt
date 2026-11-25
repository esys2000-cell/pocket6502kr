package com.rainbowdev.pocket.libretro

import android.graphics.Bitmap
import com.rainbowdev.pocket.core.BorderPort
import com.rainbowdev.pocket.core.Capabilities
import com.rainbowdev.pocket.core.ControlPortWiring
import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.DialPort
import com.rainbowdev.pocket.core.DigitalJoysticks
import com.rainbowdev.pocket.core.DriveActivity
import com.rainbowdev.pocket.core.DriveStatus
import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.EngineStartResult
import com.rainbowdev.pocket.core.FastLoadingPort
import com.rainbowdev.pocket.core.SettingResult
import com.rainbowdev.pocket.core.FrameCopy
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.KeyboardNowPort
import com.rainbowdev.pocket.core.KeyboardPort
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MediaActivity
import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.core.MousePort
import com.rainbowdev.pocket.core.PastePort
import com.rainbowdev.pocket.core.ProgramStartOutcome
import com.rainbowdev.pocket.core.ProgramStartPort
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.ScreenGrab
import com.rainbowdev.pocket.core.SlotActivity
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.TapeDeck
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeKeyResult
import com.rainbowdev.pocket.core.TextGrid
import com.rainbowdev.pocket.core.TextScreenPort
import com.rainbowdev.pocket.core.VideoModePort
import com.rainbowdev.pocket.core.WriteProtect
import com.rainbowdev.pocket.core.WriteProtectResult
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * The [Engine] for every libretro machine (SHARED_MODULES_DESIGN.md 9.10).
 * Its core runs in an engine process of its own, a fresh one each game, so
 * nothing the core does can take the app with it. What's the machine's comes
 * from [machine], the process from [processes].
 *
 * When the process dies by itself, the picture stays as it was and every
 * call after it fails, [lastError] saying the machine stopped.
 */
class LibretroEngine(
    private val machine: LibretroMachine,
    private val processes: EngineProcesses,
    /** The engine's own folder for the files a game starts with, emptied at each start. */
    private val gameFolder: File,
    /** Where the core writes what it saves; kept from game to game. */
    private val saveFolder: File
) : Engine {
    /** The game's process while one runs; read from any thread. */
    @Volatile private var process: EngineProcess? = null
    @Volatile private var game: LibretroGame? = null
    /** The start's keyboard, and what it was when last read (kept while the core doesn't show it). */
    @Volatile private var keyboard: CoreKeyboard? = null
    @Volatile private var keyboardNow: KeyboardNow? = null
    @Volatile private var model: MachineModel? = null
    /** How the joystick ports are wired now: the start's, then each change's. */
    @Volatile private var wiring: CorePorts = machine.ports(null)
    /** Where the dial was last turned, kept from game to game and from pad to pad. */
    @Volatile private var dialTurn = DialPort.MIDDLE
    /** VIEW → BORDER: when false, frames are read without the machine's border. */
    @Volatile private var showBorder = true
    /** The media the core holds, by slot: their lights and WRITE PROTECT, and what an eject takes out of it. */
    @Volatile private var inSlots: Map<SlotId, InSlot> = emptyMap()
    @Volatile private var error = ""
    /** The keys down, by their press token. */
    private val heldKeys = ConcurrentHashMap<Long, Int>()

    override fun start(start: EngineStart): EngineStartResult {
        stop()
        error = ""
        gameFolder.deleteRecursively()
        gameFolder.mkdirs()
        val asked = start.protectedSlots.map { it.id }.toSet()
        val held: Map<SlotId, InSlot>
        val media = try {
            held = start.media.mapValues { (slot, path) ->
                val file = machine.coreFile(slot, path, gameFolder)
                InSlot(file, writeProtected = file.staysProtected != null || (slot in asked && slot in machine.writeProtectable))
            }
            held.mapValues { (slot, inSlot) -> given(slot, inSlot) }
        } catch (e: IOException) {
            return notStarted(e.message ?: CANT_OPEN)
        }
        start.settings.controlPorts?.let { requireModels(it, start.model) }
        val ports = machine.ports(start.settings.controlPorts)
        val plan = when (val plan = machine.game(start.copy(media = media), gameFolder)) {
            is GamePlan.CantStart -> return EngineStartResult.NotStarted(plan.problem)
            is GamePlan.Ready -> plan
        }
        val ready = plan.game.wiredBy(ports).loadingFast(start.settings.fastLoading).bordered(start.settings.showBorder)
        val opened = when (val result = processes.open()) {
            is OpenResult.Opened -> result.process
            OpenResult.LastStillClosing -> return notStarted(LAST_STILL_CLOSING)
            OpenResult.CouldntStart -> return notStarted(NO_PROCESS)
        }
        saveFolder.mkdirs()
        when (val loaded = opened.loadReady(GameLoad(machine.coreLibrary, ready, saveFolder.path, plan.keyboard.typing, loadingLights()))) {
            ReadyResult.Ready -> Unit
            is ReadyResult.NotLoaded -> {
                opened.close()
                return notStarted(wordsFor(loaded.result))
            }
            is ReadyResult.Refused -> {
                opened.close()
                return notStarted(loaded.reason)
            }
            ReadyResult.Gone -> return notStarted(STOPPED)
        }
        process = opened
        game = ready
        keyboard = plan.keyboard
        keyboardNow = null
        wiring = ports
        ports.dialPad?.let { turnDial(opened, it) }
        model = start.model
        showBorder = start.settings.showBorder
        val swap = ready.swap
        inSlots = held.filter { (slot, inSlot) -> swap == null || slot != swap.slot || swap.takes(inSlot.file.path) }
        return EngineStartResult.Started
    }

    override fun run() {
        process?.run()
    }

    override fun stop() {
        val closing = process ?: return
        process = null
        game = null
        keyboard = null
        keyboardNow = null
        inSlots = emptyMap()
        heldKeys.clear()
        closing.close()
    }

    override fun setPaused(paused: Boolean) {
        process?.setPaused(paused)
    }

    override fun reset() {
        process?.reset()
    }

    override fun setSpeedPercent(percent: Int): Int {
        val running = live() ?: return NOT_RUNNING
        val limits = machine.speedLimits(model ?: return NOT_RUNNING)
        val set = percent.coerceIn(limits)
        running.setSpeedPercent(set)
        return set
    }

    override fun speedLimits(model: MachineModel): IntRange = machine.speedLimits(model)

    override fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize = when (val border = machine.border) {
        is CoreCropsBorder -> if (showBorder) machine.frameSize(model) else border.hiddenScreen(model)
        is ScreenBorder, null -> cropFor(model, showBorder).of(machine.frameSize(model))
    }

    override fun pixelAspect(model: MachineModel): Float = machine.pixelAspect(model)

    override fun copyFrame(bitmap: Bitmap, force: Boolean): FrameCopy =
        process?.copyFrame(bitmap, crop(), force) ?: FrameCopy.NONE

    override fun snapshotFrame(): ScreenGrab? {
        val running = model ?: return null
        return process?.snapshotFrame(cropFor(running, showBorder))?.let { ScreenGrab(it, machine.pixelAspect(running)) }
    }

    /** What the frames lose now: the border, when it's hidden. */
    private fun crop(): FrameCrop = model?.let { cropFor(it, showBorder) } ?: FrameCrop.NONE

    /** What the host crops off: a border it hides itself ([ScreenBorder]); nothing when the core crops ([CoreCropsBorder]). */
    private fun cropFor(model: MachineModel, showBorder: Boolean): FrameCrop =
        (machine.border as? ScreenBorder)?.takeUnless { showBorder }?.crop(model) ?: FrameCrop.NONE

    override fun setAudioMuted(muted: Boolean) {
        process?.setMuted(muted)
    }

    override fun setVolume(percent: Int): Int {
        val running = live() ?: return NOT_RUNNING
        val set = percent.coerceIn(0, 100)
        running.setVolume(set)
        return set
    }

    /**
     * The core swaps it in if it can (a disk into its tray, a recording into
     * its tape deck); otherwise it waits for the next start, if one will take it.
     */
    override fun insert(slot: SlotId, path: String): Int {
        // What waits for the next start needs no machine now: the last one may be closing.
        val running = live() ?: return if (waitsForStart(slot)) 0 else NOT_RUNNING
        machine.tapeDeck?.takeIf { it.slot == slot }?.let { deck -> intoDeck(running, deck, path)?.let { return it } }
        val swap = game?.swap
        if (swap == null || slot != swap.slot) {
            return if (waitsForStart(slot)) 0 else refuse(SLOT_ONLY_AT_START)
        }
        val file = try {
            machine.coreFile(slot, path, gameFolder)
        } catch (e: IOException) {
            return refuse(e.message ?: CANT_OPEN)
        }
        if (!swap.takes(file.path)) return if (waitsForStart(slot)) 0 else refuse(SLOT_ONLY_AT_START)
        // A disk put in is unprotected (the drives' rule), unless it can't be.
        val inSlot = InSlot(file, writeProtected = file.staysProtected != null)
        val result = running.insert(inSlot.file.path)
        if (result == MediaResult.Done) inSlots += slot to inSlot
        return codeFor(result)
    }

    /**
     * A recording into the core's [deck] during play, as a cassette goes in:
     * the machine runs on. Null when it isn't one the deck takes, so it waits
     * for the next start as before.
     */
    private fun intoDeck(running: EngineProcess, deck: CoreTapeDeck, path: String): Int? {
        val file = try {
            machine.coreFile(deck.slot, path, gameFolder)
        } catch (e: IOException) {
            return refuse(e.message ?: CANT_OPEN)
        }
        if (!deck.takes(file.path)) return null
        val result = running.insertTape(file.path)
        if (result == MediaResult.Done) inSlots += deck.slot to InSlot(file, writeProtected = false)
        return codeFor(result)
    }

    /** As [insert]: the core takes it out if it can, and has it (a tape comes out of its deck). */
    override fun eject(slot: SlotId): Int {
        val running = live() ?: return NOT_RUNNING
        if (slot !in inSlots) return 0
        if (slot == machine.tapeDeck?.slot) {
            val result = running.ejectTape()
            if (result == MediaResult.Done) inSlots -= slot
            return codeFor(result)
        }
        if (slot != game?.swap?.slot) return if (waitsForStart(slot)) 0 else refuse(SLOT_ONLY_AT_START)
        val result = running.eject()
        if (result == MediaResult.Done) inSlots -= slot
        return codeFor(result)
    }

    /**
     * Takes [slot]'s media out of the core and puts it back in, a read-only
     * copy of it or its own file, as a real disk comes out of its drive to
     * have its notch covered: the core reads its protection afresh as it goes in.
     * Taken out first, so the copy has everything the core wrote.
     */
    private fun setWriteProtect(slot: SlotId, on: Boolean): WriteProtectResult {
        val running = live() ?: return WriteProtectResult.Failed(NOT_RUNNING)
        val held = inSlots[slot] ?: return WriteProtectResult.Failed(refuse(NOTHING_IN_SLOT))
        held.file.staysProtected?.let { reason -> return if (on) WriteProtectResult.Set else WriteProtectResult.StaysOn(reason) }
        if (held.writeProtected == on) return WriteProtectResult.Set
        if (slot !in machine.writeProtectable) return WriteProtectResult.Failed(refuse(CANT_PROTECT))
        if (slot != game?.swap?.slot) return WriteProtectResult.Failed(refuse(SLOT_ONLY_AT_START))
        when (val out = running.eject()) {
            MediaResult.Done -> inSlots -= slot
            else -> return WriteProtectResult.Failed(codeFor(out))
        }
        val now = InSlot(held.file, on)
        val path = try {
            given(slot, now)
        } catch (e: IOException) {
            // Back in as it was: the user's disk isn't left out of the drive.
            if (running.insert(given(slot, held)) == MediaResult.Done) inSlots += slot to held
            return WriteProtectResult.Failed(refuse(e.message ?: CANT_PROTECT))
        }
        val result = running.insert(path)
        if (result != MediaResult.Done) return WriteProtectResult.Failed(codeFor(result))
        inSlots += slot to now
        return WriteProtectResult.Set
    }

    /** The file the core is given for [inSlot] in [slot]: its own, or a read-only copy of it when it's write-protected. */
    private fun given(slot: SlotId, inSlot: InSlot): String {
        if (!inSlot.writeProtected || inSlot.file.staysProtected != null) return inSlot.file.path
        val copy = File(gameFolder, "$PROTECTED_FOLDER/${slot.number}/${File(inSlot.file.path).name}")
        File(inSlot.file.path).copyTo(copy, overwrite = true)
        if (!copy.setReadOnly()) throw IOException(CANT_PROTECT)
        return copy.path
    }

    /**
     * What's put in [slot] during play, or taken out, takes effect at the
     * next start, and there will be one: RESET starts a new machine, or the
     * slot's media only ever changes then ([com.rainbowdev.pocket.core.MediaSlot.onlyAtStart]).
     */
    private fun waitsForStart(slot: SlotId): Boolean =
        !machine.resetStartsMedia || model?.slots?.firstOrNull { it.id == slot }?.onlyAtStart == true

    /** A core writes its media itself, as it changes them and at close; nothing is pending here. */
    override fun flushMedia(): Int = 0

    override fun saveState(path: String): SaveStateResult {
        val running = live() ?: return SaveStateResult.NotRunning
        return running.saveState(path).also { noteGone(running) }
    }

    override fun loadState(path: String): SaveStateResult {
        val running = live() ?: return SaveStateResult.NotRunning
        return running.loadState(path).also { noteGone(running) }
    }

    override fun lastError(): String = error

    override fun releaseAllInput() {
        val running = process ?: return
        releaseKeys(running)
        releaseButtons(running)
    }

    override val capabilities = Capabilities(
        keyboard = object : KeyboardPort {
            override fun keyDown(pressToken: Long, code: Int) {
                val running = process ?: return
                heldKeys[pressToken] = code
                running.key(code, true)
            }

            override fun keyUp(pressToken: Long) {
                val code = heldKeys.remove(pressToken) ?: return
                process?.key(code, false)
            }

            override fun releaseAll() {
                releaseKeys(process ?: return)
            }

            /** The machine keeps its own lock keys: a libretro core has no CAPS LOCK of the app's to follow. */
            override fun setCapsLock(on: Boolean) = Unit
        },
        digitalJoysticks = object : DigitalJoysticks {
            override val ports = wiring.joystickPads.size
            override fun set(port: Int, held: JoystickState) {
                val pad = wiring.joystickPads.getOrNull(port) ?: return
                process?.joypad(pad, retroPad(held))
            }
        },
        mouse = object : MousePort {
            /** The device in's: none with nothing in, so a mouse is captured only then. */
            override val buttons: Int get() = wiring.mouseButtons
            override fun move(dx: Int, dy: Int, held: MouseButtons) {
                process?.mouse(dx, dy, hostMouseButtons(held))
            }
            /** The core takes moves, not places: there's no pointer to start from. */
            override fun sync() = Unit
        }.takeIf { machine.wiresControlPorts },
        /** The dial's pad's left stick across, its Y left in the middle; its fire the pad's fire as a stick's. */
        dial = DialPort { turn, firing ->
            require(turn in 0f..1f) { "the dial turns from 0 to 1, not to $turn" }
            dialTurn = turn
            val pad = wiring.dialPad ?: return@DialPort
            val running = process ?: return@DialPort
            turnDial(running, pad)
            running.joypad(pad, retroPad(if (firing) JoystickState.FIRE else JoystickState.NONE))
        }.takeIf { machine.wiresControlPorts },
        controlPortWiring = ControlPortWiring(::wire).takeIf { machine.wiresControlPorts },
        mediaActivity = MediaActivity { process?.let(::activity) }
            .takeIf { machine.lights.isNotEmpty() || machine.writeProtectable.isNotEmpty() },
        writeProtect = WriteProtect(::setWriteProtect).takeIf { machine.writeProtectable.isNotEmpty() },
        tapeDeck = machine.tapeDeck?.let { DeckPort(it.slot) },
        border = when (val border = machine.border) {
            is ScreenBorder -> BorderPort { show -> showBorder = show; SettingResult.Set }
            is CoreCropsBorder -> BorderPort { show ->
                val running = live() ?: return@BorderPort SettingResult.Failed(NOT_RUNNING)
                if (!running.setPictureOptions(border.options(show))) return@BorderPort SettingResult.Failed(refuse(CANT_HIDE_BORDER))
                showBorder = show
                SettingResult.Set
            }
            null -> null
        },
        videoModes = machine.videoModes?.let { modes -> VideoModePort { index -> showVideoMode(modes, index) } },
        textScreen = machine.textScreen?.let { screen -> TextScreenPort { readText(screen) } },
        keyboardNow = KeyboardNowPort(::readKeyboard),
        paste = object : PastePort {
            override fun start(keys: ByteArray): Int = process?.type(keys) ?: NOT_RUNNING
            override fun cancel() {
                process?.cancelTyping()
            }
            override fun remaining(): Int = process?.typingRemaining() ?: -1
        },
        programStart = ProgramStartPort { ProgramStartOutcome.Ended(PROGRAM_STARTED_BY_CORE) },
        fastLoading = when (val fast = machine.fastLoading) {
            is CoreFastLoading.FlatOutWhileLit -> FastLoadingPort { on ->
                live()?.let { it.setFastLoading(on); SettingResult.Set } ?: SettingResult.Failed(NOT_RUNNING)
            }
            is CoreFastLoading.ByOptions -> FastLoadingPort { on ->
                val running = live() ?: return@FastLoadingPort SettingResult.Failed(NOT_RUNNING)
                if (running.setOptions(fast.options(on))) SettingResult.Set else SettingResult.Failed(refuse(CANT_LOAD_FAST))
            }
            null -> null
        },
        resetStartsMedia = machine.resetStartsMedia
    )

    /** The lights the host runs flat out for ([CoreFastLoading.FlatOutWhileLit]); none for a core that loads fast itself. */
    private fun loadingLights(): Set<Int> = (machine.fastLoading as? CoreFastLoading.FlatOutWhileLit)?.lights.orEmpty()

    /** [this] game with FAST LOADING's options as [on] says, for a core whose own media load fast ([CoreFastLoading.ByOptions]). */
    private fun LibretroGame.loadingFast(on: Boolean): LibretroGame {
        val fast = machine.fastLoading as? CoreFastLoading.ByOptions ?: return this
        val both = options.keys intersect fast.on.keys
        require(both.isEmpty()) { "the game sets FAST LOADING's options $both: they're LibretroMachine.fastLoading's alone" }
        return copy(options = options + fast.options(on))
    }

    /** [this] game with VIEW → BORDER's options as [show] says, for a core that crops its border itself ([CoreCropsBorder]). */
    private fun LibretroGame.bordered(show: Boolean): LibretroGame {
        val border = machine.border as? CoreCropsBorder ?: return this
        val both = options.keys intersect border.shown.keys
        require(both.isEmpty()) { "the game sets VIEW → BORDER's options $both: they're LibretroMachine.border's alone" }
        return copy(options = options + border.options(show))
    }

    /** [this] game with the options that wire its ports, which are [ports]' alone. */
    private fun LibretroGame.wiredBy(ports: CorePorts): LibretroGame {
        val both = options.keys intersect ports.options.keys
        require(both.isEmpty()) { "the game sets the ports' options $both: they're LibretroMachine.ports' alone" }
        return copy(options = options + ports.options)
    }

    private fun requireModels(ports: ControlPorts, model: MachineModel?) =
        require(ports.hardware === model?.controlPorts) { "$ports aren't ${model?.label}'s control ports" }

    /**
     * SYS → CONTROL PORTS: the ports wired with [ports] in. The sticks and
     * the dial are let go first, as their pads change; a dial's pad that
     * changes is centred, or the core would read its stick on as a mouse's,
     * and its new pad is turned where the dial was.
     */
    private fun wire(ports: ControlPorts): Boolean {
        val running = live() ?: return false
        requireModels(ports, model)
        val now = machine.ports(ports)
        require(now.options.keys == wiring.options.keys && now.joystickPads.size == wiring.joystickPads.size) {
            "each of the machine's wirings sets the same options, for the same ports"
        }
        releaseButtons(running)
        val was = wiring.dialPad
        was?.takeIf { it != now.dialPad }?.let { running.analog(it, LEFT_STICK, 0, 0) }
        if (!running.setOptions(now.options)) {
            refuse(CANT_PLUG)
            return false
        }
        wiring = now
        now.dialPad?.takeIf { it != was }?.let { turnDial(running, it) }
        return true
    }

    /** The core's tape deck, playing [slot]'s tapes; a core that never handed it over refuses its keys and shows none. */
    private inner class DeckPort(override val slot: SlotId) : TapeDeck {
        override fun press(key: TapeKey): TapeKeyResult {
            val running = live() ?: return TapeKeyResult.Refused(error)
            return when (val pressed = running.pressTapeKey(key)) {
                MediaResult.Done -> TapeKeyResult.Pressed
                is MediaResult.Refused -> TapeKeyResult.Refused(pressed.reason).also { error = pressed.reason }
                MediaResult.Gone -> TapeKeyResult.Refused(STOPPED).also { error = STOPPED }
            }
        }

        override fun now(): TapeDeckNow? = process?.takeUnless { it.gone }?.tapeDeck()
    }

    /** VIEW → VIDEO: the running model's mode [index], by the core's options; refused when it isn't one of the model's. */
    private fun showVideoMode(modes: CoreVideoModes, index: Int): Int {
        val running = live() ?: return NOT_RUNNING
        val shown = model ?: return NOT_RUNNING
        val mode = shown.videoModes?.of(index) ?: return refuse("${shown.label} has no video mode $index.")
        return if (running.setPictureOptions(modes.options(shown, mode))) index else refuse(CANT_SHOW_MODE)
    }

    /**
     * Changes core [options] the core draws the picture by (VIEW's BORDER and
     * VIDEO), and shows the change at once, the machine paused under VIEW's
     * menu or not ([EngineProcess.drawWhilePaused]), as a crop the host
     * makes itself does. False when the core lacks one.
     */
    private fun EngineProcess.setPictureOptions(options: Map<String, String>): Boolean {
        if (!setOptions(options)) return false
        drawWhilePaused()
        return true
    }

    /** [pad]'s left stick across where the dial is turned ([dialTurn]), its Y in the middle. */
    private fun turnDial(running: EngineProcess, pad: Int) = running.analog(pad, LEFT_STICK, stickAcross(dialTurn), 0)

    /** [screen]'s text, where the machine's screen is in the picture: inside its border, unless that's hidden. */
    private fun readText(screen: CoreTextScreen): TextGrid? {
        val running = process?.takeUnless { it.gone } ?: return null
        val shown = model ?: return null
        val area = (machine.border as? ScreenBorder)?.takeIf { showBorder }?.crop(shown)?.areaIn(machine.frameSize(shown)) ?: ScreenArea.WHOLE
        return screen.read(running::readMemory, area)
    }

    /** The start's keyboard now; as last read while the core doesn't show it. */
    private fun readKeyboard(): KeyboardNow? {
        val running = process?.takeUnless { it.gone } ?: return null
        val started = keyboard ?: return null
        started.now(running::readMemory)?.let { keyboardNow = it }
        return keyboardNow
    }

    /**
     * Each slot with media in: its light as [running]'s lights have it, and
     * its WRITE PROTECT; and where a drive's head is, for a core that says
     * ([LibretroMachine.heads]): the lit one's, else the first's with a disk,
     * as a head stays where it last read.
     */
    private fun activity(running: EngineProcess): DriveActivity {
        val on = running.lights()
        val slots = inSlots.mapValues { (slot, inSlot) ->
            val lit = machine.lights.any { (led, lit) -> slot in lit && on and (1 shl led) != 0 }
            SlotActivity(if (lit) DriveStatus.READING else DriveStatus.OFF, inSlot.writeProtected)
        }
        val heads = machine.heads.mapNotNull { (drive, slot) -> running.head(drive)?.let { slot to it } }
        val (active, head) = heads.firstOrNull { (slot, _) -> slots[slot]?.status == DriveStatus.READING } ?: heads.firstOrNull()
            ?: return DriveActivity(slots = slots)
        return DriveActivity(slots = slots, active = active, track = head.track, side = head.side)
    }

    /** The sticks' and the dial's pads, with nothing held. */
    private fun releaseButtons(running: EngineProcess) {
        (wiring.joystickPads.filterNotNull() + listOfNotNull(wiring.dialPad)).forEach { running.joypad(it, 0) }
    }

    private fun releaseKeys(running: EngineProcess) {
        heldKeys.keys.toList().forEach { token -> heldKeys.remove(token)?.let { running.key(it, false) } }
    }

    /** The process, if it's running and hasn't died; otherwise null, with [error] saying why. */
    private fun live(): EngineProcess? {
        val running = process
        if (running == null) {
            error = NOTHING_RUNNING
            return null
        }
        if (running.gone) {
            error = STOPPED
            return null
        }
        return running
    }

    private fun noteGone(running: EngineProcess) {
        if (running.gone) error = STOPPED
    }

    private fun codeFor(result: MediaResult): Int = when (result) {
        MediaResult.Done -> 0
        is MediaResult.Refused -> refuse(result.reason)
        MediaResult.Gone -> refuse(STOPPED)
    }

    private fun refuse(reason: String): Int {
        error = reason
        return REFUSED
    }

    private fun notStarted(reason: String): EngineStartResult {
        error = reason
        return EngineStartResult.NotStarted(StartProblem.Failed(reason))
    }

    private fun wordsFor(result: LoadResult.NotLoaded): String = when (result.problem) {
        LoadProblem.NO_CORE -> "The machine's core isn't in the app"
        LoadProblem.NOT_A_CORE -> "The machine's core isn't one this app can run"
        LoadProblem.UNREADABLE -> "The game's file couldn't be read"
        LoadProblem.REFUSED -> "The machine wouldn't take the game"
        LoadProblem.NO_FRAME_MEMORY -> "The game's picture couldn't be shared with the app"
    } + if (result.detail.isEmpty()) "." else ": ${result.detail}"

    internal companion object {
        const val NOT_RUNNING = -1
        const val REFUSED = -2
        const val STOPPED = "The machine stopped."
        const val NOTHING_RUNNING = "No machine is running."
        const val CANT_LOAD_FAST = "The machine wouldn't change how fast it loads."
        const val CANT_HIDE_BORDER = "The machine wouldn't change its border."
        const val LAST_STILL_CLOSING = "The last machine is still closing. Try again in a moment."
        const val NO_PROCESS = "The machine's process didn't start."
        const val SLOT_ONLY_AT_START = "What's in this drive can only be changed when the machine starts."
        const val CANT_OPEN = "The machine couldn't open the file."
        const val CANT_PROTECT = "The disk couldn't be write-protected."
        const val NOTHING_IN_SLOT = "There's nothing in that drive."
        const val CANT_PLUG = "The machine wouldn't take the device."
        const val CANT_SHOW_MODE = "The machine wouldn't change its colours."
        /** In the game folder: the read-only copies write-protected media are given as, a folder for each slot. */
        const val PROTECTED_FOLDER = "protected"

        /**
         * START A PROGRAM's outcome: the machine puts the program in the game
         * it writes ([LibretroMachine.game]), and the core starts it, saying nothing back.
         */
        const val PROGRAM_STARTED_BY_CORE = "given to the core with the game"

        /** [held] as RetroPad buttons: the directions, and fire as B. */
        fun retroPad(held: JoystickState): Int {
            var buttons = 0
            if (held.isHeld(JoystickState.FIRE)) buttons = buttons or (1 shl JOYPAD_B)
            if (held.isHeld(JoystickState.UP)) buttons = buttons or (1 shl JOYPAD_UP)
            if (held.isHeld(JoystickState.DOWN)) buttons = buttons or (1 shl JOYPAD_DOWN)
            if (held.isHeld(JoystickState.LEFT)) buttons = buttons or (1 shl JOYPAD_LEFT)
            if (held.isHeld(JoystickState.RIGHT)) buttons = buttons or (1 shl JOYPAD_RIGHT)
            return buttons
        }

        /** [turn] (0 to 1) as a stick's place across, -32768 to 32767. */
        fun stickAcross(turn: Float): Int = STICK_LOWEST + (turn * STICK_SPAN).roundToInt()

        /** [held] as lr_host.h's LR_MOUSE_ bits: the left button, the right and the middle. */
        fun hostMouseButtons(held: MouseButtons): Int {
            var buttons = 0
            if (held.isHeld(0)) buttons = buttons or MOUSE_LEFT
            if (held.isHeld(1)) buttons = buttons or MOUSE_RIGHT
            if (held.isHeld(2)) buttons = buttons or MOUSE_MIDDLE
            return buttons
        }

        // lr_host.h's LR_MOUSE_*.
        private const val MOUSE_LEFT = 1
        private const val MOUSE_RIGHT = 2
        private const val MOUSE_MIDDLE = 4

        // RETRO_DEVICE_INDEX_ANALOG_LEFT (libretro.h), and a stick's lowest place and its span to the highest.
        private const val LEFT_STICK = 0
        private const val STICK_LOWEST = -32768
        private const val STICK_SPAN = 65535

        // RETRO_DEVICE_ID_JOYPAD_* (libretro.h).
        private const val JOYPAD_B = 0
        private const val JOYPAD_UP = 4
        private const val JOYPAD_DOWN = 5
        private const val JOYPAD_LEFT = 6
        private const val JOYPAD_RIGHT = 7
    }
}

/** Media the core holds in a slot: the [file] it was given for it, and whether that's write-protected. */
private data class InSlot(val file: CoreFile, val writeProtected: Boolean)
