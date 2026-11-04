package com.pocket6502.core

import android.graphics.Bitmap
import com.pocket6502.roms.RomCatalog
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
    @JvmStatic external fun nativeKeyDown(pressToken: Long, appleKey: Int)
    @JvmStatic external fun nativeKeyUp(pressToken: Long)
    @JvmStatic external fun nativeReleaseAllKeys()
    @JvmStatic external fun nativeSetCapsLock(enabled: Boolean)
    @JvmStatic external fun nativeSetPaddleButtons(buttonMask: Int)
    @JvmStatic external fun nativeSetPaddleAxes(x: Float, y: Float)
    @JvmStatic external fun nativeGetMinSpeedPercent(): Int
    @JvmStatic external fun nativeGetMaxSpeedPercent(): Int
    @JvmStatic external fun nativeSetSpeedPercent(percent: Int): Int
    @JvmStatic external fun nativeSetAudioMuted(muted: Boolean)
    @JvmStatic external fun nativeSetSpeakerVolume(percent: Int): Int
    @JvmStatic external fun nativeInsertDisk(slot: Int, drive: Int, path: String): Int
    @JvmStatic external fun nativeEjectDisk(slot: Int, drive: Int): Int
    @JvmStatic external fun nativeFlushDisks(): Int
    @JvmStatic external fun nativeMouseMove(dx: Int, dy: Int, down: Boolean)
    @JvmStatic external fun nativeMouseSync()
}

/**
 * The Apple IIgs engine (KEGS) behind [EmulatorBridgeApi]. Picked by
 * [EngineBridge] for [AppleModel.IIGS]. What the IIgs can't do yet (save
 * states, START A PROGRAM, WORDS, paste) fails with a reason, as the
 * interface allows; see IIGS_DESIGN.md section 8.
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
    private val placedLock = Any()

    const val NOT_SUPPORTED = -1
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
        startDirectTsList: ByteArray?
    ): Int {
        bridgeError = null
        val rom = romDirectoryPath?.let(::findRom)
            ?: return fail("Missing required user-supplied ROM: ${RomCatalog.IIGS_ROM03} or ${RomCatalog.IIGS_ROM01}")
        val dir = dataDirectory ?: return fail("No folder for the IIgs's files")
        val paths = listOf(diskPath, disk2Path, hdPath)
        val slots = paths.mapIndexed { i, path ->
            path?.let { if (i == HD_INDEX) KegsDiskPlacement.SLOT_HARD_DISK else slotOf(it) }
        }
        val places = KegsDiskPlacement.place(slots)
        val used = paths.indices.filter { paths[it] != null && places[it] != null }
        synchronized(placedLock) {
            for (i in placed.indices) placed[i] = places[i]
        }
        started = true
        return KegsNative.nativeInit(
            dir,
            rom.absolutePath,
            used.map { paths[it]!! }.toTypedArray(),
            used.map { places[it]!!.slot }.toIntArray(),
            used.map { places[it]!!.drive }.toIntArray()
        )
    }

    /** ROM 03 if it's there, else ROM 01 (the catalog has checked them). */
    private fun findRom(directory: String): File? =
        listOf(RomCatalog.IIGS_ROM03, RomCatalog.IIGS_ROM01)
            .map { File(directory, it) }
            .firstOrNull { it.isFile }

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
        synchronized(placedLock) { placed.fill(null) }
    }
    override fun nativeSetPaused(paused: Boolean) = KegsNative.nativeSetPaused(paused)
    override fun nativeReset() = KegsNative.nativeReset()

    override fun nativeKeyDown(pressToken: Long, appleKey: Int) = KegsNative.nativeKeyDown(pressToken, appleKey)
    override fun nativeKeyUp(pressToken: Long) = KegsNative.nativeKeyUp(pressToken)
    override fun nativeReleaseAllKeys() = KegsNative.nativeReleaseAllKeys()
    override fun nativeSetCapsLock(enabled: Boolean) = KegsNative.nativeSetCapsLock(enabled)
    override fun nativeSetPaddleButtons(buttonMask: Int) = KegsNative.nativeSetPaddleButtons(buttonMask)
    override fun nativeSetPaddleAxes(x: Float, y: Float) = KegsNative.nativeSetPaddleAxes(x, y)

    override fun nativeSetSpeedPercent(percent: Int): Int = KegsNative.nativeSetSpeedPercent(percent)
    override fun nativeGetMinSpeedPercent(): Int = KegsNative.nativeGetMinSpeedPercent()
    override fun nativeGetMaxSpeedPercent(): Int = KegsNative.nativeGetMaxSpeedPercent()
    override fun nativeSetAudioMuted(muted: Boolean) = KegsNative.nativeSetAudioMuted(muted)
    override fun nativeSetSpeakerVolume(percent: Int): Int = KegsNative.nativeSetSpeakerVolume(percent)
    /** No Mockingboard on the IIgs: nothing to set, so nothing fails. */
    override fun nativeSetMockingboardVolume(percent: Int): Int = percent
    /** The CRT modes are AppleWin's; the IIgs picture is shown as KEGS draws it (IIGS_DESIGN.md section 4). */
    override fun nativeSetVideoMode(videoMode: Int): Int = videoMode

    override fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int =
        KegsNative.nativeCopyFrameToBitmap(bitmap, force)
    override fun nativeSnapshotFrame(): IntArray? = KegsNative.nativeSnapshotFrame()

    override fun nativeInsertDisk(path: String, drive: Int): Int = insert(drive - 1, path)
    override fun nativeEjectDisk(drive: Int): Int = eject(drive - 1)
    override fun nativeInsertHardDisk(path: String, drive: Int): Int =
        if (drive == 1) insert(HD_INDEX, path) else NOT_SUPPORTED
    override fun nativeEjectHardDisk(drive: Int): Int =
        if (drive == 1) eject(HD_INDEX) else NOT_SUPPORTED

    private fun insert(index: Int, path: String): Int {
        if (index !in placed.indices) return NOT_SUPPORTED
        val place = synchronized(placedLock) {
            placed[index] = null
            val wanted = if (index == HD_INDEX) KegsDiskPlacement.SLOT_HARD_DISK else slotOf(path)
            // Keep the other drives where they are; this one takes a free place in its slot.
            val taken = placed.filterNotNull().toSet()
            val free = (0 until 2).map { KegsPlace(wanted, it) }.firstOrNull { it !in taken }
            placed[index] = free
            free
        } ?: return fail("No free IIgs drive for that disk")
        return KegsNative.nativeInsertDisk(place.slot, place.drive, path)
    }

    private fun eject(index: Int): Int {
        if (index !in placed.indices) return NOT_SUPPORTED
        val place = synchronized(placedLock) {
            placed[index].also { placed[index] = null }
        } ?: return 0
        return KegsNative.nativeEjectDisk(place.slot, place.drive)
    }

    /** No drive lights yet. */
    override fun nativeGetDiskActivity(): IntArray? = null
    override fun nativeFlushDisks(): Int = KegsNative.nativeFlushDisks()

    override fun nativeSaveState(path: String): Int = fail(NO_SAVE_STATES)
    override fun nativeLoadState(path: String): Int = fail(NO_SAVE_STATES)

    override fun neutralizeCustomInput() {
        nativeReleaseAllKeys()
        nativeSetPaddleAxes(0f, 0f)
        nativeSetPaddleButtons(0)
        nativeMouseMove(0, 0, false)
    }

    override val hasMouse: Boolean get() = true
    override fun nativeMouseMove(dx: Int, dy: Int, down: Boolean) = KegsNative.nativeMouseMove(dx, dy, down)
    override fun nativeMouseSync() = KegsNative.nativeMouseSync()

    /** KEGS's frame width: the 640-pixel screen plus its border (X_A2_WINDOW_WIDTH). */
    const val FRAME_WIDTH = 704
    /** KEGS's frame height with its status lines off (X_A2_WINDOW_HEIGHT). */
    const val FRAME_HEIGHT = 462

    private const val NO_SAVE_STATES = "Save states aren't available on the Apple IIgs yet"
}
