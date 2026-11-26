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
     * VIEW → BORDER: how the core's border is hidden ([CoreBorder]); null
     * when it has none to hide. The app crops each frame as it reads it,
     * never the core: changing a core's options during play can restart its
     * machine, and shows only once it draws again. Where the screen is
     * fixed, the machine says ([ScreenBorder]); where each game opens its
     * own, the core reports it frame by frame ([CoreReportsScreen]).
     */
    val border: CoreBorder?
    /**
     * The slots each of the core's lights (libretro's LED numbers) is for:
     * a light shows on those of its slots with media in. Empty when the
     * core has no lights to show.
     */
    val lights: Map<Int, List<SlotId>>
    /**
     * The slot each of the core's drives is, by the number its drive heads
     * have (pocket_libretro.h's POCKET_ENVIRONMENT_SET_DRIVE_HEADS, from 1):
     * the drive pill shows where the head is. Empty when the core doesn't say.
     */
    val heads: Map<Int, SlotId> get() = emptyMap()
    /**
     * How SYS → FAST LOADING speeds the core's loads, so no one waits through
     * one at the machine's own speed; null when it can't. Not null when its
     * models load fast ([com.rainbowdev.pocket.core.MachineModel.loadsFast]).
     */
    val fastLoading: CoreFastLoading? get() = null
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
     * The game [start] makes, any files it needs written in [folders]; or
     * why it can't start (a ROM that isn't there). Its media are
     * [coreFile]'s.
     */
    fun game(start: EngineStart, folders: CoreFolders): GamePlan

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

/** How a core's loads are sped up with SYS → FAST LOADING on ([LibretroMachine.fastLoading]). */
sealed interface CoreFastLoading {
    /**
     * While one of the core's [lights] is on (a tape's, a drive's), a sure
     * sign of a load, the host runs the machine as fast as the device goes,
     * silent.
     */
    data class FlatOutWhileLit(val lights: Set<Int>) : CoreFastLoading

    /**
     * The core's own fast media: [on] while FAST LOADING is, else [off] (the
     * same options), taken during play. The machine keeps its own speed, so
     * a game that runs its drive during play isn't sped up with it.
     */
    data class ByOptions(val on: Map<String, String>, val off: Map<String, String>) : CoreFastLoading {
        init {
            require(on.keys == off.keys) { "on and off set the same options" }
        }

        fun options(fast: Boolean): Map<String, String> = if (fast) on else off
    }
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

/**
 * The folders a start's files go in: [game], emptied for each start and the
 * engine's own, for what the start writes; and [saves], the core's save
 * folder, kept from start to start, where the core keeps its saves and
 * reads what the start leaves there for it.
 */
data class CoreFolders(val game: File, val saves: File)

/** How VIEW → BORDER hides a core's border ([LibretroMachine.border]). */
sealed interface CoreBorder

/** The host crops it: where the screen is inside the border of the core's frame. */
fun interface ScreenBorder : CoreBorder {
    /** What hiding the border cuts off each edge of [model]'s frame ([LibretroMachine.frameSize]). */
    fun crop(model: MachineModel): FrameCrop
}

/**
 * The host crops it, to where the core reports its screen is in each frame
 * (pocket_libretro.h's screen window: an Amiga's display window, which each
 * game opens as it likes), so frames change size from screen to screen.
 * The core always hands over its whole frame ([LibretroMachine.frameSize]),
 * so VIEW → BORDER changes nothing in it, and shows at once. The picture
 * area keeps the model's [hiddenScreen] shape whatever the screens are,
 * each frame fitting inside it by its own.
 */
class CoreReportsScreen(private val screen: (MachineModel) -> FrameSize) : CoreBorder {
    /** [model]'s standard screen: the picture area's size with the border hidden. */
    fun hiddenScreen(model: MachineModel): FrameSize = screen(model)
}

/** Where a drive's head is: its [track], in its machine's numbering, and its [side] on a two-sided drive (0 or 1), else null. */
data class DriveHead(val track: Int, val side: Int?)

/** What a frame is cut to when it's read (frame_buffer.h's fb_crop). */
sealed interface FrameCut {
    /** All but the machine's screen, as the core reported it for that frame ([CoreReportsScreen]); the whole frame when it didn't. */
    data object ToScreen : FrameCut
}

/** What a frame loses off each edge when it's read, in pixels. */
data class FrameCrop(val left: Int, val top: Int, val right: Int, val bottom: Int) : FrameCut {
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
    /** [game], typed on [keyboard]: the start's own, made from its ROMs. */
    data class Ready(val game: LibretroGame, val keyboard: CoreKeyboard) : GamePlan
    data class CantStart(val problem: StartProblem) : GamePlan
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
