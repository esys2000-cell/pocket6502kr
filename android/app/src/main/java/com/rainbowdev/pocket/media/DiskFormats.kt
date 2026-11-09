package com.rainbowdev.pocket.media

/**
 * The file types the app treats as disks, by extension (lowercase, no dot).
 * The one place they're listed: the readers, the library, the browser and
 * the drives take their lists from here, so they agree on what's a disk
 * (a `.2img` once went missing from one hand-copied list).
 */
object DiskFormats {
    /** Sector images: 5.25" (DOS or ProDOS order), 3.5", or a hard disk as a big `po`. */
    val SECTORS = setOf("dsk", "do", "po")

    /** Disk images with a 2IMG header ([TwoImgHeader]): 3.5" or a hard disk, sometimes 5.25". */
    val TWO_IMG = setOf("2mg", "2img")

    /** Track-level images: `nib` is 5.25" only, `woz` 5.25" or 3.5". */
    val NIBBLES = setOf("nib", "woz")

    /** Hard disk images at any size. */
    val HARD_DISKS = setOf("hdv")

    /** Disk images an emulator opens as they are. */
    val IMAGES = SECTORS + TWO_IMG + NIBBLES + HARD_DISKS

    /** Packed disks the app unpacks itself. */
    val PACKED = setOf("zip", "gz")

    /** What the library, the browser and the drives take as a disk: an image or a packed one. */
    val DISKS = IMAGES + PACKED

    /**
     * ShrinkIt archives (`shk`, `sdk`, and `bxy` wrapped in Binary II): they
     * hold disks or files, but neither emulator opens them and the app
     * doesn't unpack them.
     */
    val SHRINKIT = setOf("shk", "sdk", "bxy")

    /** [fileName]'s extension, lowercase; empty when it has none. */
    fun extension(fileName: String): String = fileName.substringAfterLast('.', "").lowercase()

    fun isImage(fileName: String): Boolean = extension(fileName) in IMAGES

    fun isDisk(fileName: String): Boolean = extension(fileName) in DISKS

    fun isTwoImg(fileName: String): Boolean = extension(fileName) in TWO_IMG

    fun isShrinkIt(fileName: String): Boolean = extension(fileName) in SHRINKIT
}
