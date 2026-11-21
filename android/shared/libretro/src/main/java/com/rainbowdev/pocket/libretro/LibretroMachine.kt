package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.TextGrid
import com.rainbowdev.pocket.core.VideoModeChoice
import com.rainbowdev.pocket.core.fileExtension
import java.io.File

/**
 * What a family says about its libretro machines, for [LibretroEngine]
 * (SHARED_MODULES_DESIGN.md 9.10). Everything a core needs that's the
 * machine's own (its core, how a start becomes the core's game and its
 * keyboard) comes from here; the engine knows no machine.
 */
interface LibretroMachine {
    /** The core library's file name, packed in the family's app. */
    val coreLibrary: String
    /**
     * It wires what's in its models' control ports ([ports],
     * [com.rainbowdev.pocket.core.ControlPortWiring]), and their devices
     * read libretro's mouse; false when its models have none to choose.
     */
    val wiresControlPorts: Boolean get() = false
    /**
     * VIEW → BORDER; null when the core has no border to hide. The core
     * always draws its border, and hiding it crops each frame as the app
     * reads it: changing a core's options during play can restart its
     * machine, losing the game.
     */
    val border: ScreenBorder?
    /**
     * The slots each of the core's lights (libretro's LED numbers) is for:
     * a light shows on those of its slots with media in. Empty when the
     * core has no lights to show.
     */
    val lights: Map<Int, List<SlotId>>
    /**
     * The core's lights that are on while it loads from media (a tape's,
     * say): with SYS → FAST LOADING on, while one is, the machine runs as
     * fast as the device goes, silent, so no one waits through a load at
     * its own speed. Empty when none is a sure sign of loading; not empty
     * when its models load fast
     * ([com.rainbowdev.pocket.core.MachineModel.loadsFast]).
     */
    val loadingLights: Set<Int> get() = emptySet()
    /**
     * The core's reset starts what's in the drives now
     * ([com.rainbowdev.pocket.core.Capabilities.resetStartsMedia]). When it
     * doesn't (it starts the game's first media again), RESET and BOOT start
     * a new machine, and media the core can't change during play waits for
     * that start.
     */
    val resetStartsMedia: Boolean
    /**
     * The slots whose core takes a read-only file as write-protected media,
     * and reads that afresh each time the media goes in. WRITE PROTECT gives
     * the core a read-only copy of the working copy, which nothing writes to,
     * so nothing is lost. Empty when the core has no write protect.
     */
    val writeProtectable: Set<SlotId> get() = emptySet()
    /** INPUT → WORDS: the text on the machine's screen, read from its core's memory; null when the machine has none to read. */
    val textScreen: CoreTextScreen? get() = null
    /** The core's tape deck (pocket_libretro.h, from the app's patch to the core); null when it has none to hand over. */
    val tapeDeck: CoreTapeDeck? get() = null
    /** VIEW → VIDEO: how the core shows its models' colour modes; null when they have none. */
    val videoModes: CoreVideoModes? get() = null

    /**
     * How the core's joystick ports are wired with [ports] in them; with
     * null, before a start or on a model without control ports. Every
     * wiring sets the same options and has the same ports, so each
     * replaces the last.
     */
    fun ports(ports: ControlPorts?): CorePorts

    /** As [com.rainbowdev.pocket.core.Engine.speedLimits]. */
    fun speedLimits(model: MachineModel): IntRange
    /** The core's whole frame for [model], its border and all. */
    fun frameSize(model: MachineModel): FrameSize
    /** As [com.rainbowdev.pocket.core.Engine.pixelAspect]: what the core says of its pixels' shape for [model]. */
    fun pixelAspect(model: MachineModel): Float

    /**
     * The game [start] makes, any files it needs written in [folder] (empty,
     * and the engine's own); or why it can't start (a ROM that isn't there).
     * Its media are [coreFile]'s.
     */
    fun game(start: EngineStart, folder: File): GamePlan

    /**
     * The file the core is given for the working copy [path] in [slot], at
     * a start or a swap: [path] itself, or one the machine makes in [folder]
     * (the engine's own, emptied at each start) when its core can't open
     * [path] as it is. Throws [java.io.IOException] when it can't be made.
     */
    fun coreFile(slot: SlotId, path: String, folder: File): CoreFile = CoreFile(path)
}

/**
 * The file a core is given for media ([LibretroMachine.coreFile]): [path];
 * and, when it's write-protected whatever the user asks (a copy whose writes
 * would go nowhere), [staysProtected] says why.
 */
data class CoreFile(val path: String, val staysProtected: String? = null)

/** How a machine's joystick ports are wired to its core ([LibretroMachine.ports]). */
data class CorePorts(
    /** The core options that wire them: these are the ports' alone, never a game's ([LibretroGame.options]). */
    val options: Map<String, String>,
    /** The RetroPad each port's stick is, the first port first; null where no stick is in. */
    val joystickPads: List<Int?>,
    /** How many buttons the device taking the mouse has, which the core reads as libretro's mouse's; 0 with none. */
    val mouseButtons: Int = 0,
    /** The RetroPad the dial's device reads ([LibretroEngine]'s dial); null when nothing in takes the dial. */
    val dialPad: Int? = null
)

/**
 * A core's tape deck: the [slot] whose tapes it plays, and the [formats] (by
 * extension) that go into it during play, as a cassette does: recordings.
 * Anything else put in the slot waits for the next start.
 */
data class CoreTapeDeck(val slot: SlotId, val formats: Set<String>) {
    fun takes(path: String): Boolean = Packing.diskName(path)?.let { fileExtension(it) in formats } == true
}

/** How a core shows a machine's colour modes ([LibretroMachine.videoModes]): by its options, which it takes during play. */
fun interface CoreVideoModes {
    /** The core options that show [mode], one of [model]'s ([MachineModel.videoModes]); every mode sets the same ones. */
    fun options(model: MachineModel, mode: VideoModeChoice): Map<String, String>
}

/** The text on a machine's screen, as its core's memory has it ([LibretroMachine.textScreen]). */
fun interface CoreTextScreen {
    /** The text on screen now, placed in [area], where the machine's screen is in the picture; null when there's none. */
    fun read(memory: CoreMemory, area: ScreenArea): TextGrid?
}

/** The core's memory map ([EngineProcess.readMemory]): [size] bytes from [address] in [space], or null where it has none. */
fun interface CoreMemory {
    fun read(space: String, address: Long, size: Int): ByteArray?
}

/** Where the screen is inside the border of a core's frame. */
fun interface ScreenBorder {
    /** What hiding the border cuts off each edge of [model]'s frame ([LibretroMachine.frameSize]). */
    fun crop(model: MachineModel): FrameCrop
}

/** What a frame loses off each edge when it's read, in pixels (frame_buffer.h's fb_crop). */
data class FrameCrop(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    /** What's left of a [whole] frame. */
    fun of(whole: FrameSize) = FrameSize(whole.width - left - right, whole.height - top - bottom)

    /** Where what's left is in a [whole] frame, as fractions of it. */
    fun areaIn(whole: FrameSize) = ScreenArea(
        left.toFloat() / whole.width,
        top.toFloat() / whole.height,
        (whole.width - right).toFloat() / whole.width,
        (whole.height - bottom).toFloat() / whole.height
    )

    companion object {
        val NONE = FrameCrop(0, 0, 0, 0)
    }
}

/** What [LibretroMachine.game] made of a start. */
sealed interface GamePlan {
    /**
     * [game], typed on [keyboard]: the start's own, made from its ROMs; with
     * [typed], a command typed on it once the machine is ready ([TypedStart]).
     */
    data class Ready(val game: LibretroGame, val keyboard: CoreKeyboard, val typed: TypedStart? = null) : GamePlan
    data class CantStart(val problem: StartProblem) : GamePlan
}

/**
 * A command typed as a start's last step, as the player would type it: once
 * the machine's screen shows [waitFor] in any case (BASIC's READY), its [keys] (bytes
 * of the start's keyboard, [CoreKeyboard.typing]) are typed. Given up when
 * [waitFor] hasn't shown after [giveUpAfterMs] of the machine running.
 */
class TypedStart(val waitFor: String, val keys: ByteArray, val giveUpAfterMs: Long = GIVE_UP_AFTER_MS) {
    override fun toString(): String = "TypedStart(at \"$waitFor\", ${keys.size} keys)"

    companion object {
        /** Long enough for a disk to boot its DOS at the drive's own speed. */
        const val GIVE_UP_AFTER_MS = 60_000L
    }
}

/** A start's keyboard ([GamePlan.Ready]): how its bytes are typed, and what it is now. */
interface CoreKeyboard {
    /** How each byte its pastes give ([com.rainbowdev.pocket.core.KeyboardNow.paste]) is typed. */
    val typing: TypingTable

    /**
     * The keyboard now, read from the core's [memory] when it shows in it
     * (the C64's character set); null when it doesn't show now.
     */
    fun now(memory: CoreMemory): KeyboardNow?
}

/** A game as the core takes it. */
data class LibretroGame(
    /** The file the core loads. */
    val content: String,
    /** The core options it starts with. */
    val options: Map<String, String>,
    /** The ROMs and data the core reads. */
    val systemFolder: String,
    /** What the core can change during play; null when it can change nothing. */
    val swap: MediaSwap?,
    /** Sectors a drive reads as given from the start, its disk unchanged ([SectorRead]). */
    val sectorReads: List<SectorRead> = emptyList()
)

/**
 * The core's [drive] (1, the first) reads its [sector] as [bytes], the
 * sector's own size, until the disk is taken out or swapped; the disk
 * itself isn't changed, and a write to the sector ends it. A start has the
 * machine's DOS load another file than its own start-up file this way.
 */
class SectorRead(val drive: Int, val sector: Int, val bytes: ByteArray) {
    override fun equals(other: Any?): Boolean =
        other is SectorRead && other.drive == drive && other.sector == sector && other.bytes.contentEquals(bytes)

    override fun hashCode(): Int = (drive * 31 + sector) * 31 + bytes.contentHashCode()

    override fun toString(): String = "SectorRead(drive $drive, sector $sector, ${bytes.size} bytes)"
}

/**
 * The slot whose media the core changes during play, and the files
 * ([formats], by extension) it changes to. [inAfterLoad] is put in it once
 * the core has loaded, rather than given with the game: the core would start
 * it in place of what the game starts.
 */
data class MediaSwap(val slot: SlotId, val formats: Set<String>, val inAfterLoad: String? = null) {
    init {
        require(inAfterLoad == null || takes(inAfterLoad)) { "$inAfterLoad isn't one of slot ${slot.number}'s" }
    }

    fun takes(path: String): Boolean = Packing.diskName(path)?.let { fileExtension(it) in formats } == true
}
