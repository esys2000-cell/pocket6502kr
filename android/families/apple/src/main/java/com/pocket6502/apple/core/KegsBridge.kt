package com.pocket6502.apple.core

import android.graphics.Bitmap
import com.rainbowdev.pocket.core.AnalogueJoystick
import com.rainbowdev.pocket.core.BorderPort
import com.rainbowdev.pocket.core.SettingResult
import com.rainbowdev.pocket.core.Capabilities
import com.rainbowdev.pocket.core.DriveActivity
import com.rainbowdev.pocket.core.DriveStatus
import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.EngineStartResult
import com.rainbowdev.pocket.core.FrameCopy
import com.rainbowdev.pocket.core.FrameLines
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.KeyboardNowPort
import com.rainbowdev.pocket.core.KeyboardPort
import com.rainbowdev.pocket.core.MachineButtons
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MediaActivity
import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.core.MousePort
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.PastePort
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.ScreenGrab
import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.SlotActivity
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.SoundCardPort
import com.rainbowdev.pocket.core.SoundCardSwitch
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.TextScreenPort
import com.rainbowdev.pocket.core.WriteProtect
import com.rainbowdev.pocket.media.DiskUnpack
import com.pocket6502.apple.input.AppleKeyboardFamily
import java.io.File
import java.io.IOException

/**
 * Where a disk goes in the IIgs: [slot] 5 (3.5" drives), 6 (5.25" drives)
 * or 7 (SmartPort hard disk), [drive] 0-based in that slot.
 */
data class KegsPlace(val slot: Int, val drive: Int)

/**
 * Which IIgs drive each of the app's drives (D1, D2, HD) uses. The slot
 * comes from the image's size (IIGS_DESIGN.md section 7): a 5.25" disk is
 * at most ~400 KB (.dsk/.do/.po 140 KB, .nib, .woz), a 3.5" one up to
 * ~1.7 MB (800 KB images, .2mg, 3.5" .woz), anything bigger is a hard disk.
 * D1 takes the first free drive of its slot, then D2, then HD, so two disks
 * of the same kind go in drives 1 and 2.
 */
object KegsDiskPlacement {
    const val SLOT_35 = 5
    const val SLOT_525 = 6
    const val SLOT_HARD_DISK = 7
    private const val MAX_525_BYTES = 400_000L
    private const val MAX_35_BYTES = 1_700_000L
    private const val HARD_DISK_DRIVES = 2

    fun slotFor(sizeBytes: Long): Int = when {
        sizeBytes <= MAX_525_BYTES -> SLOT_525
        sizeBytes <= MAX_35_BYTES -> SLOT_35
        else -> SLOT_HARD_DISK
    }

    /**
     * Places [slots] (the wanted slot per app drive, null = empty) in order.
     * A drive with no free place left in its slot gets null.
     */
    fun place(slots: List<Int?>): List<KegsPlace?> {
        val used = mutableSetOf<KegsPlace>()
        return slots.map { slot ->
            slot ?: return@map null
            val drives = if (slot == SLOT_HARD_DISK) HARD_DISK_DRIVES else 2
            (0 until drives).map { KegsPlace(slot, it) }.firstOrNull { it !in used }
                ?.also { used += it }
        }
    }
}

/** One IIgs drive's light, from `kegs_machine_drive_light`. */
internal data class KegsDriveLight(val light: DriveStatus, val track: Int, val side: Int?, val selected: Boolean) {
    companion object {
        /** From [KegsNative.nativeDriveLight]'s [light (0 off, 1 reading, 2 writing), track, side (-1: one-sided), selected]; null for none. */
        fun of(raw: IntArray?): KegsDriveLight? =
            raw?.takeIf { it.size >= 4 }?.let {
                KegsDriveLight(light(it[0]), it[1], it[2].takeIf { s -> s >= 0 }, it[3] != 0)
            }

        private fun light(code: Int): DriveStatus = when (code) {
            LIGHT_READING -> DriveStatus.READING
            LIGHT_WRITING -> DriveStatus.WRITING
            else -> DriveStatus.OFF
        }

        private const val LIGHT_READING = 1
        private const val LIGHT_WRITING = 2
    }
}

internal object KegsDriveLights {
    /**
     * [MediaActivity.snapshot] for the IIgs from the app's
     * D1 / D2 (null: no disk there). The active drive is the one the IIgs
     * has selected, lit or not, so the track and side stay where its head
     * is; D1 when it has neither selected.
     */
    fun snapshot(d1: KegsDriveLight?, d2: KegsDriveLight?, d1Protected: Boolean, d2Protected: Boolean): DriveActivity {
        val d2Active = d2?.selected == true && d1?.selected != true
        val head = if (d2Active) d2 else d1
        return DriveActivity(
            slots = mapOf(
                AppleSlots.D1.id to SlotActivity(d1?.light ?: DriveStatus.OFF, d1Protected),
                AppleSlots.D2.id to SlotActivity(d2?.light ?: DriveStatus.OFF, d2Protected)
            ),
            active = if (d2Active) AppleSlots.D2.id else AppleSlots.D1.id,
            track = head?.track,
            side = head?.side
        )
    }
}

/** libkegs.so's functions (cpp/kegs/jni_kegs.c). Loaded on first use, so only once a IIgs starts. */
internal object KegsNative {
    init {
        System.loadLibrary("kegs")
    }

    @JvmStatic external fun nativeInit(
        dataDir: String, romPath: String, paths: Array<String>, slots: IntArray, drives: IntArray
    ): Int
    @JvmStatic external fun nativeRun()
    @JvmStatic external fun nativeStop()
    @JvmStatic external fun nativeSetPaused(paused: Boolean)
    @JvmStatic external fun nativeReset()
    @JvmStatic external fun nativeGetLastError(): String
    @JvmStatic external fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int
    @JvmStatic external fun nativeSnapshotFrame(): IntArray?
    @JvmStatic external fun nativeReadTextScreen(): IntArray?
    @JvmStatic external fun nativeKeyDown(pressToken: Long, appleKey: Int)
    @JvmStatic external fun nativeKeyUp(pressToken: Long)
    @JvmStatic external fun nativeReleaseAllKeys()
    @JvmStatic external fun nativeSetCapsLock(enabled: Boolean)
    @JvmStatic external fun nativeSetShowBorder(show: Boolean)
    @JvmStatic external fun nativePasteText(keys: ByteArray): Int
    @JvmStatic external fun nativeCancelPaste()
    @JvmStatic external fun nativeGetPasteRemaining(): Int
    @JvmStatic external fun nativeSetPaddleButtons(buttonMask: Int)
    @JvmStatic external fun nativeSetAppleKeys(keyMask: Int)
    @JvmStatic external fun nativeSetPaddleAxes(x: Float, y: Float)
    @JvmStatic external fun nativeGetMinSpeedPercent(): Int
    @JvmStatic external fun nativeGetMaxSpeedPercent(): Int
    @JvmStatic external fun nativeSetSpeedPercent(percent: Int): Int
    @JvmStatic external fun nativeSetAudioMuted(muted: Boolean)
    @JvmStatic external fun nativeSetSpeakerVolume(percent: Int): Int
    @JvmStatic external fun nativeSetMockingboardVolume(percent: Int): Int
    @JvmStatic external fun nativeGetMockingboard(): Int
    @JvmStatic external fun nativeSetMockingboard(on: Boolean): Int
    @JvmStatic external fun nativeInsertDisk(slot: Int, drive: Int, path: String): Int
    @JvmStatic external fun nativeEjectDisk(slot: Int, drive: Int): Int
    @JvmStatic external fun nativeFlushDisks(): Int
    @JvmStatic external fun nativeSaveState(path: String): Int
    @JvmStatic external fun nativeLoadState(path: String): Int
    @JvmStatic external fun nativeSetWriteProtect(slot: Int, drive: Int, on: Boolean): Int
    @JvmStatic external fun nativeIsWriteProtected(slot: Int, drive: Int): Boolean
    @JvmStatic external fun nativeDriveLight(slot: Int, drive: Int): IntArray?
    @JvmStatic external fun nativeMouseMove(dx: Int, dy: Int, down: Boolean)
    @JvmStatic external fun nativeMouseSync()
}

/**
 * The Apple IIgs engine (KEGS). Picked by [AppleEngines] for
 * [AppleModel.IIGS]. It has no START A PROGRAM ([Capabilities.programStart])
 * or CRT colour modes; see IIGS_DESIGN.md section 8.
 *
 * libkegs.so ([KegsNative]) is one IIgs a process, so one of these runs at a
 * time: another's start fails until the running one stops.
 */
class KegsBridge(
    /** The app's KEGS folder (config.kegs with battery RAM, kegs.log). */
    private val dataDirectory: File
) : Engine {

    /** A start has loaded libkegs.so ([KegsNative]). */
    @Volatile
    private var started = false

    /** An error found here, before KEGS was asked; cleared by each start. */
    @Volatile
    private var bridgeError: String? = null

    /** Where each of the app's drives is in the running IIgs (D1, D2, HD1). */
    private val placed = arrayOfNulls<KegsPlace>(3)
    /** The drive's disk is a .zip/.gz the IIgs runs unpacked ([DiskUnpack]): always protected. */
    private val packed = BooleanArray(3)
    /** The unpacked copy KEGS has open for each drive; deleted when the disk comes out. */
    private val unpacked = arrayOfNulls<File>(3)
    private val placedLock = Any()

    override fun start(start: EngineStart): EngineStartResult {
        bridgeError = null
        if (!iigs.claim(this)) return notStarted(StartProblem.Failed("Another IIgs is still running"))
        val chosen = start.romChoice
        val rom = start.romDirectory?.let { romFile(it, chosen) }
            ?: return notStarted(StartProblem.MissingRom(romNames(chosen)))
        val given = SLOTS.map { start.media[it.id] }
        // What KEGS opens: a .zip/.gz unpacked first.
        dropUnpacked(given.indices)
        val paths = try {
            given.mapIndexed { i, path -> path?.let { mountable(it, SLOTS[i].maxBytes) } }
        } catch (e: IOException) {
            return notStarted(StartProblem.Failed(e.message.orEmpty()))
        }
        val slots = paths.mapIndexed { i, path ->
            path?.let { if (i == HD_INDEX) KegsDiskPlacement.SLOT_HARD_DISK else slotOf(it) }
        }
        val places = KegsDiskPlacement.place(slots)
        val used = paths.indices.filter { paths[it] != null && places[it] != null }
        synchronized(placedLock) {
            for (i in placed.indices) {
                placed[i] = places[i]
                packed[i] = given[i]?.let(Packing::isPacked) == true
                unpacked[i] = if (packed[i]) paths[i]?.let(::File) else null
            }
        }
        started = true
        val result = KegsNative.nativeInit(
            dataDirectory.absolutePath,
            rom.absolutePath,
            used.map { paths[it]!! }.toTypedArray(),
            used.map { places[it]!!.slot }.toIntArray(),
            used.map { places[it]!!.drive }.toIntArray()
        )
        if (result != 0) return notStarted(StartProblem.Failed(KegsNative.nativeGetLastError()))
        for (i in used) if (packed[i]) places[i]?.let { KegsNative.nativeSetWriteProtect(it.slot, it.drive, true) }
        keyboard = (start.model.keyboard as AppleKeyboardFamily).now
        return EngineStartResult.Started
    }

    /** The started model's keyboard; null before the first start. */
    @Volatile
    private var keyboard: KeyboardNow? = null

    private fun notStarted(problem: StartProblem): EngineStartResult {
        iigs.release(this)
        return EngineStartResult.NotStarted(problem)
    }

    /** [message] for [lastError], and the result that says to read it. */
    private fun fail(message: String): Int {
        bridgeError = message
        return NOT_SUPPORTED
    }

    /**
     * [path] as KEGS can open it: a .zip/.gz unpacked next to it, up to
     * [maxBytes]. Throws an [IOException] worded for the user when it can't be.
     */
    private fun mountable(path: String, maxBytes: Long): String {
        if (!Packing.isPacked(path)) return path
        return try {
            AppleFormats.UNPACK.unpack(File(path), maxBytes).absolutePath
        } catch (e: IOException) {
            throw IOException("Can't open ${File(path).name} on the IIgs: ${e.message}", e)
        }
    }

    /** [chosen]'s file in [directory]; null when there's no choice (no IIgs ROM is valid) or it isn't there. */
    private fun romFile(directory: String, chosen: RomChoice?): File? =
        chosen?.let { File(directory, romName(it)) }?.takeIf { it.isFile }

    /** The files that would start the IIgs: [chosen]'s, or either ROM's. */
    private fun romNames(chosen: RomChoice?): List<String> =
        (chosen?.let(::listOf) ?: AppleRoms.catalog.choicesFor(AppleModel.IIGS)).map(::romName)

    /** [choice]'s file: each of the IIgs's ROM choices is one ROM. */
    private fun romName(choice: RomChoice): String = AppleRoms.catalog.filesOf(choice, AppleModel.IIGS).single()

    private fun slotOf(path: String) = KegsDiskPlacement.slotFor(File(path).length())

    override fun lastError(): String = bridgeError ?: KegsNative.nativeGetLastError()

    /** KEGS runs in the app's process. */
    override val stoppedByItself: Boolean get() = false

    override fun run() = KegsNative.nativeRun()
    override fun stop() {
        // Before the first start libkegs.so isn't loaded and nothing runs.
        if (started) KegsNative.nativeStop()
        synchronized(placedLock) {
            placed.fill(null)
            packed.fill(false)
        }
        dropUnpacked(placed.indices)
        iigs.release(this)
    }
    override fun setPaused(paused: Boolean) = KegsNative.nativeSetPaused(paused)
    override fun reset() = KegsNative.nativeReset()

    override fun setSpeedPercent(percent: Int): Int = KegsNative.nativeSetSpeedPercent(percent)
    override fun speedLimits(model: MachineModel): IntRange =
        KegsNative.nativeGetMinSpeedPercent()..KegsNative.nativeGetMaxSpeedPercent()
    override fun setAudioMuted(muted: Boolean) = KegsNative.nativeSetAudioMuted(muted)
    /** On the IIgs SPEAKER is the overall volume: KEGS mixes the speaker, the Ensoniq and the Mockingboard. */
    override fun setVolume(percent: Int): Int = KegsNative.nativeSetSpeakerVolume(percent)

    override fun copyFrame(bitmap: Bitmap, force: Boolean): FrameCopy = FrameCopy(KegsNative.nativeCopyFrameToBitmap(bitmap, force))
    override fun snapshotFrame(): ScreenGrab? = KegsNative.nativeSnapshotFrame()?.let { ScreenGrab(it, 1f) }

    override fun insert(slot: SlotId, path: String): Int = insert(indexOf(slot), path)
    override fun eject(slot: SlotId): Int = eject(indexOf(slot))

    private fun indexOf(slot: SlotId) = SLOTS.indexOfFirst { it.id == slot }

    private fun insert(index: Int, path: String): Int {
        bridgeError = null   // a failure below says its own reason
        if (index !in placed.indices) return fail("The IIgs has no drive $index")
        val isPacked = Packing.isPacked(path)
        val mount = try {
            mountable(path, SLOTS[index].maxBytes)
        } catch (e: IOException) {
            return fail(e.message.orEmpty())
        }
        val old = synchronized(placedLock) { unpacked[index].also { unpacked[index] = if (isPacked) File(mount) else null } }
        // A packed disk swapped for one with the same inner name reuses the file.
        if (old != null && old.absolutePath != mount) old.delete()
        val place = synchronized(placedLock) {
            placed[index] = null
            packed[index] = false
            val wanted = if (index == HD_INDEX) KegsDiskPlacement.SLOT_HARD_DISK else slotOf(mount)
            // Keep the other drives where they are; this one takes a free place in its slot.
            val taken = placed.filterNotNull().toSet()
            val free = (0 until 2).map { KegsPlace(wanted, it) }.firstOrNull { it !in taken }
            placed[index] = free
            packed[index] = free != null && isPacked
            free
        } ?: return fail("No free IIgs drive for that disk")
        val result = KegsNative.nativeInsertDisk(place.slot, place.drive, mount)
        if (result == 0 && isPacked) KegsNative.nativeSetWriteProtect(place.slot, place.drive, true)
        return result
    }

    private fun eject(index: Int): Int {
        if (index !in placed.indices) return NOT_SUPPORTED
        val place = synchronized(placedLock) {
            packed[index] = false
            placed[index].also { placed[index] = null }
        } ?: return 0
        return KegsNative.nativeEjectDisk(place.slot, place.drive).also { dropUnpacked(listOf(index)) }
    }

    /** Deletes the unpacked copies of drives [indices] (KEGS has let go of them). */
    private fun dropUnpacked(indices: Iterable<Int>) {
        val files = synchronized(placedLock) { indices.mapNotNull { i -> unpacked[i].also { unpacked[i] = null } } }
        files.forEach(File::delete)
    }

    /**
     * WRITE PROTECT for D1 or D2, as the II has it. A packed disk, a `.nib`
     * and a file KEGS can't write stay protected ([PACKED_DISK],
     * [NIB_READ_ONLY], [READ_ONLY_FILE] when asked to turn it off).
     */
    private fun setWriteProtect(slot: SlotId, on: Boolean): Int {
        val index = indexOf(slot)
        if (index != 0 && index != 1) return NOT_SUPPORTED
        val (place, isPacked) = synchronized(placedLock) { placed[index] to packed[index] }
        place ?: return EMPTY_DRIVE
        if (isPacked && !on) return PACKED_DISK
        return KegsNative.nativeSetWriteProtect(place.slot, place.drive, on)
    }

    /** The drive lights and WRITE PROTECT state. */
    private fun diskActivity(): DriveActivity {
        val (d1, d2) = synchronized(placedLock) { placed[0] to placed[1] }
        fun light(p: KegsPlace?) = p?.let { KegsDriveLight.of(KegsNative.nativeDriveLight(it.slot, it.drive)) }
        fun protected(p: KegsPlace?) = p != null && KegsNative.nativeIsWriteProtected(p.slot, p.drive)
        return KegsDriveLights.snapshot(light(d1), light(d2), protected(d1), protected(d2))
    }
    override fun flushMedia(): Int = KegsNative.nativeFlushDisks()

    // KEGS_SAVE_STATES.md.
    override fun saveState(path: String): SaveStateResult =
        NativeSaveState.result(KegsNative.nativeSaveState(path), KegsNative::nativeGetLastError)
    override fun loadState(path: String): SaveStateResult =
        NativeSaveState.result(KegsNative.nativeLoadState(path), KegsNative::nativeGetLastError)

    override fun releaseAllInput() {
        KegsNative.nativeReleaseAllKeys()
        KegsNative.nativeSetPaddleAxes(0f, 0f)
        KegsNative.nativeSetPaddleButtons(0)
        KegsNative.nativeSetAppleKeys(0)
        KegsNative.nativeMouseMove(0, 0, false)
    }

    override fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize = frameSize(showBorder)
    override fun pixelAspect(model: MachineModel): Float = 1f
    override fun frameLines(model: MachineModel): FrameLines = FrameLines.PLAIN

    /** VIEW → BORDER as last given to KEGS (it keeps it for the next IIgs too). */
    @Volatile
    private var showBorder = true

    private fun setShowBorder(show: Boolean): SettingResult {
        showBorder = show
        KegsNative.nativeSetShowBorder(show)
        return SettingResult.Set
    }

    override val capabilities = Capabilities(
        keyboard = object : KeyboardPort {
            override fun keyDown(pressToken: Long, code: Int) = KegsNative.nativeKeyDown(pressToken, code)
            override fun keyUp(pressToken: Long) = KegsNative.nativeKeyUp(pressToken)
            override fun releaseAll() = KegsNative.nativeReleaseAllKeys()
            override fun setCapsLock(on: Boolean) = KegsNative.nativeSetCapsLock(on)
        },
        machineButtons = MachineButtons { KegsNative.nativeSetAppleKeys(it) },
        analogueJoystick = object : AnalogueJoystick {
            override fun setAxes(x: Float, y: Float) = KegsNative.nativeSetPaddleAxes(x, y)
            override fun setButtons(mask: Int) = KegsNative.nativeSetPaddleButtons(mask)
        },
        mouse = object : MousePort {
            override val buttons: Int get() = 1
            override fun move(dx: Int, dy: Int, held: MouseButtons) = KegsNative.nativeMouseMove(dx, dy, held.isHeld(0))
            override fun sync() = KegsNative.nativeMouseSync()
        },
        paste = object : PastePort {
            override fun start(keys: ByteArray): Int = KegsNative.nativePasteText(keys)
            override fun cancel() = KegsNative.nativeCancelPaste()
            override fun remaining(): Int = KegsNative.nativeGetPasteRemaining()
        },
        keyboardNow = KeyboardNowPort { keyboard },
        // WORDS: the 40/80-column text screen, as AppleWin gives it; flags 0 under graphics or super hi-res.
        textScreen = TextScreenPort { AppleTextScreen.decode(KegsNative.nativeReadTextScreen(), screenAreaFor(showBorder)) },
        mediaActivity = MediaActivity(::diskActivity),
        writeProtect = WriteProtect { slot, on -> KegsWriteProtect.result(setWriteProtect(slot, on)) },
        border = BorderPort(::setShowBorder),
        // KEGS's Mockingboard, when the Control Panel has slot 4 as Your Card.
        // The speaker volume (setVolume) scales the whole mix.
        soundCard = SoundCardPort { KegsNative.nativeSetMockingboardVolume(it) },
        // Slot 4 in the IIgs's battery RAM; known once a IIgs has started.
        soundCardSwitch = object : SoundCardSwitch {
            override fun isOn(): Boolean? = if (started) when (KegsNative.nativeGetMockingboard()) {
                1 -> true
                0 -> false
                else -> null
            } else null
            override fun set(on: Boolean): Int = if (started) KegsNative.nativeSetMockingboard(on) else NOT_SUPPORTED
        },
        resetStartsMedia = false
    )

    companion object {
        const val NOT_SUPPORTED = -1
        /** nativeSetWriteProtect: the drive is empty (KEGS_WP_EMPTY_DRIVE). */
        const val EMPTY_DRIVE = -3
        // nativeSetWriteProtect, a disk that can't be unprotected. The first two
        // are kegs_machine.h's KEGS_WP_ codes: keep the two sides the same.
        /** KEGS opened the file read-only: one it can't write. */
        const val READ_ONLY_FILE = -4
        /** A `.nib`: KEGS only reads them. */
        const val NIB_READ_ONLY = -5
        /** A packed disk ([DiskUnpack]): its saves would have nowhere to go. */
        const val PACKED_DISK = -6
        private const val HD_INDEX = 2

        /** D1, D2 and HD1, in [placed]'s order. */
        private val SLOTS = listOf(AppleSlots.D1, AppleSlots.D2, AppleSlots.HD)

        /** KEGS's frame width: the 640-pixel screen plus its border (X_A2_WINDOW_WIDTH). */
        const val FRAME_WIDTH = 704
        /** KEGS's frame height with its status lines off (X_A2_WINDOW_HEIGHT). */
        const val FRAME_HEIGHT = 462
        /** The screen inside the border (A2_WINDOW_WIDTH × A2_WINDOW_HEIGHT): the frame with it hidden. */
        private const val SCREEN_WIDTH = 640
        private const val SCREEN_HEIGHT = 400
        /** Where the screen starts in the frame with its border (BASE_MARGIN_LEFT, BASE_MARGIN_TOP). */
        private const val BORDER_LEFT = 32
        private const val BORDER_TOP = 32

        private fun frameSize(showBorder: Boolean): FrameSize =
            if (showBorder) FrameSize(FRAME_WIDTH, FRAME_HEIGHT) else FrameSize(SCREEN_WIDTH, SCREEN_HEIGHT)

        /**
         * Where the text screen is in the frame the app shows: 560 pixels wide,
         * moved to the middle of the 640-pixel screen (kegs_machine_copy_frame,
         * KEGS_APPLE_II_SHIFT), its 400 rows filling the screen's height; under
         * and right of the border when it's shown.
         */
        private const val TEXT_INSET = 40
        private const val TEXT_WIDTH = 560

        /** Where the text screen ([TextScreenPort]) is in the frame, with the border shown or hidden. */
        fun screenAreaFor(showBorder: Boolean): ScreenArea {
            val frame = frameSize(showBorder)
            val left = TEXT_INSET + if (showBorder) BORDER_LEFT else 0
            val top = if (showBorder) BORDER_TOP else 0
            return ScreenArea(
                left = left.toFloat() / frame.width,
                top = top.toFloat() / frame.height,
                right = (left + TEXT_WIDTH).toFloat() / frame.width,
                bottom = (top + SCREEN_HEIGHT).toFloat() / frame.height
            )
        }

        /** libkegs.so is one IIgs a process. */
        private val iigs = OneOwner<KegsBridge>()
    }
}
