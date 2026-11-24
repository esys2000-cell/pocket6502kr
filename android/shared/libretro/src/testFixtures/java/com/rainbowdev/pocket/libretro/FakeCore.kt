package com.rainbowdev.pocket.libretro

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The host's pretend core (src/test/native/fake_core.h), for the tests that run it: on the phone, and on the PC. */
object FakeCore {
    const val LIBRARY = "libfake_libretro.so"
    const val WIDTH = 16
    const val HEIGHT = 8
    const val PIXEL_ASPECT = 1.5
    /** Frames a second at 100 %. */
    const val FPS = 50
    const val OPTION = "fake_colour"
    const val DRIVE_LIGHT = 1
    /** A file of this name, put in, crashes it. */
    const val CRASH = "crash"
    /** Its memory map's "IO" address space: [IO_SIZE] bytes from [IO_START], each [ioByte]. */
    const val IO_START = 0xD000L
    const val IO_SIZE = 0x10
    fun ioByte(index: Int): Byte = (0x40 + index).toByte()

    /** Its pixel: its frame's number (12 bits) above its place in the picture. */
    fun place(pixel: Int) = pixel and 0xFFF
    fun frameNumber(pixel: Int) = (pixel ushr 12) and 0xFFF

    /** Its RAM (fake_core.h's fake_ram), from RAM itself or a save state. */
    class Ram(bytes: ByteArray) {
        private val ram = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val frames = ram.getInt(0)
        val resets = ram.getInt(4)
        fun joypad(port: Int) = ram.getShort(24 + 2 * port).toInt() and 0xFFFF
        val option = String(bytes, 32, 16, Charsets.US_ASCII).substringBefore('\u0000')
        /** The keys it was given, as RETROK code and down, oldest first. */
        val keys = List(ram.getInt(48)) { i ->
            (ram.getShort(52 + 8 * i).toInt() and 0xFFFF) to (bytes[54 + 8 * i] != 0.toByte())
        }
        /** The frame each of [keys] arrived before. */
        val keyFrames = List(keys.size) { i -> ram.getInt(56 + 8 * i) }
        /** The mouse buttons read on the last frame on [port] (0 or 1), as lr_host.h's LR_MOUSE_ bits. */
        fun mouseButtons(port: Int) = ram.get(MOUSE + 8 + port).toInt()
        /** Every mouse move read on [port] since the game loaded, across and down. */
        fun mouseMoved(port: Int) = ram.getInt(MOUSE + 12 + 4 * port) to ram.getInt(MOUSE + 20 + 4 * port)
        /** Where [port]'s analog [stick] was on the last frame, across and down. */
        fun analog(port: Int, stick: Int) = (MOUSE + 28 + 8 * port + 4 * stick).let { at -> ram.getShort(at).toInt() to ram.getShort(at + 2).toInt() }
        /** The frames on which the host said it was fast-forwarding. */
        val framesFastForwarded = ram.getInt(FAST_FORWARDED)

        private companion object {
            const val MAX_KEYS = 64
            const val MOUSE = 52 + 8 * MAX_KEYS
            /** fake_core.h's FAKE_RAM_FAST_FORWARDED, which fake_core.c checks against the struct. */
            const val FAST_FORWARDED = 884
        }
    }
}

/** [probe]'s first answer that isn't null, asked every 20 ms; fails after [timeoutMs]. */
fun <T : Any> eventually(timeoutMs: Long = 5_000, probe: () -> T?): T {
    val until = System.currentTimeMillis() + timeoutMs
    while (true) {
        probe()?.let { return it }
        check(System.currentTimeMillis() < until) { "not within $timeoutMs ms" }
        Thread.sleep(20)
    }
}
