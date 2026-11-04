package com.pocket6502.core

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class DiskActivityUi(
    val drive1Status: Int,
    val drive2Status: Int,
    val activeDrive: Int,
    val track: Int,
    /** Write-protected (only ever true for a drive with a disk in it). */
    val drive1Protected: Boolean = false,
    val drive2Protected: Boolean = false,
    /** The active drive's head side on a two-sided 3.5" drive (0/1); null for a 5.25" one. */
    val side: Int? = null
) {
    fun isProtected(drive: Int): Boolean = if (drive == 2) drive2Protected else drive1Protected

    companion object {
        val IDLE = DiskActivityUi(0, 0, 0, 0)
    }
}

/**
 * What a running machine is asked again and again: the drive lights, and
 * how a START A PROGRAM is going. Polled off the main thread on [scope]: the
 * native calls briefly wait for the emulator lock, which a save/load state
 * can hold for a moment.
 */
class MachinePolls(
    private val bridge: EmulatorBridgeApi,
    private val scope: CoroutineScope,
    private val alive: () -> Boolean,
    private val onDiskActivity: (DiskActivityUi) -> Unit,
    /** A toast over the game. */
    private val onNotice: (text: String) -> Unit
) {
    private var diskActivityJob: Job? = null
    private var autoStartJob: Job? = null

    /** Drive lights, until the machine stops. */
    fun startDiskActivity() {
        diskActivityJob?.cancel()
        diskActivityJob = scope.launch {
            while (alive()) {
                val snap = bridge.nativeGetDiskActivity()
                if (snap != null && snap.size >= 4) {
                    onDiskActivity(
                        DiskActivityUi(
                            snap[0], snap[1], snap[2], snap[3],
                            drive1Protected = snap.getOrElse(4) { 0 } != 0,
                            drive2Protected = snap.getOrElse(5) { 0 } != 0,
                            side = snap.getOrElse(6) { -1 }.takeIf { it >= 0 }
                        )
                    )
                }
                delay(Pocket6502Constants.DISK_ACTIVITY_POLL_MS)
            }
        }
    }

    /**
     * START A PROGRAM: says "Starting …" at once, then waits for the bridge's
     * outcome (it gives up by itself after about 10 emulated seconds) and
     * logs it. No second toast: it could come well into the disk's intro,
     * and when the program can't be started the disk just boots normally.
     */
    fun watchAutoStart(target: AutoStart.Target) {
        autoStartJob?.cancel()
        autoStartJob = scope.launch {
            onNotice("Starting ${target.title}… (best effort)")
            while (alive()) {
                val result = AutoStart.Result.of(bridge.nativeGetAutoStartResult())
                if (result != AutoStart.Result.WAITING) {
                    Log.i(LOG_TAG, "start a program ${target.file}: $result")
                    break
                }
                delay(AUTO_START_POLL_MS)
            }
        }
    }

    /** Stops both; the drive lights go off. */
    fun stop() {
        autoStartJob?.cancel()
        diskActivityJob?.cancel()
        onDiskActivity(DiskActivityUi.IDLE)
    }

    private companion object {
        const val LOG_TAG = "MachinePolls"
        const val AUTO_START_POLL_MS = 250L
    }
}
