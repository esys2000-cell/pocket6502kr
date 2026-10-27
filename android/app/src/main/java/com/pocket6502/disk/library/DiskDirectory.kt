package com.pocket6502.disk.library

/**
 * The file names on a disk image, for PROGRAMS ON DISK suggestions
 * (DISK_BROWSER_DESIGN.md section 5): DOS 3.3 catalogs and ProDOS
 * directories, subdirectories included. Reads the bytes only; nothing is
 * decided from them. Only 5.25" floppy images (140 KB of sectors): hard
 * disks (`.hdv`, or a bigger `.po` / `.2mg`) aren't read, so the user types
 * their titles. `.nib`, `.woz`, `.zip` and `.gz` go through [DiskImageDecoder] first.
 */
object DiskDirectory {

    private const val SECTOR = 256
    private const val FLOPPY = 35 * 16 * SECTOR
    private const val MAX_FILES = 200

    /** Largest file [files] is given: a 5.25" .woz is about 234 KB; a hard disk is never read. */
    const val MAX_FILE_BYTES = DiskImageDecoder.MAX_BYTES

    /** The physical sector a ProDOS block's halves are on, in a DOS-order image. */
    private val dosOrderHalves = arrayOf(0 to 14, 13 to 12, 11 to 10, 9 to 8, 7 to 6, 5 to 4, 3 to 2, 1 to 15)

    /** True for the extensions [files] can read (5.25" disks; never `.hdv`). */
    fun canRead(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase() in setOf("dsk", "do", "po", "2mg", "2img") + DiskImageDecoder.EXTENSIONS

    /**
     * One directory entry: [name] as the catalog has it (ProDOS paths as
     * "DIR/FILE"); [type] its DOS 3.3 type letter (T, I, A, B, S, R, or
     * null when unknown) on a DOS 3.3 disk, always null on ProDOS.
     */
    data class Entry(val name: String, val type: Char?, val dos33: Boolean)

    /**
     * The disk's file names, in directory order (ProDOS paths as "DIR/FILE");
     * null when it isn't a disk this can read, or has no readable directory.
     */
    fun files(fileName: String, bytes: ByteArray): List<String>? = entries(fileName, bytes)?.map { it.name }

    /** Like [files], with each file's type (START A PROGRAM needs it). */
    fun entries(fileName: String, bytes: ByteArray): List<Entry>? {
        val (data, prodosOrder) = floppy(fileName, bytes) ?: return null
        if (prodosOrder) return prodos(data, dosOrder = false) ?: dos33(data, prodosOrderImage = true)
        // A .dsk is usually DOS order, but ProDOS disks are often saved as .dsk too.
        return dos33(data, prodosOrderImage = false) ?: prodos(data, dosOrder = true)
    }

    /**
     * The disk as 140 KB of sectors and whether they're in ProDOS order; null
     * when it isn't a 5.25" disk this can read.
     */
    private fun floppy(fileName: String, bytes: ByteArray): Pair<ByteArray, Boolean>? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext in DiskImageDecoder.EXTENSIONS) {
            // .nib / .woz decoded to sectors, .zip / .gz unpacked: then read as any other disk.
            val (name, data) = DiskImageDecoder.unpack(fileName, bytes) ?: return null
            if (name.substringAfterLast('.', "").lowercase() in DiskImageDecoder.EXTENSIONS) return null
            return floppy(name, data)
        }
        var data = bytes
        var prodosOrder = ext == "po"
        if (ext == "2mg" || ext == "2img") {
            if (data.size < 64 || String(data, 0, 4, Charsets.US_ASCII) != "2IMG") return null
            val format = le32(data, 12)
            val offset = le32(data, 24)
            val length = le32(data, 28).let { if (it == 0 && format == 1) le32(data, 20) * 512 else it }
            if (offset <= 0 || offset + length > data.size || length <= 0) return null
            data = data.copyOfRange(offset, offset + length)
            prodosOrder = format == 1
            if (format == 2) return null          // nibbles
        } else if (ext !in setOf("dsk", "do", "po")) {
            return null
        }
        if (data.size != FLOPPY) return null       // a hard disk: typing only
        return data to prodosOrder
    }

    // ---- DOS 3.3 ----

    /** DOS 3.3 sector [s] of track [t]; null when off the disk. */
    private fun dosSector(d: ByteArray, prodosOrderImage: Boolean, t: Int, s: Int): ByteArray? {
        if (t !in 0..34 || s !in 0..15) return null
        val phys = if (prodosOrderImage) prodosSectorOf(s) else s
        val o = (t * 16 + phys) * SECTOR
        return d.copyOfRange(o, o + SECTOR)
    }

    /** DOS 3.3's file type byte (locked bit off) to its catalog letter. */
    private fun dosType(byte: Int): Char? = when (byte and 0x7F) {
        0x00 -> 'T'; 0x01 -> 'I'; 0x02 -> 'A'; 0x04 -> 'B'
        0x08 -> 'S'; 0x10 -> 'R'; 0x20 -> 'A'; 0x40 -> 'B'
        else -> null
    }

    private fun dos33(d: ByteArray, prodosOrderImage: Boolean): List<Entry>? {
        if (d.size != FLOPPY) return null
        fun sector(t: Int, s: Int): ByteArray? = dosSector(d, prodosOrderImage, t, s)
        val vtoc = sector(17, 0) ?: return null
        val sectorsPerTrack = vtoc[0x35].toInt() and 0xFF
        if (vtoc[3].toInt() and 0xFF != 3 || sectorsPerTrack != 16) return null
        var t = vtoc[1].toInt() and 0xFF
        var s = vtoc[2].toInt() and 0xFF
        val out = mutableListOf<Entry>()
        val seen = HashSet<Int>()
        while (t != 0 && seen.add(t * 16 + s) && out.size < MAX_FILES) {
            val c = sector(t, s) ?: break
            for (i in 0 until 7) {
                val e = 0x0B + i * 35
                val first = c[e].toInt() and 0xFF
                if (first == 0 || first == 0xFF) continue
                val name = String(ByteArray(30) { (c[e + 3 + it].toInt() and 0x7F).toByte() }, Charsets.US_ASCII).trimEnd()
                if (name.isNotEmpty() && name.all { it.code in 0x20..0x7E }) {
                    out += Entry(name, dosType(c[e + 2].toInt() and 0xFF), dos33 = true)
                }
            }
            t = c[1].toInt() and 0xFF
            s = c[2].toInt() and 0xFF
        }
        return out.takeIf { it.isNotEmpty() }
    }

    // ---- START A PROGRAM without DOS (START_WITHOUT_DOS.md) ----

    /**
     * The first 48 bytes of DOS 3.3's boot sector (track 0, sector 0). The
     * rest of the sector is unused space that differs from disk to disk. 291
     * of Asimov's file-based compilations that START from DOS have exactly
     * these bytes; a loader such as Beautiful Boot differs at byte 6.
     */
    private val dosBootSector: ByteArray =
        ("01A527C909D018A52B4A4A4A4A09C085" +
         "3FA95C853E18ADFE086DFF088DFE08AE" +
         "FF083015BD4D08853DCEFF08ADFE0885")
            .chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    /**
     * A binary file to start without DOS: its bytes ([data], without the
     * 4-byte header) go to [address]; [tsList] is its first track/sector
     * list sector (the hand-off Beautiful Boot's own files expect).
     */
    class BinaryFile(val address: Int, val data: ByteArray, val tsList: ByteArray)

    /**
     * START A PROGRAM's choice for a binary file: when the disk doesn't boot
     * DOS 3.3's own boot sector, the file [name] (exactly as in the catalog),
     * read to be started without DOS. Null when the disk boots DOS 3.3 (DOS
     * starts it), or the file can't be started this way: not on the disk, not
     * binary, or a header that doesn't fit (empty, past $BFFF, longer than
     * the file).
     */
    fun binaryToStartWithoutDos(fileName: String, bytes: ByteArray, name: String): BinaryFile? {
        val (d, prodosOrder) = floppy(fileName, bytes) ?: return null
        val boot = dosSector(d, prodosOrder, 0, 0) ?: return null
        if (boot.copyOfRange(0, dosBootSector.size).contentEquals(dosBootSector)) return null
        fun sector(t: Int, s: Int) = dosSector(d, prodosOrder, t, s)
        val vtoc = sector(17, 0) ?: return null
        if (vtoc[3].toInt() and 0xFF != 3 || vtoc[0x35].toInt() and 0xFF != 16) return null
        var t = vtoc[1].toInt() and 0xFF
        var s = vtoc[2].toInt() and 0xFF
        val seen = HashSet<Int>()
        while (t != 0 && seen.add(t * 16 + s)) {
            val c = sector(t, s) ?: return null
            for (i in 0 until 7) {
                val e = 0x0B + i * 35
                val first = c[e].toInt() and 0xFF
                if (first == 0 || first == 0xFF) continue
                val entryName = String(ByteArray(30) { (c[e + 3 + it].toInt() and 0x7F).toByte() }, Charsets.US_ASCII).trimEnd()
                if (entryName != name) continue
                if (dosType(c[e + 2].toInt() and 0xFF) != 'B') return null
                return binaryFrom(::sector, first, c[e + 1].toInt() and 0xFF)
            }
            t = c[1].toInt() and 0xFF
            s = c[2].toInt() and 0xFF
        }
        return null
    }

    /** The binary file whose track/sector list starts at track [t], sector [s]. */
    private fun binaryFrom(sector: (Int, Int) -> ByteArray?, t: Int, s: Int): BinaryFile? {
        val firstList = sector(t, s) ?: return null
        val out = java.io.ByteArrayOutputStream()
        var lt = t
        var ls = s
        val seen = HashSet<Int>()
        var header: Int? = null      // 4 + length, once the first sector is in
        reading@ while (lt != 0 && seen.add(lt * 16 + ls)) {
            val list = sector(lt, ls) ?: return null
            for (p in 0 until 122) {
                val dt = list[12 + p * 2].toInt() and 0xFF
                val ds = list[13 + p * 2].toInt() and 0xFF
                if (dt == 0 && ds == 0) break@reading
                out.write(sector(dt, ds) ?: return null)
                if (header == null) {
                    val b = out.toByteArray()
                    header = 4 + ((b[2].toInt() and 0xFF) or ((b[3].toInt() and 0xFF) shl 8))
                }
                if (out.size() >= header) break@reading
            }
            lt = list[1].toInt() and 0xFF
            ls = list[2].toInt() and 0xFF
        }
        val bytes = out.toByteArray()
        if (bytes.size < 4) return null
        val address = le16(bytes, 0)
        val length = le16(bytes, 2)
        if (length == 0 || address + length > 0xC000 || 4 + length > bytes.size) return null
        return BinaryFile(address, bytes.copyOfRange(4, 4 + length), firstList)
    }

    /**
     * Where DOS 3.3 sector [s] sits in a ProDOS-order track: the inverse of
     * [dosOrderHalves] (block half h of a track holds DOS sector halves[h]).
     */
    private val prodosPosOfDosSector = IntArray(16).also { inv ->
        dosOrderHalves.forEachIndexed { i, (a, c) -> inv[a] = 2 * i; inv[c] = 2 * i + 1 }
    }

    private fun prodosSectorOf(s: Int): Int = prodosPosOfDosSector[s]

    // ---- ProDOS ----

    private fun prodos(d: ByteArray, dosOrder: Boolean): List<Entry>? {
        val blocks = d.size / 512
        if (blocks < 6) return null
        fun block(b: Int): ByteArray? {
            if (b !in 0 until blocks) return null
            if (!dosOrder) return d.copyOfRange(b * 512, b * 512 + 512)
            if (d.size != FLOPPY) return null
            val (a, c) = dosOrderHalves[b % 8]
            val t = b / 8
            return d.copyOfRange((t * 16 + a) * SECTOR, (t * 16 + a + 1) * SECTOR) +
                d.copyOfRange((t * 16 + c) * SECTOR, (t * 16 + c + 1) * SECTOR)
        }
        val key = block(2) ?: return null
        if ((key[4].toInt() and 0xF0) != 0xF0 || (key[4].toInt() and 0x0F) == 0) return null
        val out = mutableListOf<Entry>()
        val seen = HashSet<Int>()
        fun walk(start: Int, prefix: String, depth: Int) {
            var b = start
            while (b != 0 && seen.add(b) && out.size < MAX_FILES) {
                val blk = block(b) ?: return
                for (i in 0 until 13) {
                    val e = 4 + i * 39
                    val st = (blk[e].toInt() and 0xF0) shr 4
                    val len = blk[e].toInt() and 0x0F
                    if (st == 0 || st >= 0xE || len == 0) continue
                    val name = String(blk, e + 1, len, Charsets.US_ASCII)
                    if (!name.all { it.isLetterOrDigit() || it == '.' }) return
                    if (st == 0xD) {
                        if (depth < 4) walk(le16(blk, e + 0x11), "$prefix$name/", depth + 1)
                    } else {
                        out += Entry(prefix + name, null, dos33 = false)
                    }
                }
                b = le16(blk, 2)
            }
        }
        walk(2, "", 0)
        return out.takeIf { it.isNotEmpty() }
    }

    private fun le16(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
    private fun le32(b: ByteArray, o: Int) = le16(b, o) or (le16(b, o + 2) shl 16)

    // ---- Suggestions ----

    private val systemFiles = setOf(
        "PRODOS", "BASIC.SYSTEM", "DOS", "FPBASIC", "INTBASIC", "BASICS", "QUIT.SYSTEM",
        "BITSY.BOOT", "BITSY.BYE", "NS.CLOCK.SYSTEM", "CLOCK.SYSTEM", "LOADER.SYSTEM"
    )

    /**
     * The file names worth offering as titles, cleaned like file names
     * ("STAR.BLAZER" → "Star Blazer"): no system files, no subdirectory
     * paths' folders, one entry per name.
     */
    fun suggestions(files: List<String>): List<String> = suggestionsFrom(files).map { it.first }

    /** [suggestions] with the file each came from: (cleaned title, file name as listed). */
    fun suggestionsFrom(files: List<String>): List<Pair<String, String>> {
        val names = files.map { it.substringAfterLast('/') }
        val systems = names.filter { it.uppercase().endsWith(".SYSTEM") && it.uppercase() !in systemFiles }
        return files
            .filter { it.substringAfterLast('/').uppercase() !in systemFiles }
            // a .SYSTEM loader is the game when it's the only one ("TAXMAN.SYSTEM")
            .filter { !it.substringAfterLast('/').uppercase().endsWith(".SYSTEM") || systems.size == 1 }
            .map { clean(it.substringAfterLast('/')) to it }
            .filter { it.first.length > 1 }
            .distinctBy { it.first.lowercase() }
    }

    /**
     * How START A PROGRAM compares a program with a file name: letters and
     * digits only, any case ("Spy's Demise" and "SPYS DEMISE" are the same).
     */
    fun matchKey(text: String): String = text.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

    /** "STAR.BLAZER" → "Star Blazer"; numbers stay ("NEP2" isn't disk 2 of "Nep"). */
    private fun clean(name: String): String {
        val stem = name.replace(Regex("""(?i)\.(?:system|obj|bin|bas|prg)$"""), "")
            .replace('.', ' ').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        if (stem != stem.uppercase() && stem != stem.lowercase()) return stem
        return stem.split(" ").joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }
    }
}
