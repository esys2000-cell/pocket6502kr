package com.rainbowdev.pocket.amiga

/**
 * A floppy whose boot block reads the whole disk, as a game loading does:
 * through trackdisk.device, a cylinder (two tracks, 11 KB) at a time into
 * $60000, all 80, then stops the motor and leaves [WritingDisk.DONE] at
 * [WritingDisk.DONE_AT]; [STARTED] at [STARTED_AT] as it begins. At 300 RPM a drive turns at least once a track,
 * 160 turns of 0.2 s: half a minute or more.
 */
internal object ReadingDisk {
    /** The fewest frames a real drive could read it in: 160 turns of 0.2 s, at 50 frames a second. */
    const val REAL_DRIVE_FRAMES = 160 * 10
    const val STARTED_AT = 0xF8L
    const val STARTED = 0x53545254L // "STRT"

    /** The code; the hand assembly beside each instruction. */
    private val CODE = BootDisk.hex(
        "21FC5354525400F8", // move.l  #'STRT',$f8.w
        "2A49",             // move.l  a1,a5               the IOStdReq
        "7E00",             // moveq   #0,d7               the offset
        "2B7C000600000028", // loop: move.l #$60000,40(a5) io_Data
        "2B7C00002C000024", // move.l  #11264,36(a5)       io_Length: a cylinder
        "2B47002C",         // move.l  d7,44(a5)           io_Offset
        "3B7C0002001C",     // move.w  #CMD_READ,28(a5)
        "224D", "4EAEFE38", // move.l  a5,a1 / jsr DoIO(a6)
        "06870000" + "2C00", // add.l  #11264,d7
        "0C87000DC000",     // cmp.l   #901120,d7          the disk's end
        "66D2",             // bne.s   loop
        "3B7C0009001C",     // move.w  #TD_MOTOR,28(a5)
        "42AD0024",         // clr.l   36(a5)              off
        "224D", "4EAEFE38",
        "21FC444F4E4500F0", // move.l  #'DONE',$f0.w
        "60FE"              // bra.s   *
    )

    /** The disk, as an `.adf`. */
    fun adf(): ByteArray = BootDisk.adf(CODE)
}
