package com.rainbowdev.pocket.libretro

import android.graphics.Bitmap
import com.rainbowdev.pocket.core.FrameCopy
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey

/**
 * One engine process, as [LibretroEngine] needs it: it takes one game, and
 * ends when [close]d. Every call may come after the process has gone (a
 * core crash): results then say [LoadResult.Gone] and the like, the rest do
 * nothing, and [gone] is true. Frames come from memory both processes map,
 * so [copyFrame] and [lights] make no call across.
 */
interface EngineProcess {
    /** The process has died, by itself or after [close]. */
    val gone: Boolean

    fun load(load: GameLoad): LoadResult
    /** Starts the process's emulator thread; returns at once. */
    fun run()
    fun setPaused(paused: Boolean)
    /**
     * While paused, draws the picture again so a change to what the core
     * draws itself ([setOptions]: a crop, a palette) shows under a menu,
     * the machine put back as it was (lr_redraw_in_place): it doesn't move
     * on. Running, does nothing, as the next frame shows it.
     */
    fun drawWhilePaused()
    fun reset()
    fun setSpeedPercent(percent: Int)
    /** Loads run flat out while a [GameLoad.loadingLights] is on, or at the speed; off until it's called. */
    fun setFastLoading(on: Boolean)
    fun setVolume(percent: Int)
    fun setMuted(muted: Boolean)

    /** Puts [path] in the game's swappable unit. */
    fun insert(path: String): MediaResult
    fun eject(): MediaResult
    /** Presses the core's tape deck's [key]: refused when it has no deck, or no tape in it. */
    fun pressTapeKey(key: TapeKey): MediaResult
    /** The core's tape deck now, read between frames; null when it has none, no tape is in it, or the process has gone. */
    fun tapeDeck(): TapeDeckNow?
    /** Puts the cassette at [path] in the core's deck during play: refused when it has no deck or can't take it. */
    fun insertTape(path: String): MediaResult
    /** Takes the cassette out of the core's deck. */
    fun ejectTape(): MediaResult
    /** [read]'s drive reads its sector as given ([SectorRead]): refused when the core can't, or not for that drive's disk or sector. */
    fun readSectorAs(read: SectorRead): MediaResult
    fun saveState(path: String): SaveStateResult
    fun loadState(path: String): SaveStateResult
    /** [size] bytes from [address] in the core's memory map's address space [space] ("" for its unnamed one), read between frames; null when one isn't in the map. */
    fun readMemory(space: String, address: Long, size: Int): ByteArray?
    /** Changes core [options] during play, all or none; the core hears of them before its next frame. False, changing none, when the core lacks one. */
    fun setOptions(options: Map<String, String>): Boolean

    /** A RETROK key down or up. */
    fun key(code: Int, down: Boolean)
    /** [port]'s RetroPad buttons, bit n being RETRO_DEVICE_ID_JOYPAD_n. */
    fun joypad(port: Int, buttons: Int)
    /** Where [port]'s RetroPad's analog [stick] (RETRO_DEVICE_INDEX_ANALOG_LEFT or _RIGHT) is held: [x] across, [y] down, each -32768 to 32767. */
    fun analog(port: Int, stick: Int, x: Int, y: Int)
    /** The machine's mouse moved by [dx], [dy] since the last call, with [buttons] held (lr_host.h's LR_MOUSE_ bits). */
    fun mouse(dx: Int, dy: Int, buttons: Int)
    /** As [com.rainbowdev.pocket.core.PastePort]. */
    fun type(keys: ByteArray): Int
    fun cancelTyping()
    fun typingRemaining(): Int

    /** The newest frame, less [crop], into [bitmap]. */
    fun copyFrame(bitmap: Bitmap, crop: FrameCrop, force: Boolean): FrameCopy
    /** The newest frame, less [crop], as [com.rainbowdev.pocket.core.Engine.snapshotFrame]. */
    fun snapshotFrame(crop: FrameCrop): IntArray?
    /** The machine's lights now, bit n the core's LED n; from the frames' memory, as [copyFrame]. */
    fun lights(): Int
    /** Where the head of the core's [drive] (from 1) is now, from the frames' memory as [lights]; null when the core doesn't say. */
    fun head(drive: Int): DriveHead?

    /** Stops the game; the process ends by itself after. */
    fun close()
}

/** What an engine process loads. */
data class GameLoad(
    val coreLibrary: String,
    val game: LibretroGame,
    /** Where the core writes what it saves. */
    val saveFolder: String,
    val typing: TypingTable,
    /** As [LibretroMachine.loadingLights]. */
    val loadingLights: Set<Int> = emptySet()
) {
    init {
        require(loadingLights.all { it in 0 until MAX_LIGHTS }) { "the host keeps lights 0 to ${MAX_LIGHTS - 1}" }
    }

    /** [loadingLights] as the host takes them (lr_host.h): bit n for light n. */
    internal fun loadingLightsMask(): Int = loadingLights.fold(0) { mask, light -> mask or (1 shl light) }

    private companion object {
        const val MAX_LIGHTS = 32
    }
}

/**
 * Loads [load]'s game and readies it as it starts: the file put in once the
 * core has loaded ([MediaSwap.inAfterLoad]), then the sectors its drive
 * reads as given ([LibretroGame.sectorReads]), which are about the disk in
 * it. The app's start and the PC tests' start a game this one way.
 */
fun EngineProcess.loadReady(load: GameLoad): ReadyResult {
    when (val loaded = load(load)) {
        LoadResult.Loaded -> Unit
        is LoadResult.NotLoaded -> return ReadyResult.NotLoaded(loaded)
        LoadResult.Gone -> return ReadyResult.Gone
    }
    val steps = listOfNotNull(load.game.swap?.inAfterLoad?.let { path -> { insert(path) } }) +
        load.game.sectorReads.map { read -> { readSectorAs(read) } }
    for (step in steps) {
        when (val done = step()) {
            MediaResult.Done -> Unit
            is MediaResult.Refused -> return ReadyResult.Refused(done.reason)
            MediaResult.Gone -> return ReadyResult.Gone
        }
    }
    return ReadyResult.Ready
}

/** How [loadReady] went. */
sealed interface ReadyResult {
    data object Ready : ReadyResult
    data class NotLoaded(val result: LoadResult.NotLoaded) : ReadyResult
    /** Loaded, but the core refused what readies it, for [reason]. */
    data class Refused(val reason: String) : ReadyResult
    data object Gone : ReadyResult
}

sealed interface LoadResult {
    data object Loaded : LoadResult
    data class NotLoaded(val problem: LoadProblem, val detail: String) : LoadResult
    data object Gone : LoadResult
}

/** Why a game didn't load: lr_host.h's results. */
enum class LoadProblem {
    /** The core library couldn't be opened. */
    NO_CORE,
    /** It opened, but isn't a libretro core the host speaks to. */
    NOT_A_CORE,
    /** The game's file couldn't be read. */
    UNREADABLE,
    /** The core said no. */
    REFUSED,
    /** The memory the frames are shared through couldn't be made. */
    NO_FRAME_MEMORY
}

sealed interface MediaResult {
    data object Done : MediaResult
    data class Refused(val reason: String) : MediaResult
    data object Gone : MediaResult
}
