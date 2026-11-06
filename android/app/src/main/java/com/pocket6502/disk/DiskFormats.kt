package com.pocket6502.disk

/**
 * The file types the app treats as disks, by extension (lowercase, no dot).
 * One list for every path that takes a disk out of an archive, so a zip
 * from Asimov and a zip mounted on the IIgs agree on what's a disk inside.
 */
object DiskFormats {
    /**
     * Disk images an emulator opens as they are: 5.25" (`dsk`, `do`, `po`,
     * `nib`, `woz`), 3.5" (`2mg`, `2img`, `po`) and hard disks (`hdv`, a big
     * `po` or `2mg`).
     */
    val IMAGES = setOf("dsk", "do", "po", "nib", "woz", "2mg", "2img", "hdv")

    /** Disk images with a 2IMG header ([TwoImgHeader]). */
    val TWO_IMG = setOf("2mg", "2img")

    /** Packed disks the app unpacks itself. */
    val PACKED = setOf("zip", "gz")

    /**
     * ShrinkIt archives (`shk`, `sdk`, and `bxy` wrapped in Binary II): they
     * hold disks or files, but neither emulator opens them and the app
     * doesn't unpack them.
     */
    val SHRINKIT = setOf("shk", "sdk", "bxy")

    /** [fileName]'s extension, lowercase; empty when it has none. */
    fun extension(fileName: String): String = fileName.substringAfterLast('.', "").lowercase()

    fun isImage(fileName: String): Boolean = extension(fileName) in IMAGES

    fun isTwoImg(fileName: String): Boolean = extension(fileName) in TWO_IMG

    fun isShrinkIt(fileName: String): Boolean = extension(fileName) in SHRINKIT
}
