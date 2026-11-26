package com.rainbowdev.pocket.amiga

/**
 * A Workbench icon (a `.info` file, a DiskObject): what double-clicking it
 * runs ([defaultTool]) and the settings it hands that program
 * ([toolTypes], "SLAVE=Game.slave", "PRELOAD"). A WHDLoad game's icon
 * names WHDLoad, its slave and its options ([AmigaWhdloadGame]). Read in
 * the order the file stores them: the header, the drawer's window (a
 * drawer's icon), the two images, the default tool, the tool types; any
 * newer icon data after those isn't needed.
 */
internal class AmigaIcon(val defaultTool: String?, val toolTypes: List<String>) {

    /** The value of tool type [key] ("SLAVE"), any case; null when it hasn't one. */
    fun value(key: String): String? = toolTypes.firstNotNullOfOrNull { tool ->
        tool.substringBefore('=').takeIf { '=' in tool && it.trim().equals(key, ignoreCase = true) }?.let { tool.substringAfter('=').trim() }
    }

    /** It runs WHDLoad (its default tool "WHDLoad", "C:WHDLoad" or any path to it). */
    val runsWhdload: Boolean
        get() = defaultTool?.substringAfterLast(':')?.substringAfterLast('/')?.equals(WHDLOAD, ignoreCase = true) == true

    /**
     * Its tool types as settings for its program: each but a disabled one,
     * which Workbench's tool types bracket or start with ";" ("(CUSTOM1=1)"),
     * and none of a NewIcons picture: from its marker line on, its lines
     * ("IM1=...") are the icon's image, not settings.
     */
    val settings: List<String>
        get() = toolTypes.map { it.trim() }
            .takeWhile { it != NEW_ICONS_MARKER }
            .filter { it.isNotEmpty() && !it.startsWith('(') && !it.startsWith(';') && !NEW_ICONS_IMAGE.matches(it) }

    companion object {
        private const val WHDLOAD = "WHDLoad"
        /** The tool type a NewIcons picture starts with (NewIcons, a Workbench add-on, keeps its images in tool types). */
        private const val NEW_ICONS_MARKER = "*** DON'T EDIT THE FOLLOWING LINES!! ***"
        /** A line of a NewIcons picture: IM1= for the icon, IM2= for it selected. */
        private val NEW_ICONS_IMAGE = Regex("IM[12]=.*", RegexOption.DOT_MATCHES_ALL)
        private const val MAGIC = 0xE310
        private const val HEADER = 78
        private const val DRAWER_DATA = 56
        private const val IMAGE = 20

        /** The icon in [bytes]; null when they aren't one, or are cut short. */
        fun read(bytes: ByteArray): AmigaIcon? = try {
            Reader(bytes).icon()
        } catch (e: IndexOutOfBoundsException) {
            null
        }

        private class Reader(private val bytes: ByteArray) {
            private var at = 0

            fun icon(): AmigaIcon? {
                if (u16(0) != MAGIC) return null
                val gadgetRender = u32(4 + 18)
                val selectRender = u32(4 + 22)
                val defaultTool = u32(0x32)
                val toolTypes = u32(0x36)
                val drawerData = u32(0x42)
                at = HEADER
                if (drawerData != 0L) skip(DRAWER_DATA)
                if (gadgetRender != 0L) image()
                if (selectRender != 0L) image()
                val tool = if (defaultTool != 0L) string() else null
                val types = if (toolTypes != 0L) {
                    // Their count as Workbench stores it: (tool types + 1) × 4.
                    val count = (u32(at).toInt() / 4) - 1
                    at += 4
                    List(count.coerceAtLeast(0)) { string() }
                } else {
                    emptyList()
                }
                return AmigaIcon(tool, types)
            }

            /** An Image and its bitplanes: rows of whole 16-pixel words, one set per plane. */
            private fun image() {
                val width = u16(at + 4)
                val height = u16(at + 6)
                val depth = u16(at + 8)
                at += IMAGE + ((width + 15) / 16) * 2 * height * depth
            }

            /** A length (with its zero end), then the text. */
            private fun string(): String {
                val length = u32(at).toInt()
                if (length < 0 || at + 4 + length > bytes.size) throw IndexOutOfBoundsException("string at $at")
                val text = String(bytes, at + 4, (length - 1).coerceAtLeast(0), Charsets.ISO_8859_1)
                at += 4 + length
                return text
            }

            private fun skip(count: Int) {
                at += count
            }

            private fun u8(i: Int) = bytes[i].toInt() and 0xFF
            private fun u16(i: Int) = (u8(i) shl 8) or u8(i + 1)
            private fun u32(i: Int) = (u16(i).toLong() shl 16) or u16(i + 2).toLong()
        }
    }
}
