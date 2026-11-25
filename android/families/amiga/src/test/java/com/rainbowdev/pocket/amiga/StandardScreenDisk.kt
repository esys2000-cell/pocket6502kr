package com.rainbowdev.pocket.amiga

/**
 * A floppy that shows the Amiga's standard screen for a TV and nothing
 * else: the display window from $2C81 to its TV's DIWSTOP (320 × 256 on a
 * PAL Amiga, 320 × 200 on an NTSC one), fetched from $38 to $D0, one
 * bitplane of ones, so the screen is white (COLOR01) on a black border
 * (COLOR00). It takes the machine over (interrupts and DMA off, its own
 * copper list) and stays, counting up the long at [COUNTER_AT]: a reset,
 * which clears memory, would start it again from 0.
 */
internal object StandardScreenDisk {
    const val COUNTER_AT = 0xF4L

    /** The code, the window's end [diwStop]; the hand assembly beside each instruction. */
    private fun code(diwStop: String) = BootDisk.hex(
        "4BF900DFF000",     // lea     $dff000,a5          the custom chips
        "3B7C7FFF009A",     // move.w  #$7fff,INTENA(a5)   interrupts off
        "3B7C7FFF0096",     // move.w  #$7fff,DMACON(a5)   DMA off
        "41F900060000",     // lea     $60000,a0           the bitplane
        "303C09FF",         // move.w  #2559,d0            10240 bytes, as longs
        "20FCFFFFFFFF",     // fill: move.l #-1,(a0)+
        "51C8FFF8",         // dbra    d0,fill
        "41F900070000",     // lea     $70000,a0           the copper list:
        "20FC00E00006",     //   BPL1PTH = $0006
        "20FC00E20000",     //   BPL1PTL = $0000
        "20FCFFFFFFFE",     //   the end
        "2B7C000700000080", // move.l  #$70000,COP1LC(a5)
        "3B7C12000100",     // move.w  #$1200,BPLCON0(a5)  one bitplane, colour
        "3B7C00000102",     // move.w  #0,BPLCON1(a5)
        "3B7C00000108",     // move.w  #0,BPL1MOD(a5)
        "3B7C2C81008E",     // move.w  #$2c81,DIWSTRT(a5)
        "3B7C${diwStop}0090",     // move.w  #diwStop,DIWSTOP(a5)
        "3B7C00380092",     // move.w  #$38,DDFSTRT(a5)
        "3B7C00D00094",     // move.w  #$d0,DDFSTOP(a5)
        "3B7C00000180",     // move.w  #$000,COLOR00(a5)   black
        "3B7C0FFF0182",     // move.w  #$fff,COLOR01(a5)   white
        "3B7C00000088",     // move.w  #0,COPJMP1(a5)
        "3B7C83800096",     // move.w  #$8380,DMACON(a5)   on: master, bitplanes, copper
        "52B800F4",         // count: addq.l #1,$f4.w
        "60FA"              // bra.s   count
    )

    /** The disk for an Amiga made for [tv], as an `.adf`. */
    fun adf(tv: AmigaTv): ByteArray = BootDisk.adf(code(diwStop(tv)))

    /** Where [tv]'s standard screen ends: line $12C (256 lines) on PAL, $F4 (200) on NTSC. */
    private fun diwStop(tv: AmigaTv): String = when (tv) {
        AmigaTv.PAL -> "2CC1"
        AmigaTv.NTSC -> "F4C1"
    }
}
