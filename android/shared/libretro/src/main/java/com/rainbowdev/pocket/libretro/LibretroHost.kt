package com.rainbowdev.pocket.libretro

/**
 * The host in the engine process (engine_jni.c): one core, one game, for
 * the life of the process. Only [LibretroService] calls it.
 */
internal object LibretroHost {
    init {
        System.loadLibrary("pocketlibretro")
    }

    /**
     * [typing] is the [TypingTable]'s strokes as key, modifier pairs;
     * [loadingLights], bit n for light n; [framePacing], [FramePacing.hostCode].
     */
    external fun nativeLoad(
        core: String,
        content: String,
        systemFolder: String,
        saveFolder: String,
        optionKeys: Array<String>,
        optionValues: Array<String>,
        typing: IntArray,
        loadingLights: Int,
        framePacing: Int
    ): Int
    external fun nativeLastMessage(): String
    /** The frames' shared memory, owned by the host until [nativeClose]; -1 before a load. */
    external fun nativeFramesFd(): Int
    external fun nativeFramesSize(): Long

    external fun nativeRun()
    external fun nativeSetPaused(paused: Boolean)
    external fun nativeSetSpeed(percent: Int)
    external fun nativeSetFastLoading(on: Boolean)
    external fun nativeSetVolume(percent: Int)
    external fun nativeSetMuted(muted: Boolean)
    external fun nativeReset()
    external fun nativeInsert(path: String): Int
    external fun nativeEject(): Int
    /** pocket_libretro.h's tape [key] ([HostCodes.tapeKey]); an lr_result. */
    external fun nativePressTapeKey(key: Int): Int
    /** The deck's motion and counter ([HostCodes.tapeDeck]); null when the core has no deck. */
    external fun nativeTapeDeck(): IntArray?
    /** Puts the cassette at [path] in the deck, during play; an lr_result. */
    external fun nativeInsertTape(path: String): Int
    external fun nativeEjectTape(): Int
    /** The core's [drive] reads its [sector] as [bytes] ([SectorRead]); an lr_result. */
    external fun nativeReadSectorAs(drive: Int, sector: Int, bytes: ByteArray): Int
    external fun nativeSaveState(path: String): Int
    external fun nativeLoadState(path: String): Int
    external fun nativeReadMemory(space: String, address: Long, size: Int): ByteArray?
    external fun nativeSetOptions(keys: Array<String>, values: Array<String>): Int
    external fun nativeKey(code: Int, down: Boolean)
    external fun nativeJoypad(port: Int, buttons: Int)
    external fun nativeAnalog(port: Int, stick: Int, x: Int, y: Int)
    external fun nativeMouse(dx: Int, dy: Int, buttons: Int)
    external fun nativeType(keys: ByteArray): Int
    external fun nativeCancelTyping()
    external fun nativeTypingRemaining(): Int
    external fun nativeClose()
}
