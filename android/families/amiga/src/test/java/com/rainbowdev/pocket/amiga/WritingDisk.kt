package com.rainbowdev.pocket.amiga

import java.nio.ByteBuffer

/**
 * A blank double-density floppy whose boot block saves to the disk as a
 * game does: through Kickstart's own trackdisk.device (the request
 * Kickstart hands a boot block in A1), it writes [PATTERN] to [SECTOR],
 * flushes the track (CMD_UPDATE), stops the motor, and leaves what the
 * Amiga was told in memory: trackdisk's error for the write at
 * [WRITE_ERROR], for the flush a byte on, and [DONE] at [DONE_AT] (the
 * 68000's unused exception vectors). 0 is written; 28 is TDERR_WriteProt.
 */
internal object WritingDisk {
    const val SECTOR = 2
    const val SECTOR_BYTES = 512
    val PATTERN: ByteArray = "POCKET6502 FLOPPY WRITE TEST ".repeat(20).toByteArray(Charsets.US_ASCII).copyOf(SECTOR_BYTES)
    const val DONE_AT = 0xF0L
    const val DONE = 0x444F4E45L // "DONE"
    const val WRITE_ERROR = 0xF4L
    const val WRITE_PROTECTED = 28

    /** The code; the hand assembly beside each instruction. */
    private val CODE = BootDisk.hex(
        "2A49",             // move.l  a1,a5               the IOStdReq
        "41FA0000",         // lea     PATTERN(pc),a0      (its offset set in adf())
        "2B480028",         // move.l  a0,40(a5)           io_Data
        "2B7C000002000024", // move.l  #512,36(a5)         io_Length
        "2B7C00000400002C", // move.l  #1024,44(a5)        io_Offset: sector 2
        "3B7C0003001C",     // move.w  #CMD_WRITE,28(a5)
        "224D", "4EAEFE38", // move.l  a5,a1 / jsr DoIO(a6)
        "11ED001F00F4",     // move.b  31(a5),$f4.w        io_Error
        "3B7C0004001C",     // move.w  #CMD_UPDATE,28(a5)
        "224D", "4EAEFE38",
        "11ED001F00F5",     // move.b  31(a5),$f5.w
        "3B7C0009001C",     // move.w  #TD_MOTOR,28(a5)
        "42AD0024",         // clr.l   36(a5)              off
        "224D", "4EAEFE38",
        "21FC444F4E4500F0", // move.l  #'DONE',$f0.w
        "60FE"              // bra.s   *                   stays here
    )

    /** The disk, as an `.adf`: the code, then [PATTERN], which the lea finds (its offset from the word after its opcode). */
    fun adf(): ByteArray {
        val code = CODE.copyOf().also { ByteBuffer.wrap(it).putShort(LEA_OFFSET, (CODE.size - LEA_OFFSET).toShort()) }
        return BootDisk.adf(code + PATTERN)
    }

    /** Where the lea's offset is in [CODE]. */
    private const val LEA_OFFSET = 4
}
