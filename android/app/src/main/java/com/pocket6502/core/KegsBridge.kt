package com.pocket6502.core

import android.graphics.Bitmap
import com.pocket6502.roms.IigsRom
import com.pocket6502.words.ScreenArea
import java.io.File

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

/** libkegs.so's functions (cpp/kegs/jni_kegs.c). Loaded on first use, so only once a IIgs starts. */
/** One IIgs drive's light, from `kegs_machine_drive_light`. */
internal data class KegsDriveLight(val light: Int, val track: Int, val side: Int?, val selected: Boolean) {
    companion object {
        /** From [KegsNative.nativeDriveLight]'s [light, track, side (-1: one-sided), selected]; null for none. */
        fun of(raw: IntArray?): KegsDriveLight? =
            raw?.takeIf { it.size >= 4 }?.let {
                KegsDriveLight(it[0], it[1], it[2].takeIf { s -> s >= 0 }, it[3] != 0)
            }
    }
}

internal object KegsDriveLights {
    /**
     * [EmulatorBridgeApi.nativeGetDiskActivity] for the IIgs from the app's
     * D1 / D2 (null: no disk there). The active drive is the one the IIgs
     * has selected, lit or not, so the track and side stay where its head
     * is; D1 when it has neither selected.
     */
    fun snapshot(d1: KegsDriveLight?, d2: KegsDriveLight?, d1Protected: Boolean, d2Protected: Boolean): IntArray {
        val active = if (d2?.selected == true && d1?.selected != true) 2 else 1
        val head = if (active == 1) d1 else d2
        return intArrayOf(
            d1?.light ?: 0, d2?.light ?: 0, active, head?.track ?: 0,
            if (d1Protected) 1 else 0, if (d2Protected) 1 else 0,
            head?.side ?: -1
        )
    }
}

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
 * The Apple IIgs engine (KEGS) behind [EmulatorBridgeApi]. Picked by
 * [EngineBridge] for [AppleModel.IIGS]. What the IIgs can't do yet (START A
 * PROGRAM, WORDS reading the screen) fails with a reason, as the interface
 * allows; see IIGS_DESIGN.md section 8.
 */
object KegsBridge : EmulatorBridgeApi {
    /** The app's KEGS folder (config.kegs with battery RAM, kegs.log). Set before the first start. */
    @Volatile
    var dataDirectory: String? = null

    /** A start has loaded libkegs.so ([KegsNative]). */
    @Volatile
    private var started = false

    /** An error found here, before KEGS was asked; cleared by each start. */
    @Volatile
    private var bridgeError: String? = null

    /** Where each of the app's drives is in the running IIgs (D1, D2, HD1). */
    private val placed = arrayOfNulls<KegsPlace>(3)
    /** The drive's disk is a .zip/.gz the IIgs runs unpacked ([KegsDiskUnpack]): always protected. */
    private val packed = BooleanArray(3)
    /** The unpacked copy KEGS has open for each drive; deleted when the disk comes out. */
    private val unpacked = arrayOfNulls<File>(3)
    private val placedLock = Any()

    const val NOT_SUPPORTED = -1
    /** nativeSetWriteProtect: the drive is empty (KEGS_WP_EMPTY_DRIVE). */
    const val EMPTY_DRIVE = -3
    // nativeSetWriteProtect, a disk that can't be unprotected. The first two
    // are kegs_machine.h's KEGS_WP_ codes: keep the two sides the same.
    /** KEGS opened the file read-only: one it can't write. */
    const val READ_ONLY_FILE = -4
    /** A `.nib`: KEGS only reads them. */
    const val NIB_READ_ONLY = -5
    /** A packed disk ([KegsDiskUnpack]): its saves would have nowhere to go. */
    const val PACKED_DISK = -6
    private const val HD_INDEX = 2

    override fun nativeInit(
        diskPath: String?,
        disk2Path: String?,
        hdPath: String?,
        appleModel: Int,
        romDirectoryPath: String?,
        startFileName: String?,
        startCommand: Int,
        startDirectAddress: Int,
        startDirectData: ByteArray?,
        startDirectTsList: ByteArray?,
        iigsRom: IigsRom?
    ): Int {
        bridgeError = null
        val rom = romDirectoryPath?.let { romFile(it, iigsRom) }
            ?: return fail("Missing required user-supplied ROM: " +
                (iigsRom?.fileName ?: IigsRom.entries.joinToString(" or ") { it.fileName }))
        val dir = dataDirectory ?: return fail("No folder for the IIgs's files")
        val given = listOf(diskPath, disk2Path, hdPath)
        // What KEGS opens: a .zip/.gz unpacked first.
        dropUnpacked(given.indices)
        val paths = given.map { path ->
            path?.let { mountable(it) ?: return NOT_SUPPORTED }
        }
        val slots = paths.mapIndexed { i, path ->
            path?.let { if (i == HD_INDEX) KegsDiskPlacement.SLOT_HARD_DISK else slotOf(it) }
        }
        val places = KegsDiskPlacement.place(slots)
        val used = paths.indices.filter { paths[it] != null && places[it] != null }
        synchronized(placedLock) {
            for (i in placed.indices) {
                placed[i] = places[i]
                packed[i] = given[i]?.let(KegsDiskUnpack::isPacked) == true
                unpacked[i] = if (packed[i]) paths[i]?.let(::File) else null
            }
        }
        started = true
        val result = KegsNative.nativeInit(
            dir,
            rom.absolutePath,
            used.map { paths[it]!! }.toTypedArray(),
            used.map { places[it]!!.slot }.toIntArray(),
            used.map { places[it]!!.drive }.toIntArray()
        )
        if (result == 0) {
            for (i in used) if (packed[i]) places[i]?.let { KegsNative.nativeSetWriteProtect(it.slot, it.drive, true) }
        }
        return result
    }

    /** [path] as KEGS can open it: a .zip/.gz unpacked next to it. Null (and the error set) if it can't be. */
    private fun mountable(path: String): String? {
        if (!KegsDiskUnpack.isPacked(path)) return path
        return try {
            KegsDiskUnpack.unpack(File(path)).absolutePath
        } catch (e: java.io.IOException) {
            bridgeError = "Can't open ${File(path).name} on the IIgs: ${e.message}"
            null
        }
    }

    /** [chosen]'s file in [directory], or AUTO's when nothing chose; null when it isn't there. */
    private fun romFile(directory: String, chosen: IigsRom?): File? {
        fun file(rom: IigsRom) = File(directory, rom.fileName)
        val rom = chosen ?: IigsRom.auto(IigsRom.entries.filterTo(HashSet()) { file(it).isFile }) ?: return null
        return file(rom).takeIf { it.isFile }
    }

    private fun slotOf(path: String) = KegsDiskPlacement.slotFor(File(path).length())

    private fun fail(message: String): Int {
        bridgeError = message
        return NOT_SUPPORTED
    }

    override fun nativeGetLastError(): String = bridgeError ?: KegsNative.nativeGetLastError()

    override fun nativeRun() = KegsNative.nativeRun()
    override fun nativeStop() {
        // Before the first start libkegs.so isn't loaded and nothing runs.
        if (started) KegsNative.nativeStop()
        synchronized(placedLock) {
            placed.fill(null)
            packed.fill(false)
        }
        dropUnpacked(placed.indices)
    }
    override fun nativeSetPaused(paused: Boolean) = KegsNative.nativeSetPaused(paused)
    override fun nativeReset() = KegsNative.nativeReset()

    override fun nativeKeyDown(pressToken: Long, appleKey: Int) = KegsNative.nativeKeyDown(pressToken, appleKey)
    override fun nativeKeyUp(pressToken: Long) = KegsNative.nativeKeyUp(pressToken)
    override fun nativeReleaseAllKeys() = KegsNative.nativeReleaseAllKeys()
    override fun nativeSetCapsLock(enabled: Boolean) = KegsNative.nativeSetCapsLock(enabled)
    override fun nativePasteText(keys: ByteArray): Int = KegsNative.nativePasteText(keys)
    override fun nativeCancelPaste() = KegsNative.nativeCancelPaste()
    override fun nativeGetPasteRemaining(): Int = KegsNative.nativeGetPasteRemaining()
    override fun nativeSetPaddleButtons(buttonMask: Int) = KegsNative.nativeSetPaddleButtons(buttonMask)
    override fun nativeSetAppleKeys(keyMask: Int) = KegsNative.nativeSetAppleKeys(keyMask)
    override fun nativeSetPaddleAxes(x: Float, y: Float) = KegsNative.nativeSetPaddleAxes(x, y)

    override fun nativeSetSpeedPercent(percent: Int): Int = KegsNative.nativeSetSpeedPercent(percent)
    override fun nativeGetMinSpeedPercent(): Int = KegsNative.nativeGetMinSpeedPercent()
    override fun nativeGetMaxSpeedPercent(): Int = KegsNative.nativeGetMaxSpeedPercent()
    override fun nativeSetAudioMuted(muted: Boolean) = KegsNative.nativeSetAudioMuted(muted)
    override fun nativeSetSpeakerVolume(percent: Int): Int = KegsNative.nativeSetSpeakerVolume(percent)
    /**
     * KEGS's Mockingboard, when the Control Panel has slot 4 as Your Card.
     * KEGS mixes it with the speaker and the Ensoniq, and the speaker volume
     * scales that mix: on the IIgs SPEAKER is the overall volume.
     */
    override fun nativeSetMockingboardVolume(percent: Int): Int = KegsNative.nativeSetMockingboardVolume(percent)
    /** Slot 4 in the IIgs's battery RAM; known once a IIgs has started. */
    override fun nativeGetMockingboard(): Int = if (started) KegsNative.nativeGetMockingboard() else -1
    override fun nativeSetMockingboard(on: Boolean): Int = if (started) KegsNative.nativeSetMockingboard(on) else -1
    /** The CRT modes are AppleWin's; the IIgs picture is shown as KEGS draws it (IIGS_DESIGN.md section 4). */
    override fun nativeSetVideoMode(videoMode: Int): Int = videoMode

    override fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int =
        KegsNative.nativeCopyFrameToBitmap(bitmap, force)
    override fun nativeSnapshotFrame(): IntArray? = KegsNative.nativeSnapshotFrame()
    /** WORDS: the 40/80-column text screen, as AppleWin gives it; flags 0 under graphics or super hi-res. */
    override fun nativeReadTextScreen(): IntArray? = KegsNative.nativeReadTextScreen()

    override fun nativeInsertDisk(path: String, drive: Int): Int = insert(drive - 1, path)
    override fun nativeEjectDisk(drive: Int): Int = eject(drive - 1)
    override fun nativeInsertHardDisk(path: String, drive: Int): Int =
        if (drive == 1) insert(HD_INDEX, path) else NOT_SUPPORTED
    override fun nativeEjectHardDisk(drive: Int): Int =
        if (drive == 1) eject(HD_INDEX) else NOT_SUPPORTED

    private fun insert(index: Int, path: String): Int {
        bridgeError = null   // a failure below says its own reason
        if (index !in placed.indices) return fail("The IIgs has no drive $index")
        val isPacked = KegsDiskUnpack.isPacked(path)
        val mount = mountable(path) ?: return NOT_SUPPORTED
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
    override fun nativeSetWriteProtect(drive: Int, on: Boolean): Int {
        val index = drive - 1
        if (index != 0 && index != 1) return NOT_SUPPORTED
        val (place, isPacked) = synchronized(placedLock) { placed[index] to packed[index] }
        place ?: return EMPTY_DRIVE
        if (isPacked && !on) return PACKED_DISK
        return KegsNative.nativeSetWriteProtect(place.slot, place.drive, on)
    }

    /**
     * No drive lights yet (all off), but the WRITE PROTECT state, as
     * AppleWin's [drive1, drive2, active, track, d1 protected, d2 protected].
     */
    override fun nativeGetDiskActivity(): IntArray? {
        val (d1, d2) = synchronized(placedLock) { placed[0] to placed[1] }
        fun light(p: KegsPlace?) = p?.let { KegsDriveLight.of(KegsNative.nativeDriveLight(it.slot, it.drive)) }
        fun protected(p: KegsPlace?) = p != null && KegsNative.nativeIsWriteProtected(p.slot, p.drive)
        return KegsDriveLights.snapshot(light(d1), light(d2), protected(d1), protected(d2))
    }
    override fun nativeFlushDisks(): Int = KegsNative.nativeFlushDisks()

    // KEGS_SAVE_STATES.md. The reason for a failure is KEGS's (nativeGetLastError).
    override fun nativeSaveState(path: String): Int {
        bridgeError = null
        return KegsNative.nativeSaveState(path)
    }
    override fun nativeLoadState(path: String): Int {
        bridgeError = null
        return KegsNative.nativeLoadState(path)
    }

    override fun neutralizeCustomInput() {
        nativeReleaseAllKeys()
        nativeSetPaddleAxes(0f, 0f)
        nativeSetPaddleButtons(0)
        nativeSetAppleKeys(0)
        nativeMouseMove(0, 0, false)
    }

    /** The IIgs mouse has one button. */
    override val mouseButtons: Int get() = 1
    override fun nativeMouseMove(dx: Int, dy: Int, down: Boolean) = KegsNative.nativeMouseMove(dx, dy, down)
    override fun nativeMouseSync() = KegsNative.nativeMouseSync()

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

    override fun frameSizeFor(modelId: Int, showBorder: Boolean): FrameSize =
        if (showBorder) FrameSize(FRAME_WIDTH, FRAME_HEIGHT) else FrameSize(SCREEN_WIDTH, SCREEN_HEIGHT)

    /** VIEW → BORDER as last given to KEGS (it keeps it for the next IIgs too). */
    @Volatile
    private var showBorder = true

    override fun nativeSetShowBorder(show: Boolean) {
        showBorder = show
        KegsNative.nativeSetShowBorder(show)
    }

    /**
     * Where the text screen is in the frame the app shows: 560 pixels wide,
     * moved to the middle of the 640-pixel screen (kegs_machine_copy_frame,
     * KEGS_APPLE_II_SHIFT), its 400 rows filling the screen's height; under
     * and right of the border when it's shown.
     */
    private const val TEXT_INSET = 40
    private const val TEXT_WIDTH = 560
    override val screenArea: ScreenArea get() = screenAreaFor(showBorder)

    /** [screenArea] with the border shown or hidden. */
    fun screenAreaFor(showBorder: Boolean): ScreenArea {
        val frame = frameSizeFor(AppleModel.IIGS.nativeId, showBorder)
        val left = TEXT_INSET + if (showBorder) BORDER_LEFT else 0
        val top = if (showBorder) BORDER_TOP else 0
        return ScreenArea(
            left = left.toFloat() / frame.width,
            top = top.toFloat() / frame.height,
            right = (left + TEXT_WIDTH).toFloat() / frame.width,
            bottom = (top + SCREEN_HEIGHT).toFloat() / frame.height
        )
    }

}
