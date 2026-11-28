package com.pocket6502.apple.core

import android.graphics.Bitmap
import com.rainbowdev.pocket.core.AnalogueJoystick
import com.rainbowdev.pocket.core.Capabilities
import com.rainbowdev.pocket.core.DriveActivity
import com.rainbowdev.pocket.core.DriveStatus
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
import com.rainbowdev.pocket.core.PastePort
import com.rainbowdev.pocket.core.ProgramStartOutcome
import com.rainbowdev.pocket.core.ProgramStartPort
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.ScreenGrab
import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.SlotActivity
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.SoundCardPort
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.TextScreenPort
import com.rainbowdev.pocket.core.VideoModePort
import com.rainbowdev.pocket.core.WriteProtect
import com.rainbowdev.pocket.core.WriteProtectResult
import com.pocket6502.apple.input.AppleKeyboardFamily

/** AppleWin's frame: the Apple II's 560 × 384 screen. Outside [AppleWinBridge], whose first use loads AppleWin. */
val APPLEWIN_FRAME = FrameSize(560, 384)

/**
 * The Apple II engine (AppleWin): the II, II Plus and IIe. Its JNI functions
 * are named after this object (`Java_com_pocket6502_core_AppleWinBridge_…`),
 * so it keeps its name and their `native…` names.
 */
object AppleWinBridge : AppleEngine {
    init {
        System.loadLibrary("pocket6502")
    }

    override fun start(start: EngineStart, program: AppleStart.Ready?): EngineStartResult {
        val direct = program?.withoutDos
        val result = nativeInit(
            diskPath = start.media[AppleSlots.D1.id],
            disk2Path = start.media[AppleSlots.D2.id],
            hdPath = start.media[AppleSlots.HD.id],
            appleModel = start.model.storedId,
            romDirectoryPath = start.romDirectory,
            startFileName = program?.target?.file,
            startCommand = program?.target?.command ?: 0,
            startDirectAddress = direct?.address ?: 0,
            startDirectData = direct?.data,
            startDirectTsList = direct?.tsList
        )
        return when (result) {
            0 -> {
                keyboard = (start.model.keyboard as AppleKeyboardFamily).now
                EngineStartResult.Started
            }
            START_MISSING_ROM -> EngineStartResult.NotStarted(StartProblem.MissingRom(listOfNotNull(nativeGetMissingRom())))
            else -> EngineStartResult.NotStarted(StartProblem.Failed(nativeGetLastError()))
        }
    }

    /** nativeInit's result when a user-supplied ROM is missing (kStartMissingRom), named by nativeGetMissingRom. */
    private const val START_MISSING_ROM = -3

    /** The started model's keyboard; null before the first start. */
    @Volatile
    private var keyboard: KeyboardNow? = null

    override fun run() = nativeRun()
    override fun stop() = nativeStop()
    override fun setPaused(paused: Boolean) = nativeSetPaused(paused)
    override fun reset() = nativeReset()
    override fun setSpeedPercent(percent: Int): Int = nativeSetSpeedPercent(percent)
    override fun speedLimits(model: MachineModel): IntRange = nativeGetMinSpeedPercent()..nativeGetMaxSpeedPercent()
    /** The screen alone: AppleWin draws no border. */
    override fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize = APPLEWIN_FRAME
    override fun pixelAspect(model: MachineModel): Float = 1f
    /** AppleWin's default video style, half scanlines (VS_HALF_SCANLINES): each line a row of picture and a black row. */
    override fun frameLines(model: MachineModel): FrameLines = FrameLines.PICTURE_THEN_GAP
    override fun copyFrame(bitmap: Bitmap, force: Boolean): FrameCopy = FrameCopy(nativeCopyFrameToBitmap(bitmap, force))
    override fun snapshotFrame(): ScreenGrab? = nativeSnapshotFrame()?.let { ScreenGrab(it, 1f) }
    override fun setAudioMuted(muted: Boolean) = nativeSetAudioMuted(muted)
    override fun setVolume(percent: Int): Int = nativeSetSpeakerVolume(percent)

    override fun insert(slot: SlotId, path: String): Int = when (val drive = AppleWinDrives.of(slot)) {
        is AppleWinDrives.Floppy -> nativeInsertDisk(path, drive.number)
        is AppleWinDrives.HardDisk -> nativeInsertHardDisk(path, drive.number)
    }
    override fun eject(slot: SlotId): Int = when (val drive = AppleWinDrives.of(slot)) {
        is AppleWinDrives.Floppy -> nativeEjectDisk(drive.number)
        is AppleWinDrives.HardDisk -> nativeEjectHardDisk(drive.number)
    }
    override fun flushMedia(): Int = nativeFlushDisks()

    override fun saveState(path: String): SaveStateResult = NativeSaveState.result(nativeSaveState(path), ::nativeGetLastError)
    override fun loadState(path: String): SaveStateResult = NativeSaveState.result(nativeLoadState(path), ::nativeGetLastError)
    override fun lastError(): String = nativeGetLastError()

    /** AppleWin runs in the app's process. */
    override val stoppedByItself: Boolean get() = false

    override fun releaseAllInput() {
        nativeReleaseAllKeys()
        nativeSetPaddleAxes(0f, 0f)
        nativeSetPaddleButtons(0)
        nativeSetAppleKeys(0)
    }

    override val capabilities = Capabilities(
        keyboard = object : KeyboardPort {
            override fun keyDown(pressToken: Long, code: Int) = nativeKeyDown(pressToken, code)
            override fun keyUp(pressToken: Long) = nativeKeyUp(pressToken)
            override fun releaseAll() = nativeReleaseAllKeys()
            override fun setCapsLock(on: Boolean) = nativeSetCapsLock(on)
        },
        machineButtons = MachineButtons(::nativeSetAppleKeys),
        analogueJoystick = object : AnalogueJoystick {
            override fun setAxes(x: Float, y: Float) = nativeSetPaddleAxes(x, y)
            override fun setButtons(mask: Int) = nativeSetPaddleButtons(mask)
        },
        paste = object : PastePort {
            override fun start(keys: ByteArray): Int = nativePasteText(keys)
            override fun cancel() = nativeCancelPaste()
            override fun remaining(): Int = nativeGetPasteRemaining()
        },
        keyboardNow = KeyboardNowPort { keyboard },
        textScreen = TextScreenPort { AppleTextScreen.decode(nativeReadTextScreen(), ScreenArea.WHOLE) },
        mediaActivity = MediaActivity { AppleWinDriveLights.of(nativeGetDiskActivity()) },
        writeProtect = WriteProtect { slot, on ->
            val drive = AppleWinDrives.of(slot)
            require(drive is AppleWinDrives.Floppy) { "only a floppy takes WRITE PROTECT, not slot ${slot.number}" }
            val code = nativeSetWriteProtect(drive.number, on)
            if (code == 0) WriteProtectResult.Set else WriteProtectResult.Failed(code)
        },
        videoModes = VideoModePort(::nativeSetVideoMode),
        soundCard = SoundCardPort(::nativeSetMockingboardVolume),
        programStart = ProgramStartPort {
            val result = AutoStart.Result.of(nativeGetAutoStartResult())
            if (result == AutoStart.Result.WAITING) ProgramStartOutcome.Waiting else ProgramStartOutcome.Ended(result.name)
        }
    )

    private external fun nativeInit(
        diskPath: String?,
        disk2Path: String?,
        hdPath: String?,
        appleModel: Int,
        romDirectoryPath: String?,
        /**
         * START A PROGRAM: the DOS 3.3 file to start instead of the disk's
         * greeting program, for this boot only (null: boot normally), and
         * its command ([AutoStart.command]).
         */
        startFileName: String?,
        startCommand: Int,
        /**
         * START A PROGRAM without DOS ([AutoStart.withoutDos]): the binary
         * file's bytes to load at [startDirectAddress] and jump to, with its
         * first track/sector list; null: [startFileName] goes through DOS.
         */
        startDirectAddress: Int,
        startDirectData: ByteArray?,
        startDirectTsList: ByteArray?
    ): Int
    private external fun nativeKeyDown(pressToken: Long, appleKey: Int)
    private external fun nativeKeyUp(pressToken: Long)
    private external fun nativeReleaseAllKeys()
    private external fun nativeSetCapsLock(enabled: Boolean)
    private external fun nativeSetPaddleButtons(buttonMask: Int)
    /** Open Apple (bit 0) and Solid Apple (bit 1), wired to the same inputs as the fire buttons. */
    private external fun nativeSetAppleKeys(keyMask: Int)
    private external fun nativeSetPaddleAxes(x: Float, y: Float)
    private external fun nativeRun()
    private external fun nativeStop()
    private external fun nativeSetPaused(paused: Boolean)
    private external fun nativeReset()
    private external fun nativeSetSpeedPercent(percent: Int): Int
    /** Slowest and fastest set speed (jni_lifecycle.cpp from SPEED_MAX); no machine needed. */
    private external fun nativeGetMinSpeedPercent(): Int
    private external fun nativeGetMaxSpeedPercent(): Int
    private external fun nativeSetAudioMuted(muted: Boolean)
    private external fun nativeSetSpeakerVolume(percent: Int): Int
    private external fun nativeSetMockingboardVolume(percent: Int): Int
    private external fun nativeSetVideoMode(videoMode: Int): Int
    private external fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int
    private external fun nativeSnapshotFrame(): IntArray?
    private external fun nativeReadTextScreen(): IntArray?
    private external fun nativeInsertDisk(path: String, drive: Int): Int
    private external fun nativeEjectDisk(drive: Int): Int
    private external fun nativeInsertHardDisk(path: String, drive: Int): Int
    private external fun nativeEjectHardDisk(drive: Int): Int
    private external fun nativeGetLastError(): String
    /** The ROM the last nativeInit missed; null when it missed none. */
    private external fun nativeGetMissingRom(): String?
    private external fun nativeGetDiskActivity(): IntArray?
    /** Drive 1 or 2. 0 on success, -3 when the drive is empty. */
    private external fun nativeSetWriteProtect(drive: Int, on: Boolean): Int
    private external fun nativeFlushDisks(): Int
    private external fun nativeSaveState(path: String): Int
    private external fun nativeLoadState(path: String): Int
    private external fun nativePasteText(keys: ByteArray): Int
    private external fun nativeCancelPaste()
    private external fun nativeGetPasteRemaining(): Int
    private external fun nativeGetAutoStartResult(): Int
}

/** Where the app's drives are in AppleWin: Disk II drives 1 and 2 (slot 6), hard disk 1 (slot 7). */
internal object AppleWinDrives {
    sealed interface Drive { val number: Int }
    data class Floppy(override val number: Int) : Drive
    data class HardDisk(override val number: Int) : Drive

    private val bySlot = mapOf(
        AppleSlots.D1.id to Floppy(1),
        AppleSlots.D2.id to Floppy(2),
        AppleSlots.HD.id to HardDisk(1)
    )

    /** [slot]'s drive; the shared code only passes the model's slots. */
    fun of(slot: SlotId): Drive = requireNotNull(bySlot[slot]) { "AppleWin has no drive for slot ${slot.number}" }

    /** The app's slot for Disk II drive [number]; D1 for any other. */
    fun floppySlot(number: Int): SlotId = bySlot.entries.firstOrNull { it.value == Floppy(number) }?.key ?: AppleSlots.D1.id
}

/** AppleWin's drive lights (jni_disks.cpp, nativeGetDiskActivity). */
internal object AppleWinDriveLights {
    /**
     * From [D1 status, D2 status, active drive (1/2), its track, D1 protected,
     * D2 protected] (Disk_Status_e; protected 0/1); null for none.
     */
    fun of(raw: IntArray?): DriveActivity? {
        if (raw == null || raw.size < FIELDS) return null
        return DriveActivity(
            slots = mapOf(
                AppleWinDrives.floppySlot(1) to SlotActivity(status(raw[0]), writeProtected = raw[4] != 0),
                AppleWinDrives.floppySlot(2) to SlotActivity(status(raw[1]), writeProtected = raw[5] != 0)
            ),
            active = AppleWinDrives.floppySlot(raw[2]),
            track = raw[3]
        )
    }

    /** The native side already reads DISK_STATUS_PROT as reading; anything else is off. */
    private fun status(code: Int): DriveStatus = when (code) {
        DISK_STATUS_READ -> DriveStatus.READING
        DISK_STATUS_WRITE -> DriveStatus.WRITING
        else -> DriveStatus.OFF
    }

    private const val FIELDS = 6
    private const val DISK_STATUS_READ = 1
    private const val DISK_STATUS_WRITE = 2
}
