package com.rainbowdev.pocket.libretro

import android.graphics.Bitmap
import com.rainbowdev.pocket.core.FrameCopy
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import java.util.concurrent.ConcurrentHashMap

/**
 * A pretend engine process: records what it's asked, answers as told, and
 * can [crash]. Made by [FakeProcessLauncher], which hears of its death.
 */
class FakeEngineProcess(private val onGone: () -> Unit, private val diesWhenClosed: Boolean) : EngineProcess {
    private val record = mutableListOf<String>()
    val calls: List<String> get() = synchronized(record) { record.toList() }

    var loadResult: LoadResult = LoadResult.Loaded
    var mediaResult: MediaResult = MediaResult.Done
    var stateResult: SaveStateResult = SaveStateResult.Done
    var typingRemaining = -1
    /** What [lights] answers. */
    @Volatile var lightsOn = 0
    /** What [head] answers, by the core's drive number. */
    val heads = ConcurrentHashMap<Int, DriveHead>()
    var lastLoad: GameLoad? = null
    /** The crop the last frame was read with. */
    @Volatile var lastCrop: FrameCrop? = null
    /** What [snapshotFrame] answers: width, height, then the pixels. */
    @Volatile var frame: IntArray? = null
    /** The core's memory map: each address space's bytes from address 0. */
    val memory = ConcurrentHashMap<String, ByteArray>()
    /** What [tapeDeck] answers: null for a core without a deck. */
    @Volatile var deck: TapeDeckNow? = null
    /** What [pressTapeKey] answers. */
    var tapeKeyResult: MediaResult = MediaResult.Done
    /** The options the core has, as [setOptions] finds them. */
    var coreOptions: Set<String> = emptySet()

    @Volatile override var gone = false
        private set

    /** The process dies by itself, as when its core crashes. */
    fun crash() = die()

    private fun die() {
        if (gone) return
        gone = true
        onGone()
    }

    private fun note(call: String) = synchronized(record) { record += call }

    override fun load(load: GameLoad): LoadResult {
        note("load")
        lastLoad = load
        return if (gone) LoadResult.Gone else loadResult
    }
    override fun run() = note("run")
    override fun setPaused(paused: Boolean) = note("paused=$paused")
    override fun drawWhilePaused() = note("draw while paused")
    override fun reset() = note("reset")
    override fun setSpeedPercent(percent: Int) = note("speed=$percent")
    override fun setFastLoading(on: Boolean) = note("fastLoading=$on")
    override fun setVolume(percent: Int) = note("volume=$percent")
    override fun setMuted(muted: Boolean) = note("muted=$muted")
    override fun insert(path: String): MediaResult = mediaResult.also { note("insert $path") }
    override fun eject(): MediaResult = mediaResult.also { note("eject") }
    override fun pressTapeKey(key: TapeKey): MediaResult = tapeKeyResult.also { note("tape $key") }
    override fun tapeDeck(): TapeDeckNow? = deck
    override fun insertTape(path: String): MediaResult = mediaResult.also { note("insertTape $path") }
    override fun ejectTape(): MediaResult = mediaResult.also { note("ejectTape") }
    override fun readSectorAs(read: SectorRead): MediaResult = mediaResult.also { note("readSectorAs ${read.drive} ${read.sector}") }
    override fun saveState(path: String): SaveStateResult = stateResult.also { note("save $path") }
    override fun loadState(path: String): SaveStateResult = stateResult.also { note("restore $path") }
    override fun readMemory(space: String, address: Long, size: Int): ByteArray? {
        val bytes = memory[space] ?: return null
        return if (address in 0..bytes.size - size.toLong()) bytes.copyOfRange(address.toInt(), address.toInt() + size) else null
    }
    override fun setOptions(options: Map<String, String>): Boolean =
        coreOptions.containsAll(options.keys).also { note("options $options") }
    override fun key(code: Int, down: Boolean) = note("key $code ${if (down) "down" else "up"}")
    override fun joypad(port: Int, buttons: Int) = note("joypad $port=$buttons")
    override fun analog(port: Int, stick: Int, x: Int, y: Int) = note("analog $port.$stick=$x,$y")
    override fun mouse(dx: Int, dy: Int, buttons: Int) = note("mouse $dx,$dy $buttons")
    override fun type(keys: ByteArray): Int = keys.size.also { note("type ${String(keys, Charsets.ISO_8859_1)}") }
    override fun cancelTyping() = note("cancel typing")
    override fun typingRemaining(): Int = typingRemaining
    override fun copyFrame(bitmap: Bitmap, crop: FrameCrop, force: Boolean): FrameCopy {
        lastCrop = crop
        return FrameCopy.NONE
    }
    override fun snapshotFrame(crop: FrameCrop): IntArray? {
        lastCrop = crop
        return frame
    }
    override fun lights(): Int = lightsOn
    override fun head(drive: Int): DriveHead? = heads[drive]
    override fun close() {
        note("close")
        if (diesWhenClosed) die()
    }
}

/**
 * Launches [FakeEngineProcess]es. [diesWhenClosed]: false for a process that
 * hangs instead of ending after its game is closed.
 */
class FakeProcessLauncher(var diesWhenClosed: Boolean = true) : ProcessLauncher {
    /** Every process launched, the newest last. */
    val launched = mutableListOf<FakeEngineProcess>()
    /** When false, the next launch fails. */
    var starts = true
    /** What the processes launched from now on answer to a load, and to media put in and taken out. */
    var loadResult: LoadResult = LoadResult.Loaded
    var mediaResult: MediaResult = MediaResult.Done

    override fun launch(onGone: () -> Unit): EngineProcess? {
        if (!starts) return null
        return FakeEngineProcess(onGone, diesWhenClosed).also {
            it.loadResult = loadResult
            it.mediaResult = mediaResult
            launched += it
        }
    }
}
