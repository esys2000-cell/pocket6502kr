package com.rainbowdev.pocket.atari

import java.io.ByteArrayOutputStream

/** Programs of the tests' own for the Atari, as the files the core loads. */
object AtariPrograms {
    /**
     * A DOS binary (.xex) that opens the screen editor, prints [line] and
     * waits: the OS's own CIO doing the printing, as a program would.
     */
    fun printing(line: String): ByteArray {
        require(line.all { it in ' '..'_' }) { "the line is upper-case ATASCII" }
        val editor = ORIGIN
        val message = editor + EDITOR.size
        val code = Code(message + line.length + 1).apply {
            cio(command = CLOSE)
            cio(command = OPEN, buffer = editor, aux1 = READ_WRITE)
            cio(command = PUT_CHARACTERS, buffer = message, length = line.length + 1)
            waitForever()
        }
        val data = EDITOR + line.toByteArray(Charsets.US_ASCII) + EOL + code.bytes()
        return xex(ORIGIN, data, run = code.origin)
    }

    /** A DOS binary: [data] loaded at [origin], then run from [run] (RUNAD). */
    private fun xex(origin: Int, data: ByteArray, run: Int): ByteArray = ByteArrayOutputStream().apply {
        word(0xFFFF)
        segment(origin, data)
        segment(RUNAD, byteArrayOf(run.toByte(), (run shr 8).toByte()))
    }.toByteArray()

    private fun ByteArrayOutputStream.segment(start: Int, data: ByteArray) {
        word(start)
        word(start + data.size - 1)
        write(data)
    }

    private fun ByteArrayOutputStream.word(value: Int) {
        write(value and 0xFF)
        write(value shr 8 and 0xFF)
    }

    /** 6502 code assembled at [origin], as few instructions as the tests need. */
    private class Code(val origin: Int) {
        private val out = ByteArrayOutputStream()
        private val here get() = origin + out.size()

        fun bytes(): ByteArray = out.toByteArray()

        /** Calls CIO for IOCB 0 (the screen editor's) with [command]. */
        fun cio(command: Int, buffer: Int? = null, length: Int? = null, aux1: Int? = null) {
            ldxImmediate(0)
            store(ICCOM, command)
            buffer?.let { store(ICBAL, it and 0xFF); store(ICBAH, it shr 8) }
            length?.let { store(ICBLL, it and 0xFF); store(ICBLH, it shr 8) }
            aux1?.let { store(ICAX1, it) }
            jsr(CIOV)
        }

        fun waitForever() = jmp(here)

        private fun store(address: Int, value: Int) {
            emit(0xA9, value)                       // LDA #value
            emit(0x8D, address and 0xFF, address shr 8) // STA address
        }

        private fun ldxImmediate(value: Int) = emit(0xA2, value)
        private fun jsr(address: Int) = emit(0x20, address and 0xFF, address shr 8)
        private fun jmp(address: Int) = emit(0x4C, address and 0xFF, address shr 8)
        private fun emit(vararg bytes: Int) = bytes.forEach { out.write(it) }
    }

    private const val ORIGIN = 0x2000
    /** ATASCII's end of line. */
    private const val EOL: Byte = 0x9B.toByte()
    private val EDITOR = "E:".toByteArray(Charsets.US_ASCII) + EOL

    // The OS's addresses (the Atari OS's equates).
    private const val RUNAD = 0x02E0
    private const val ICCOM = 0x0342
    private const val ICBAL = 0x0344
    private const val ICBAH = 0x0345
    private const val ICBLL = 0x0348
    private const val ICBLH = 0x0349
    private const val ICAX1 = 0x034A
    private const val CIOV = 0xE456

    // CIO's commands, and OPEN's aux1 for reading and writing.
    private const val OPEN = 0x03
    private const val PUT_CHARACTERS = 0x0B
    private const val CLOSE = 0x0C
    private const val READ_WRITE = 0x0C
}
