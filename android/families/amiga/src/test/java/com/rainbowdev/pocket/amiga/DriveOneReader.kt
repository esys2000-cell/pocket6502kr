package com.rainbowdev.pocket.amiga

import java.nio.ByteBuffer

/**
 * A floppy for DF0 whose boot block reads DF1: it copies the request
 * Kickstart hands it (A1, trackdisk on DF0, with its reply port), opens
 * trackdisk.device's unit 1 on the copy (exec's OpenDevice), reads DF1's
 * first sector into $60000 and leaves its first long at [FIRST_LONG_AT],
 * OpenDevice's answer at [OPENED_AT] (0: opened) and the read's error at
 * [READ_ERROR_AT] (0: read; 29: no disk); then [WritingDisk.DONE].
 */
internal object DriveOneReader {
    const val FIRST_LONG_AT = 0xF8L
    const val READ_ERROR_AT = 0xFCL
    const val OPENED_AT = 0xFDL

    /** The code; the hand assembly beside each instruction. */
    private val CODE = BootDisk.hex(
        "2849",             // move.l  a1,a4               Kickstart's request
        "4BF90006F000",     // lea     $6f000,a5           the copy
        "700B",             // moveq   #11,d0              48 bytes, as longs
        "204C",             // move.l  a4,a0
        "224D",             // move.l  a5,a1
        "22D8",             // copy: move.l (a0)+,(a1)+
        "51C8FFFC",         // dbra    d0,copy
        "41FA0000",         // lea     NAME(pc),a0         (its offset set in adf())
        "7001",             // moveq   #1,d0               unit 1: DF1
        "224D",             // move.l  a5,a1
        "7200",             // moveq   #0,d1
        "4EAEFE44",         // jsr     OpenDevice(a6)
        "11C000FD",         // move.b  d0,$fd.w
        "2B7C000600000028", // move.l  #$60000,40(a5)      io_Data
        "2B7C000002000024", // move.l  #512,36(a5)         io_Length
        "42AD002C",         // clr.l   44(a5)              io_Offset: sector 0
        "3B7C0002001C",     // move.w  #CMD_READ,28(a5)
        "224D", "4EAEFE38", // move.l  a5,a1 / jsr DoIO(a6)
        "11ED001F00FC",     // move.b  31(a5),$fc.w        io_Error
        "21F90006000000F8", // move.l  $60000,$f8.w        the sector's first long
        "3B7C0009001C",     // move.w  #TD_MOTOR,28(a5)
        "42AD0024",         // clr.l   36(a5)              off
        "224D", "4EAEFE38",
        "21FC444F4E4500F0", // move.l  #'DONE',$f0.w
        "60FE"              // bra.s   *
    )

    /** Where the lea's offset is in [CODE], the word after its opcode. */
    private const val LEA_OFFSET = 22

    private val NAME = "trackdisk.device\u0000".toByteArray(Charsets.US_ASCII)

    /** The disk, as an `.adf`: the code, then the device's name, which the lea finds. */
    fun adf(): ByteArray {
        val code = CODE.copyOf().also { ByteBuffer.wrap(it).putShort(LEA_OFFSET, (CODE.size - LEA_OFFSET).toShort()) }
        return BootDisk.adf(code + NAME)
    }
}
