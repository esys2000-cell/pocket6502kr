package com.rainbowdev.pocket.atari

import java.io.ByteArrayOutputStream

/**
 * Programs of the tests' own for the Atari, as the files the core loads:
 * each opens the screen editor, prints a line and waits, the OS's own CIO
 * doing the printing, as a program would.
 */
object AtariPrograms {
    /** A DOS binary (.xex): loaded at [XEX_ORIGIN], run from its RUNAD. */
    fun xex(line: String): ByteArray {
        val printer = printer(line, XEX_ORIGIN)
        return ByteArrayOutputStream().apply {
            word(0xFFFF)
            segment(XEX_ORIGIN, printer.bytes)
            segment(RUNAD, little(printer.entry))
        }.toByteArray()
    }

    /**
     * A DOS binary (.xex) that prints [line], then copies [CONSOL] (the
     * console keys, a register the core's RAM doesn't show) to [CONSOL_SEEN]
     * for ever, for a test to read. STICK0, STRIG0 and CH are the OS's own
     * copies in RAM already.
     */
    fun watcher(line: String): ByteArray {
        val printer = printer(line, XEX_ORIGIN) {
            val loop = here
            copy(CONSOL, CONSOL_SEEN)
            jmp(loop)
        }
        return ByteArrayOutputStream().apply {
            word(0xFFFF)
            segment(XEX_ORIGIN, printer.bytes)
            segment(RUNAD, little(printer.entry))
        }.toByteArray()
    }

    /**
     * A DOS binary (.xex) that reads [length] bytes of [file] ("D:NOTE.TXT")
     * through DOS's D: and prints them: without DOS in, the Atari has no D:
     * to open, and nothing prints.
     */
    fun dosReader(file: String, length: Int): ByteArray {
        val editor = XEX_ORIGIN
        val name = editor + EDITOR.size
        val buffer = name + file.length + 1
        val code = Code(buffer + length).apply {
            cio(command = CLOSE)
            cio(command = OPEN, buffer = editor, aux1 = READ_WRITE)
            cio(command = CLOSE, iocb = 1)
            cio(command = OPEN, buffer = name, aux1 = READ, iocb = 1)
            cio(command = GET_CHARACTERS, buffer = buffer, length = length, iocb = 1)
            cio(command = PUT_CHARACTERS, buffer = buffer, length = length)
            waitForever()
        }
        return ByteArrayOutputStream().apply {
            word(0xFFFF)
            segment(XEX_ORIGIN, EDITOR + file.toByteArray(Charsets.US_ASCII) + EOL + ByteArray(length) + code.bytes())
            segment(RUNAD, little(code.origin))
        }.toByteArray()
    }

    /**
     * An Atari BASIC program as BASIC's SAVE writes it (a .BAS file): the
     * one line `10 PRINT "[line]"`, no variables. The header's seven words
     * are BASIC's pointers less LOMEM: the variable name table (one empty
     * name's end byte), the variable value table (none), the statements,
     * then the direct-mode line 32768 (END) that SAVE writes last.
     */
    fun basic(line: String): ByteArray {
        require(line.all { it in ' '..'_' && it != '"' }) { "the line is upper-case ATASCII, no quotes" }
        val text = line.toByteArray(Charsets.US_ASCII)
        val statementLength = 3 + 1 + 1 + 1 + 1 + text.size + 1
        val statement = byteArrayOf(10, 0, statementLength.toByte(), statementLength.toByte(), BASIC_PRINT, BASIC_STRING, text.size.toByte()) +
            text + BASIC_EOL
        val direct = byteArrayOf(0x00, 0x80.toByte(), 6, 6, BASIC_END, BASIC_EOL)
        val names = byteArrayOf(0)
        val vntp = BASIC_TABLES
        val vntd = vntp
        val vvtp = vntd + names.size
        val stmtab = vvtp
        val stmcrp = stmtab + statement.size
        val starp = stmcrp + direct.size
        return ByteArrayOutputStream().apply {
            listOf(0, vntp, vntd, vvtp, stmtab, stmcrp, starp).forEach { word(it) }
            write(names)
            write(statement)
            write(direct)
        }.toByteArray()
    }

    /**
     * A pretend DOS.SYS, for a disk that's read, not booted: [at] bytes, then
     * the name of the file DOS 2 loads once booted ([name], "D1:AUTORUN.SYS")
     * and its end of line, then more (DOS 2's file sectors hold 125 bytes each).
     */
    fun dosSys(at: Int = 10, name: String = "D1:AUTORUN.SYS"): ByteArray =
        ByteArray(at) { 0xEA.toByte() } + name.toByteArray(Charsets.US_ASCII) + EOL + ByteArray(40) { 0x60 }

    /** A single-density disk (.atr) the OS boots: the program in its boot sectors. */
    fun bootDisk(line: String): ByteArray {
        val sectors = boot(line, SECTOR).asList().chunked(SECTOR)
        val disk = ByteArray(DISK_SECTORS * SECTOR)
        sectors.forEachIndexed { i, sector -> sector.toByteArray().copyInto(disk, i * SECTOR) }
        val paragraphs = disk.size / 16
        val header = ByteArray(16).also {
            little(ATR_MAGIC).copyInto(it, 0)
            little(paragraphs and 0xFFFF).copyInto(it, 2)
            little(SECTOR).copyInto(it, 4)
            it[6] = (paragraphs shr 16).toByte()
        }
        return header + disk
    }

    /**
     * A 720-sector DOS 2 disk (.atr) holding [files] (name as DOS shows it,
     * "HELLO.COM", and bytes): DOS 2's VTOC and directory, each file a chain
     * of [sectorSize]-byte sectors from sector 4, as DOS writes them; with
     * [wideLinks], MyDOS's 16-bit links instead of the file's number. No
     * DOS.SYS unless given: the disk is read, not booted. With [boot] (a
     * DOS disk's first three sectors) and DOS.SYS first in [files], it boots
     * that DOS, whose boot sectors load DOS.SYS from sector 4.
     */
    fun dosDisk(
        files: List<Pair<String, ByteArray>>,
        sectorSize: Int = SECTOR,
        wideLinks: Boolean = false,
        boot: ByteArray? = null
    ): ByteArray {
        val sectors = arrayOfNulls<ByteArray>(DISK_SECTORS + 1)
        fun blank(n: Int) = ByteArray(if (n <= 3) SECTOR else sectorSize)
        boot?.let { bytes -> for (n in 1..3) sectors[n] = bytes.copyOfRange((n - 1) * SECTOR, n * SECTOR) }
        sectors[VTOC] = blank(VTOC).also { it[0] = DOS2_VTOC.toByte() }
        var free = FIRST_FILE_SECTOR
        files.forEachIndexed { number, (name, bytes) ->
            val perSector = sectorSize - 3
            val chunks = bytes.asList().chunked(perSector).ifEmpty { listOf(emptyList()) }
            val first = free
            chunks.forEachIndexed { i, chunk ->
                val here = free
                free = (free + 1).let { if (it in VTOC..LAST_DIRECTORY) LAST_DIRECTORY + 1 else it }
                val next = if (i == chunks.lastIndex) 0 else free
                sectors[here] = blank(here).also { s ->
                    chunk.toByteArray().copyInto(s)
                    s[sectorSize - 3] = (if (wideLinks) next shr 8 else (number shl 2) or (next shr 8)).toByte()
                    s[sectorSize - 2] = next.toByte()
                    s[sectorSize - 1] = chunk.size.toByte()
                }
            }
            val directory = sectors.getOrNull(FIRST_DIRECTORY + number / 8) ?: blank(FIRST_DIRECTORY).also { sectors[FIRST_DIRECTORY + number / 8] = it }
            val at = (number % 8) * 16
            directory[at] = (DOS2_IN_USE or (if (wideLinks) DOS_WIDE_LINKS else 0)).toByte()
            little(chunks.size).copyInto(directory, at + 1)
            little(first).copyInto(directory, at + 3)
            val (stem, extension) = name.split('.').let { it[0] to it.getOrElse(1) { "" } }
            stem.padEnd(8).toByteArray(Charsets.US_ASCII).copyInto(directory, at + 5)
            extension.padEnd(3).toByteArray(Charsets.US_ASCII).copyInto(directory, at + 13)
        }
        val body = ByteArrayOutputStream()
        for (n in 1..DISK_SECTORS) body.write(sectors[n] ?: blank(n))
        val paragraphs = body.size() / 16
        val header = ByteArray(16).also {
            little(ATR_MAGIC).copyInto(it, 0)
            little(paragraphs and 0xFFFF).copyInto(it, 2)
            little(sectorSize).copyInto(it, 4)
            it[6] = (paragraphs shr 16).toByte()
        }
        return header + body.toByteArray()
    }

    /**
     * [atr] packed as DiskComm does (.dcm), in [passes] passes: blank sectors
     * skipped, the others in groups of neighbours, each coded as the one
     * before it (SAME) or whole (WHOLE). The other codings are the tests'
     * own to build.
     */
    fun dcm(atr: ByteArray, passes: Int = 1): ByteArray {
        val sectorSize = (atr[4].toInt() and 0xFF) or ((atr[5].toInt() and 0xFF) shl 8)
        val sectors = mutableListOf<ByteArray>()
        var at = 16
        while (at < atr.size) {
            val size = if (sectors.size < 3) SECTOR else sectorSize
            sectors += atr.copyOfRange(at, at + size).copyOf(sectorSize)
            at += size
        }
        val perPass = (sectors.size + passes - 1) / passes
        return ByteArrayOutputStream().apply {
            for (pass in 0 until passes) {
                val last = pass == passes - 1
                write(DCM_ARCHIVE)
                write((if (sectorSize == SECTOR) 0x00 else 0x20) or (pass + 1) or (if (last) 0x80 else 0))
                // Groups of neighbouring sectors that aren't blank, by index.
                val groups = (pass * perPass until minOf(sectors.size, (pass + 1) * perPass))
                    .filter { i -> sectors[i].any { it != 0.toByte() } }
                    .fold(mutableListOf<MutableList<Int>>()) { runs, i ->
                        runs.apply { if (lastOrNull()?.last() == i - 1) last().add(i) else add(mutableListOf(i)) }
                    }
                var before = ByteArray(sectorSize)
                for ((g, group) in groups.withIndex()) {
                    word(group.first() + 1)
                    for ((k, i) in group.withIndex()) {
                        // The next sector's coding follows, but after a group's last a sector number does,
                        // and after the pass's last sector its end.
                        val followed = k < group.lastIndex || g == groups.lastIndex
                        val same = sectors[i].contentEquals(before)
                        write((if (followed) 0x80 else 0) or (if (same) DCM_SAME else DCM_WHOLE))
                        if (!same) write(sectors[i])
                        before = sectors[i]
                    }
                }
                if (groups.isEmpty()) word(0)
                write(DCM_END_OF_PASS)
            }
        }.toByteArray()
    }

    /** A tape (.cas) the OS boots with START held: the program in its first records. */
    fun bootTape(line: String): ByteArray = ByteArrayOutputStream().apply {
        chunk("FUJI", 0, ByteArray(0))
        chunk("baud", BAUD, ByteArray(0))
        boot(line, RECORD).asList().chunked(RECORD).forEachIndexed { i, data ->
            chunk("data", if (i == 0) LEADER_MS else GAP_MS, record(FULL_RECORD, data.toByteArray()))
        }
        chunk("data", GAP_MS, record(END_OF_FILE, ByteArray(RECORD)))
    }.toByteArray()

    /** A standard 8K cartridge (.car, type 1) at $A000 that starts without booting a disk. */
    fun cartridge(line: String): ByteArray {
        val rom = cartridgeRom(line)
        val checksum = rom.sumOf { it.toInt() and 0xFF }
        return "CART".toByteArray(Charsets.US_ASCII) + big(CART_STANDARD_8K) + big(checksum) + ByteArray(4) + rom
    }

    /**
     * A raw cartridge image (.rom) of [kilobytes], with no header to say its
     * type: [cartridge]'s 8K at its end, so a standard cartridge of that size
     * has it at $A000, empty before.
     */
    fun rawCartridge(line: String, kilobytes: Int): ByteArray {
        require(kilobytes * 1024 >= CART_SIZE) { "the program takes 8K" }
        return ByteArray(kilobytes * 1024 - CART_SIZE) + cartridgeRom(line)
    }

    /** The 8K at $A000: the program, then the trailer the OS looks for, starting it without a disk boot. */
    private fun cartridgeRom(line: String): ByteArray {
        val printer = printer(line, CART_ORIGIN)
        val rom = ByteArray(CART_SIZE)
        printer.bytes.copyInto(rom)
        val trailer = CART_SIZE - 6
        little(printer.entry).copyInto(rom, trailer)
        rom[trailer + 2] = 0                           // a cartridge is present
        rom[trailer + 3] = CART_START_NO_BOOT.toByte()
        little(printer.entry).copyInto(rom, trailer + 4) // init: never returned from
        return rom
    }

    /** The program laid out at [origin]: the device's name, the line, then the code from [Printer.entry]. */
    private fun printer(line: String, origin: Int, then: Code.() -> Unit = { waitForever() }): Printer {
        require(line.all { it in ' '..'_' }) { "the line is upper-case ATASCII" }
        val editor = origin
        val message = editor + EDITOR.size
        val code = Code(message + line.length + 1).apply {
            cio(command = CLOSE)
            cio(command = OPEN, buffer = editor, aux1 = READ_WRITE)
            cio(command = PUT_CHARACTERS, buffer = message, length = line.length + 1)
            then()
        }
        return Printer(EDITOR + line.toByteArray(Charsets.US_ASCII) + EOL + code.bytes(), code.origin)
    }

    /**
     * The OS's boot layout, for disks and tapes alike, in [unit]-byte
     * sectors or records from [BOOT_ORIGIN]: flags, how many units, where
     * they load, the init address (DOSINI or CASINI), then at the sixth
     * byte the code the OS calls, a jump to the program.
     */
    private fun boot(line: String, unit: Int): ByteArray {
        val printer = printer(line, BOOT_ORIGIN + BOOT_HEADER + JMP_SIZE)
        val length = BOOT_HEADER + JMP_SIZE + printer.bytes.size
        val units = (length + unit - 1) / unit
        val header = byteArrayOf(0, units.toByte()) + little(BOOT_ORIGIN) + little(printer.entry)
        val jump = Code(BOOT_ORIGIN + BOOT_HEADER).apply { jmp(printer.entry) }.bytes()
        return (header + jump + printer.bytes).copyOf(units * unit)
    }

    /** A tape record as the OS reads it: the speed bytes, its control byte, the data, a checksum. */
    private fun record(control: Int, data: ByteArray): ByteArray {
        val body = byteArrayOf(0x55, 0x55, control.toByte()) + data
        var sum = 0
        for (byte in body) {
            sum += byte.toInt() and 0xFF
            if (sum > 0xFF) sum -= 0xFF
        }
        return body + sum.toByte()
    }

    private fun ByteArrayOutputStream.chunk(type: String, aux: Int, data: ByteArray) {
        write(type.toByteArray(Charsets.US_ASCII))
        write(little(data.size))
        write(little(aux))
        write(data)
    }

    private fun ByteArrayOutputStream.segment(start: Int, data: ByteArray) {
        word(start)
        word(start + data.size - 1)
        write(data)
    }

    private fun ByteArrayOutputStream.word(value: Int) = write(little(value))

    private fun little(value: Int) = byteArrayOf(value.toByte(), (value shr 8).toByte())
    private fun big(value: Int) = byteArrayOf((value shr 24).toByte(), (value shr 16).toByte(), (value shr 8).toByte(), value.toByte())

    /** A program's bytes, as loaded at the address it was laid out for, and where it starts. */
    private class Printer(val bytes: ByteArray, val entry: Int)

    /** 6502 code assembled at [origin], as few instructions as the tests need. */
    private class Code(val origin: Int) {
        private val out = ByteArrayOutputStream()
        /** Where the next instruction goes. */
        val here get() = origin + out.size()

        fun bytes(): ByteArray = out.toByteArray()

        /** Calls CIO for [iocb] (0, the screen editor's, unless told) with [command]. */
        fun cio(command: Int, buffer: Int? = null, length: Int? = null, aux1: Int? = null, iocb: Int = 0) {
            emit(0xA2, iocb * IOCB_SIZE)                // LDX #iocb
            store(ICCOM, command)
            buffer?.let { store(ICBAL, it and 0xFF); store(ICBAH, it shr 8) }
            length?.let { store(ICBLL, it and 0xFF); store(ICBLH, it shr 8) }
            aux1?.let { store(ICAX1, it) }
            emit(0x20, CIOV and 0xFF, CIOV shr 8)       // JSR CIOV
        }

        fun waitForever() = jmp(here)

        fun jmp(address: Int) = emit(0x4C, address and 0xFF, address shr 8)

        /** The byte at [from] to [to]. */
        fun copy(from: Int, to: Int) {
            emit(0xAD, from and 0xFF, from shr 8)       // LDA from
            emit(0x8D, to and 0xFF, to shr 8)           // STA to
        }

        /** [value] into IOCB 0's [address] in the IOCB that X picks. */
        private fun store(address: Int, value: Int) {
            emit(0xA9, value)                           // LDA #value
            emit(0x9D, address and 0xFF, address shr 8) // STA address,X
        }

        private fun emit(vararg bytes: Int) = bytes.forEach { out.write(it) }
    }

    /** ATASCII's end of line. */
    private const val EOL: Byte = 0x9B.toByte()
    private val EDITOR = "E:".toByteArray(Charsets.US_ASCII) + EOL

    private const val XEX_ORIGIN = 0x2000
    private const val BOOT_ORIGIN = 0x0700
    private const val BOOT_HEADER = 6
    private const val JMP_SIZE = 3

    // A single-density disk: 720 sectors of 128 bytes, behind the .atr header's magic.
    private const val ATR_MAGIC = 0x0296
    private const val SECTOR = 128
    private const val DISK_SECTORS = 720

    // DOS 2's layout: files from sector 4, the VTOC at 360, the directory after it.
    private const val FIRST_FILE_SECTOR = 4
    private const val VTOC = 360
    private const val FIRST_DIRECTORY = 361
    private const val LAST_DIRECTORY = 368
    private const val DOS2_VTOC = 2
    private const val DOS2_IN_USE = 0x42
    private const val DOS_WIDE_LINKS = 0x04
    /** A DiskComm archive's first byte, and the codings the packer uses: a sector as the one before, whole, and a pass's end. */
    private const val DCM_ARCHIVE = 0xFA
    private const val DCM_SAME = 0x46
    private const val DCM_WHOLE = 0x47
    private const val DCM_END_OF_PASS = 0x45

    // A tape at 600 baud: records of 128 bytes after a leader, full ones and then the end.
    // The leader is as long as the OS writes one: it waits through most of it
    // before listening, counting frames, so longer on a PAL Atari.
    private const val BAUD = 600
    private const val RECORD = 128
    private const val LEADER_MS = 19_200
    private const val GAP_MS = 250
    private const val FULL_RECORD = 0xFC
    private const val END_OF_FILE = 0xFE

    // The .car header's type for a standard 8K cartridge; its trailer's flag to start without a disk boot.
    private const val CART_STANDARD_8K = 1
    private const val CART_ORIGIN = 0xA000
    private const val CART_SIZE = 0x2000
    private const val CART_START_NO_BOOT = 0x04

    // The OS's addresses (the Atari OS's equates).
    /** Where [watcher] keeps CONSOL: page 6, which the OS leaves to programs. */
    const val CONSOL_SEEN = 0x0600
    /** GTIA's console keys: bit 0 START, 1 SELECT, 2 OPTION, each 0 while held. */
    private const val CONSOL = 0xD01F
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
    private const val READ = 0x04
    private const val GET_CHARACTERS = 0x07
    private const val IOCB_SIZE = 0x10

    // Atari BASIC's tokens: PRINT and END, a string constant, a line's end; its tables after the SAVEd header.
    private const val BASIC_PRINT: Byte = 0x20
    private const val BASIC_END: Byte = 0x15
    private const val BASIC_STRING: Byte = 0x0F
    private const val BASIC_EOL: Byte = 0x16
    private const val BASIC_TABLES = 0x0100
}
