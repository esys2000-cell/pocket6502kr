package com.pocket6502.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One drive's light on the drive pill. */
data class SlotActivity(
    /** What the drive is doing (DiskStatusCodes); 0: off. */
    val status: Int = 0,
    /** Write-protected (only ever true for a drive with a disk in it). */
    val writeProtected: Boolean = false
)

/** The drive pill: each drive's light, and where the active drive's head is. */
data class DiskActivityUi(
    val slots: Map<SlotId, SlotActivity> = emptyMap(),
    /** The drive whose head the track and side are for; null when none reported. */
    val active: SlotId? = null,
    val track: Int = 0,
    /** The active drive's head side on a two-sided 3.5" drive (0/1); null for a 5.25" one. */
    val side: Int? = null
) {
    fun of(drive: SlotId): SlotActivity = slots[drive] ?: SlotActivity()

    fun isProtected(drive: SlotId): Boolean = of(drive).writeProtected

    val anyProtected: Boolean get() = slots.values.any { it.writeProtected }

    fun withProtected(drive: SlotId, on: Boolean): DiskActivityUi =
        copy(slots = slots + (drive to of(drive).copy(writeProtected = on)))

    companion object {
        val IDLE = DiskActivityUi()

        /**
         * The engines' [MediaActivity.snapshot] array, whose
         * two drives are D1 and D2; null if it's too short to be one.
         */
        fun fromEngine(snap: IntArray): DiskActivityUi? {
            if (snap.size < 4) return null
            val d1 = AppleSlots.D1.id
            val d2 = AppleSlots.D2.id
            return DiskActivityUi(
                slots = mapOf(
                    d1 to SlotActivity(snap[0], snap.getOrElse(4) { 0 } != 0),
                    d2 to SlotActivity(snap[1], snap.getOrElse(5) { 0 } != 0)
                ),
                active = if (snap[2] == d2.number) d2 else d1,
                track = snap[3],
                side = snap.getOrElse(6) { -1 }.takeIf { it >= 0 }
            )
        }
    }
}

/**
 * What a running machine is asked again and again: the drive lights, and
 * how a START A PROGRAM is going. Polled off the main thread on [scope]: the
 * native calls briefly wait for the emulator lock, which a save/load state
 * can hold for a moment.
 */
class MachinePolls(
    private val engine: Engine,
    private val scope: CoroutineScope,
    private val alive: () -> Boolean,
    private val onDiskActivity: (DiskActivityUi) -> Unit,
    /** A toast over the game. */
    private val onNotice: (text: String) -> Unit,
    private val log: AppLog
) {
    private var diskActivityJob: Job? = null
    private var programStartJob: Job? = null

    /** Drive lights, until the machine stops. */
    fun startDiskActivity() {
        diskActivityJob?.cancel()
        diskActivityJob = scope.launch {
            while (alive()) {
                engine.capabilities.mediaActivity?.snapshot()?.let(DiskActivityUi::fromEngine)?.let(onDiskActivity)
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
    fun watchProgramStart(start: FamilyStart) {
        programStartJob?.cancel()
        programStartJob = scope.launch {
            onNotice("Starting ${start.title}… (best effort)")
            while (alive()) {
                val port = engine.capabilities.programStart
                val outcome = if (port == null) "no START A PROGRAM" else port.outcome()
                if (outcome != null) {
                    log.info("start a program $start: $outcome")
                    break
                }
                delay(AUTO_START_POLL_MS)
            }
        }
    }

    /** Stops both; the drive lights go off. */
    fun stop() {
        programStartJob?.cancel()
        diskActivityJob?.cancel()
        onDiskActivity(DiskActivityUi.IDLE)
    }

    private companion object {
        const val AUTO_START_POLL_MS = 250L
    }
}
