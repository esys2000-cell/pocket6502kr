package com.rainbowdev.pocket.commodore

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * C64 disk, tape and cartridge images made here, so the tests own their
 * content and need no games.
 */
object TestMedia {
    /**
     * A program to put on media: [name] as a directory shows it, and its `.prg`
     * ([TestPrograms]). On a disk, [petscii] is the name's bytes (by default
     * [name]'s, unshifted), and [type] its directory entry's type byte.
     */
    class Program(
        val name: String,
        val prg: ByteArray,
        val petscii: ByteArray = name.uppercase().toByteArray(Charsets.US_ASCII),
        val type: Int = CLOSED_PRG
    )

    /** A closed program's type byte; a sequential file's is $81, a deleted one's $00. */
    const val CLOSED_PRG = 0x82

    // ---- .d64: a 1541 disk of 35 tracks ----

    /** A disk named [name] with ID [id] (two characters), holding [programs] (eight to a directory sector, as the 1541 chains them). */
    fun d64(name: String, id: String, programs: List<Program>): ByteArray {
        require(id.length == 2) { "a disk ID is two characters" }
        require(programs.size <= 8 * DIRECTORY_SECTORS.size) { "a 1541 directory holds ${8 * DIRECTORY_SECTORS.size} files" }
        val image = ByteArray(sectorOffset(TRACKS + 1, 0))
        val used = (1..TRACKS).associateWith { mutableSetOf<Int>() }
        val free = sequence {
            for (track in 1..TRACKS) {
                if (track == DIRECTORY_TRACK) continue
                for (sector in 0 until sectorsIn(track)) yield(track to sector)
            }
        }.iterator()

        val entries = programs.map { program ->
            val chunks = program.prg.toList().chunked(254).ifEmpty { listOf(emptyList()) }
            val places = chunks.map { free.next() }
            chunks.zip(places).forEachIndexed { i, (chunk, place) ->
                val (track, sector) = place
                used.getValue(track) += sector
                val at = sectorOffset(track, sector)
                if (i + 1 < places.size) {
                    image[at] = places[i + 1].first.toByte()
                    image[at + 1] = places[i + 1].second.toByte()
                } else {
                    image[at] = 0
                    image[at + 1] = (chunk.size + 1).toByte()
                }
                chunk.forEachIndexed { j, b -> image[at + 2 + j] = b }
            }
            Triple(program, places.first(), chunks.size)
        }

        val sectors = DIRECTORY_SECTORS.take(maxOf(1, (entries.size + 7) / 8))
        used.getValue(DIRECTORY_TRACK) += listOf(0) + sectors
        sectors.forEachIndexed { i, sector ->
            val at = sectorOffset(DIRECTORY_TRACK, sector)
            val next = sectors.getOrNull(i + 1)
            image[at] = if (next != null) DIRECTORY_TRACK.toByte() else 0
            image[at + 1] = (next ?: 0xFF).toByte()
        }
        entries.forEachIndexed { i, (program, place, blocks) ->
            val at = sectorOffset(DIRECTORY_TRACK, sectors[i / 8]) + (i % 8) * 32
            image[at + 2] = program.type.toByte()
            image[at + 3] = place.first.toByte()
            image[at + 4] = place.second.toByte()
            padded(program.petscii, 16).copyInto(image, at + 5)
            image[at + 30] = (blocks and 0xFF).toByte()
            image[at + 31] = (blocks shr 8).toByte()
        }

        val bam = sectorOffset(DIRECTORY_TRACK, 0)
        byteArrayOf(DIRECTORY_TRACK.toByte(), 1, 0x41, 0).copyInto(image, bam)
        for (track in 1..TRACKS) {
            val freeSectors = (0 until sectorsIn(track)).filter { it !in used.getValue(track) }
            val bits = freeSectors.sumOf { 1 shl it }
            val at = bam + 4 * track
            image[at] = freeSectors.size.toByte()
            for (k in 0 until 3) image[at + 1 + k] = (bits shr (8 * k)).toByte()
        }
        padded(name.uppercase().toByteArray(Charsets.US_ASCII), 16).copyInto(image, bam + 0x90)
        (byteArrayOf(PAD, PAD) + id.uppercase().toByteArray(Charsets.US_ASCII) + PAD + "2A".toByteArray() +
            ByteArray(4) { PAD }).copyInto(image, bam + 0xA0)
        return image
    }

    private const val TRACKS = 35
    private const val DIRECTORY_TRACK = 18
    /** The 1541's order for directory sectors on track 18: three apart. */
    private val DIRECTORY_SECTORS = listOf(1, 4, 7, 10, 13, 16, 2, 5, 8, 11, 14, 17, 3, 6, 9, 12, 15, 18)

    private fun sectorsIn(track: Int) = when {
        track <= 17 -> 21
        track <= 24 -> 19
        track <= 30 -> 18
        else -> 17
    }

    private fun sectorOffset(track: Int, sector: Int) = ((1 until track).sumOf(::sectorsIn) + sector) * 256

    // ---- .nib: a 1541 disk as nibtools' nibread dumps it, raw GCR a track at a time ----

    /**
     * [d64]'s disk as a nibbler reads it off a real 1541 (nibtools' `.nib`,
     * read by its `read_nib`): the header `MNIB-1541-RAW`, then each track's
     * GCR as the drive writes it (sync, header block, gap, sync, data block,
     * gap, for each sector), one turn of the disk repeated to fill the
     * [NIB_TRACK] bytes a dump keeps of it.
     */
    fun nib(d64: ByteArray): ByteArray {
        val bam = sectorOffset(DIRECTORY_TRACK, 0)
        val id1 = d64[bam + 0xA2].toInt() and 0xFF
        val id2 = d64[bam + 0xA3].toInt() and 0xFF
        val out = ByteArrayOutputStream()
        val header = ByteArray(0x100)
        "MNIB-1541-RAW".toByteArray(Charsets.US_ASCII).copyInto(header)
        header[13] = NIB_VERSION
        for (track in 1..TRACKS) {
            header[0x10 + (track - 1) * 2] = (track * 2).toByte()
            header[0x11 + (track - 1) * 2] = densityOf(track).toByte()
        }
        out.write(header)
        for (track in 1..TRACKS) {
            val turn = ByteArrayOutputStream()
            for (sector in 0 until sectorsIn(track)) {
                turn.write(ByteArray(SYNC) { 0xFF.toByte() })
                turn.write(gcr(byteArrayOf(0x08, (sector xor track xor id1 xor id2).toByte(), sector.toByte(), track.toByte(),
                    id2.toByte(), id1.toByte(), 0x0F, 0x0F)))
                turn.write(ByteArray(HEADER_GAP) { GCR_GAP })
                turn.write(ByteArray(SYNC) { 0xFF.toByte() })
                val data = d64.copyOfRange(sectorOffset(track, sector), sectorOffset(track, sector) + 256)
                val sum = data.fold(0) { x, b -> x xor (b.toInt() and 0xFF) }
                turn.write(gcr(byteArrayOf(0x07) + data + byteArrayOf(sum.toByte(), 0, 0)))
                turn.write(ByteArray(SECTOR_GAP) { GCR_GAP })
            }
            // The rest of the turn is gap, as the drive leaves it.
            val one = turn.toByteArray().let { it + ByteArray(TRACK_BYTES[densityOf(track)] - it.size) { GCR_GAP } }
            out.write(ByteArray(NIB_TRACK) { one[it % one.size] })
        }
        return out.toByteArray()
    }

    /** Four bytes to five, each nibble its 5-bit GCR code, as the 1541 writes them. */
    private fun gcr(bytes: ByteArray): ByteArray {
        require(bytes.size % 4 == 0) { "GCR takes four bytes at a time" }
        val out = ByteArrayOutputStream()
        for (group in bytes.toList().chunked(4)) {
            var bits = 0L
            for (b in group) {
                val v = b.toInt() and 0xFF
                bits = (bits shl 10) or (GCR[v shr 4].toLong() shl 5) or GCR[v and 0x0F].toLong()
            }
            for (k in 4 downTo 0) out.write(((bits shr (8 * k)) and 0xFF).toInt())
        }
        return out.toByteArray()
    }

    /** The 1541's speed zone for [track]: 3 on the outer tracks, 0 on the inner ones. */
    private fun densityOf(track: Int) = when {
        track <= 17 -> 3
        track <= 24 -> 2
        track <= 30 -> 1
        else -> 0
    }

    /** nibtools' NIB_TRACK_LENGTH: what a dump keeps of each track, more than one turn. */
    private const val NIB_TRACK = 0x2000
    private const val NIB_VERSION: Byte = 3
    private const val SYNC = 5
    private const val HEADER_GAP = 9
    private const val SECTOR_GAP = 8
    /** A gap's byte, as the 1541 writes it between blocks. */
    private const val GCR_GAP: Byte = 0x55
    /** One turn of a track at each speed zone, in bytes (zone 0 to 3). */
    private val TRACK_BYTES = listOf(6_250, 6_666, 7_142, 7_692)
    private val GCR = intArrayOf(0x0A, 0x0B, 0x12, 0x13, 0x0E, 0x0F, 0x16, 0x17, 0x09, 0x19, 0x1A, 0x1B, 0x0D, 0x1D, 0x1E, 0x15)

    // ---- .zip: media the app unpacks for VICE ----

    /** A zip of [media] as [name], after a file that isn't media. */
    fun zip(name: String, media: ByteArray): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { z ->
            for ((entry, bytes) in listOf("readme.txt" to "hi".toByteArray(), name to media)) {
                z.putNextEntry(ZipEntry(entry))
                z.write(bytes)
                z.closeEntry()
            }
        }
    }.toByteArray()

    // ---- .t64: a tape archive, which VICE reads with no tape timing ----

    fun t64(program: Program): ByteArray {
        val (start, body) = split(program.prg)
        val out = little(64 + 32)
        out.put("C64S tape image file".toByteArray().copyOf(32))
        out.putShort(0x0101).putShort(1).putShort(1).putShort(0)
        out.put(spaced("TEST TAPE", 24))
        out.put(1).put(0x82.toByte()).putShort(start.toShort()).putShort((start + body.size).toShort())
        out.putShort(0).putInt(64 + 32).putInt(0)
        out.put(spaced(program.name, 16))
        return out.array() + body
    }

    // ---- .tap: a datasette recording, pulse by pulse as the KERNAL writes one ----
    // A byte a pulse: its length in C64 cycles / 8.

    /** [programs] one after another on the tape, as SAVE writes them: LOAD finds each in turn. */
    fun tap(vararg programs: Program): ByteArray {
        val pulses = programs.flatMap { program ->
            val (start, body) = split(program.prg)
            val header = ByteArray(TAPE_HEADER_SIZE) { ' '.code.toByte() }
            header[0] = TAPE_PROGRAM
            little(4).putShort(start.toShort()).putShort((start + body.size).toShort()).array().copyInto(header, 1)
            spaced(program.name, 16).copyInto(header, 5)
            tapeBlock(header, HEADER_LEADER) + tapeBlock(body, DATA_LEADER)
        }
        val out = ByteArrayOutputStream()
        out.write("C64-TAPE-RAW".toByteArray())
        out.write(byteArrayOf(1, 0, 0, 0))
        out.write(little(4).putInt(pulses.size).array())
        out.write(pulses.toByteArray())
        return out.toByteArray()
    }

    /** A byte's marker, its 8 bits from the lowest, then the odd parity bit. */
    private fun tapeByte(value: Int): List<Byte> {
        val pulses = mutableListOf(LONG, MEDIUM)
        var parity = 1
        for (i in 0 until 8) {
            val bit = (value shr i) and 1
            parity = parity xor bit
            pulses += if (bit == 1) listOf(MEDIUM, SHORT) else listOf(SHORT, MEDIUM)
        }
        pulses += if (parity == 1) listOf(MEDIUM, SHORT) else listOf(SHORT, MEDIUM)
        return pulses
    }

    /** A block's leader, then its two copies: a countdown, the data, an XOR checksum, the end-of-data marker. */
    private fun tapeBlock(data: ByteArray, leader: Int): List<Byte> {
        val checksum = data.fold(0) { sum, b -> sum xor (b.toInt() and 0xFF) }
        val pulses = MutableList(leader) { SHORT }
        for (first in listOf(true, false)) {
            val countdown = if (first) (0x89 downTo 0x81) else (0x09 downTo 0x01)
            for (b in countdown + data.map { it.toInt() and 0xFF } + checksum) pulses += tapeByte(b)
            pulses += listOf(LONG, SHORT)
            pulses += List(if (first) GAP else TRAILER) { SHORT }
        }
        return pulses
    }

    private const val SHORT: Byte = 0x30
    private const val MEDIUM: Byte = 0x42
    private const val LONG: Byte = 0x56
    /** Short pulses before a block: a header's, a program's. */
    private const val HEADER_LEADER = 0x6A00
    private const val DATA_LEADER = 0x1500
    /** Short pulses between a block's two copies, and after the second. */
    private const val GAP = 79
    private const val TRAILER = 78
    private const val TAPE_HEADER_SIZE = 192
    /** A header's type: a relocatable (BASIC) program. */
    private const val TAPE_PROGRAM: Byte = 1

    // ---- .crt: an 8K cartridge at $8000 that clears the screen and prints a text ----

    /**
     * A cartridge that prints [text] at power on. The KERNAL's reset jumps
     * to a cartridge before it sets anything up, so its code does what the
     * reset would have, then prints; then it stops, or with [startsBasic]
     * starts BASIC with the cartridge still in.
     */
    fun crt(text: String, startsBasic: Boolean = false): ByteArray {
        val rom = cartridgeRom(text, startsBasic)
        val header = ByteBuffer.allocate(0x40).order(ByteOrder.BIG_ENDIAN)
        header.put("C64 CARTRIDGE   ".toByteArray()).putInt(0x40).putShort(0x0100).putShort(0)
        header.put(0).put(1) // a normal 8K cartridge: EXROM 0, GAME 1
        header.position(0x20)
        header.put("TEST CARTRIDGE".toByteArray())
        val chip = ByteBuffer.allocate(0x10).order(ByteOrder.BIG_ENDIAN)
        chip.put("CHIP".toByteArray()).putInt(0x10 + rom.size).putShort(0).putShort(0)
        chip.putShort(ROM_LOW.toShort()).putShort(rom.size.toShort())
        return header.array() + chip.array() + rom
    }

    private fun cartridgeRom(text: String, startsBasic: Boolean): ByteArray {
        val start = ROM_LOW + 9 // after the two vectors and the CBM80 signature
        val setup = mutableListOf<Int>(0x78, 0xA2, 0xFF, 0x9A, 0xD8) // SEI; LDX #$FF; TXS; CLD
        for (routine in listOf(IOINIT, RAMTAS, RESTOR, CINT)) setup += listOf(0x20) + address(routine) // JSR
        setup += listOf(0x58, 0xA2, 0x00) // CLI; LDX #0
        val loop = start + setup.size
        val done = loop + 11
        val tail = if (startsBasic) {
            listOf(0x20) + address(BASIC_VECTORS) + 0x20 + address(BASIC_RAM) + // done: JSR; JSR
                listOf(0xA2, 0xFB, 0x9A, 0x4C) + address(BASIC_READY) // LDX #$FB; TXS; JMP
        } else {
            listOf(0x4C) + address(done) // done: JMP done
        }
        val message = done + tail.size
        val code = setup +
            (listOf(0xBD) + address(message)) + // loop: LDA message,X
            listOf(0xF0, done - (loop + 5)) + // BEQ done
            (listOf(0x20) + address(CHROUT)) + // JSR CHROUT
            listOf(0xE8, 0xD0, (loop - (loop + 11)) and 0xFF) + // INX; BNE loop
            tail
        check(start + code.size == message)
        val bytes = address(start) + address(start) + listOf(0xC3, 0xC2, 0xCD, 0x38, 0x30) + code +
            0x93 + text.uppercase().map { it.code } + 0
        return ByteArray(0x2000) { i -> (bytes.getOrElse(i) { 0xFF }).toByte() }
    }

    private fun address(value: Int) = listOf(value and 0xFF, value shr 8)

    private const val ROM_LOW = 0x8000
    private const val IOINIT = 0xFDA3
    private const val RAMTAS = 0xFD50
    private const val RESTOR = 0xFD15
    private const val CINT = 0xFF5B
    private const val CHROUT = 0xFFD2
    /** BASIC's cold start ($E394) without its banner: its vectors, its RAM, then READY. */
    private const val BASIC_VECTORS = 0xE453
    private const val BASIC_RAM = 0xE3BF
    private const val BASIC_READY = 0xE386

    // ---- names and words ----

    /** CBM DOS pads names with shifted spaces. */
    private const val PAD = 0xA0.toByte()

    private fun padded(name: ByteArray, length: Int): ByteArray = ByteArray(length) { name.getOrElse(it) { PAD } }

    private fun spaced(name: String, length: Int): ByteArray {
        val raw = name.uppercase().toByteArray(Charsets.US_ASCII).take(length)
        return ByteArray(length) { raw.getOrElse(it) { ' '.code.toByte() } }
    }

    /** A `.prg`'s load address, and the program after it. */
    private fun split(prg: ByteArray): Pair<Int, ByteArray> =
        ((prg[0].toInt() and 0xFF) or ((prg[1].toInt() and 0xFF) shl 8)) to prg.copyOfRange(2, prg.size)

    private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
}
