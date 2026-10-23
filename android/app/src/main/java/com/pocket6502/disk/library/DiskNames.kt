package com.pocket6502.disk.library

import com.pocket6502.disk.DiskSetMatcher

/**
 * Readable names for disks the catalog doesn't know, from their file names.
 * A Kotlin version of tools/asimov/names.py (display_title, disk_label);
 * MatcherParityTest checks they agree on every catalog name.
 */
object DiskNames {

    private val extension = Regex("""\.[A-Za-z0-9]{1,4}$""")
    private val tag = Regex("""\(([^()]*)\)|\[([^\[\]]*)]""")
    private val smallWords = setOf("a", "an", "and", "at", "by", "for", "from", "in", "of", "on", "or", "the", "to", "vs")
    private val romanWords = setOf("i", "ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x", "xi", "xii")
    private val keepUpper = setOf("usa", "ii", "iii", "iv", "gs", "ufo", "dos", "3d", "rpg", "abc", "bc", "hero")
    private const val TRIM = " ._-,"

    val labelWords = mapOf(
        "boot" to "Boot", "program" to "Program", "prog" to "Program", "player" to "Player",
        "master" to "Master", "character" to "Character", "characters" to "Characters",
        "char" to "Character", "roster" to "Roster", "scenario" to "Scenario", "scen" to "Scenario",
        "data" to "Data", "save" to "Save", "game" to "Game", "play" to "Play", "dungeon" to "Dungeon",
        "dung" to "Dungeon", "dun" to "Dungeon", "town" to "Town", "towne" to "Towne",
        "castle" to "Castle", "keep" to "Keep", "dwelling" to "Dwelling", "dwell" to "Dwelling",
        "britannia" to "Britannia", "brit" to "Britannia", "br" to "Britannia",
        "underworld" to "Underworld", "under" to "Underworld", "galaxy" to "Galaxy",
        "galactic" to "Galactic", "xtra" to "Extra", "utilities" to "Utilities", "utility" to "Utility"
    )

    /** Release noise Asimov adds to names; never part of a title. */
    private val noise = listOf(
        """\b(?:gs\s+)?prodos(?:\s+gs)?\b""", """\bdos\b(?=\s*$)""", """\b\d+k\s+file\b""",
        """\bsan\s+inc\s+pack\b""", """\b4am\s+pack\b""", """\bwork\s+disk\b""",
        """\b(?:clean\s+)?crack(?:ed)?\b(?:\s+by\s+.*)?$""", """\bcompatiboot\b""",
        """[_\s](?:hr|f|f_hr)$""", """\bdisk\s+image\b"""
    ).map { Regex(it, RegexOption.IGNORE_CASE) }

    /** Noise that comes after a disk number, not after the title. */
    private val suffixNoise = listOf(
        """\b(?:clean\s+)?crack(?:ed)?\b(?:\s+by\s+.*)?$""", """[_\s](?:hr|f|f_hr)$"""
    ).map { Regex(it, RegexOption.IGNORE_CASE) }

    private val diskMarkerInTag = Regex("""(?i)\b(?:disk|disc|side)\b|^\s*\d+\s*of\s*\d+\s*$|^[!a-z]$|^!$""")

    private fun String.trimJunk() = trim { it in TRIM }

    private fun splitCamel(s: String): String {
        if (' ' in s.trim() || '_' in s || s == s.uppercase() || s == s.lowercase()) return s
        return s.replace(Regex("""(?<=[a-z])(?=[A-Z])"""), " ")
            .replace(Regex("""(?<=[A-Z])(?=[A-Z][a-z])"""), " ")
            .replace(Regex("""(?<=[A-Za-z])(?=\d)"""), " ")
    }

    /** A readable title from one file name: "The Bard's Tale I". */
    fun displayTitle(fileName: String): String {
        var stem = extension.replace(fileName.trim(), "")
        val hadMarker = Regex("""(?i)\b(?:disk|disc|side)\b|[_\s-][ds]\d""").containsMatchIn(stem)
        stem = tag.replace(stem, " ")
        stem = Regex("""(?i)[\s_-]+[sd]\d{1,2}$""").replace(stem, " ")
        stem = splitCamel(stem.trim())
        stem = Regex("""(?i)\b(?:disk|disc|side)[\s._-]*(?:\d{1,2}|[a-h])\b(?:\s*of\s*\d+)?""").replace(stem, " ")
        stem = Regex("""(?i)(?<=[\s_.-])\d{1,2}\s*of\s*\d{1,2}\b""").replace(stem, " ")
        stem = Regex("""(?i)(?<=[\s_.-])(?:front|back)\b""").replace(stem, " ")
        stem = stem.replace(Regex("_+"), " ")
        // A trailing number is a disk number ("wings1"), but only if it's at
        // the end before the release noise goes: in "ultima5 PRODOS" the 5 is
        // the title's, like the matcher says. Crack and _hr/_f tags come
        // after the disk number ("demonswinter1_cracked"), so they go first.
        if (!hadMarker) {
            for (n in suffixNoise) stem = n.replace(stem.trimJunk(), " ")
            stem = stem.trimJunk()
            stem = Regex("""\s+-\s*\d{1,2}$""").replace(stem, "")
            stem = Regex("""(?<=[A-Za-z\s])[-.]?\d{1,2}[a-hA-H]?$""").replace(stem, "")
        }
        for (n in noise) stem = n.replace(stem.trimJunk(), " ")
        stem = Regex("""(?i)\b(?:disk|disc|side)\s*$""").replace(stem.trimJunk(), " ")
        stem = stem.trimJunk()
        stem = Regex("""\s+""").replace(stem, " ").trimJunk()
        var words = stem.split(" ")
        if (stem == stem.lowercase() || stem == stem.uppercase()) {
            words = words.mapIndexed { i, w ->
                val lw = w.lowercase()
                when {
                    (lw in romanWords && i > 0) || (lw in keepUpper && lw !in romanWords) -> w.uppercase()
                    i > 0 && lw in smallWords -> lw
                    else -> lw.replaceFirstChar { it.uppercase() }
                }
            }
        }
        val out = words.joinToString(" ").trim()
        return out.ifEmpty { extension.replace(fileName, "").replace('_', ' ') }
    }

    /** What was in brackets, minus disk markers and flags: "4am crack", "1988", "Origin". */
    fun tags(fileName: String): List<String> =
        tag.findAll(extension.replace(fileName, ""))
            .map { (it.groupValues[1].ifEmpty { it.groupValues[2] }).trim() }
            .filter { it.length > 1 && !diskMarkerInTag.containsMatchIn(it) }
            .distinct()
            .toList()

    /** "Might and Magic: Secret of the Inner Sanctum" → name and subtitle. */
    fun splitSubtitle(title: String): Pair<String, String?> {
        val i = title.indexOf(": ")
        if (i <= 0) return title to null
        return title.substring(0, i).trim() to title.substring(i + 2).trim().ifEmpty { null }
    }

    /** "Disk 2", "Side B", "Program"... for one disk of a set, or null. */
    fun diskLabel(fileName: String, baseWords: List<String> = emptyList()): String? {
        val low = Regex("""\.[a-z0-9]{1,4}$""").replace(fileName.lowercase(), "")
        val lowNoTags = tag.replace(low, " ")
        Regex("""\b(?:disk|disc)[\s._-]*(\d{1,2}|[a-h])\b(?:\s*of\s*\d+)?(?:[\s,._-]*(?:side[\s._-]*)?([a-h12]|front|back)\b)?""")
            .find(low)?.let { m ->
                val d = m.groupValues[1]
                var label = "Disk " + (d.toIntOrNull()?.toString() ?: d.uppercase())
                val s = m.groupValues[2]
                if (s.isNotEmpty()) {
                    label += " " + if (s.length > 1) s.replaceFirstChar { it.uppercase() } else "Side " + s.uppercase()
                }
                return label
            }
        Regex("""\bside[\s._-]*([a-h]|\d{1,2})\b""").find(low)?.let { return "Side " + it.groupValues[1].uppercase() }
        Regex("""(?<=[\s_.-])(front|back)\b""").find(lowNoTags)?.let {
            return it.groupValues[1].replaceFirstChar { c -> c.uppercase() }
        }
        Regex("""(?<=[\s_.-])(\d{1,2})\s*of\s*\d{1,2}\b""").find(low)?.let { return "Disk " + it.groupValues[1].toInt() }
        Regex("""[\s_-]([sd])(\d{1,2})$""").find(lowNoTags.trim())?.let {
            return (if (it.groupValues[1] == "s") "Side " else "Disk ") + it.groupValues[2].toInt()
        }
        val words = DiskSetMatcher.title(fileName)
        val extra = if (baseWords.isNotEmpty() && words.take(baseWords.size) == baseWords) {
            words.drop(baseWords.size)
        } else {
            words.takeLast(1)
        }
        for (w in extra.asReversed()) {
            val label = labelWords[w] ?: continue
            val num = Regex(Regex.escape(w) + """[\s_-]*(\d{1,2}|[ab](?![a-z]))?""").find(lowNoTags)
            val suffix = num?.groupValues?.get(1)?.takeIf { it.isNotEmpty() }?.let { " " + it.uppercase() }.orEmpty()
            return label + suffix
        }
        // A trailing number is a disk number ("ultima5 2"), but not the end
        // of a version ("Rocky's Boots 4.0" is not disk 0).
        Regex("""(?<!\d\.)(?<=[a-z\s_.-])(\d{1,2})([a-h])?$""").find(lowNoTags.trimJunk())?.let {
            return "Disk " + it.groupValues[1].toInt() + it.groupValues[2].uppercase()
        }
        Regex("""(?<=[a-z\d][_-])([a-h])$""").find(lowNoTags.trimJunk())?.let {
            return "Disk " + it.groupValues[1].uppercase()
        }
        return null
    }

    /**
     * Sort key for disks of one game: disk number, then side, then the
     * label, so "Disk 2" comes before "Disk 10" and "Side A" before "Side B".
     */
    fun orderKey(label: String?, fileName: String): String {
        val text = label ?: ""
        val number = Regex("""(?:Disk|Side|^\D+)\s*(\d+)""").find(text)?.groupValues?.get(1)?.toIntOrNull()
        val letter = Regex("""(?:Disk|Side)\s+([A-H])\b""").find(text)?.groupValues?.get(1)
        val n = number ?: letter?.let { it[0] - 'A' + 1 } ?: 999
        return "%03d|%s|%s".format(n, text.lowercase(), fileName.lowercase())
    }

    private val bootLabels = listOf("Boot", "Program", "Master", "Player")

    /**
     * The disk most likely to boot, for disks the catalog doesn't know
     * (DISK_BROWSER_DESIGN.md section 6): one named for booting, else the
     * lowest disk number or side A, else the first name A–Z.
     */
    fun guessBoot(disks: List<Pair<String, String?>>): String? {
        if (disks.isEmpty()) return null
        if (disks.size == 1) return disks[0].first
        for (role in bootLabels) {
            val named = disks.filter { (_, label) -> label?.substringBefore(' ') == role }
            if (named.size == 1) return named[0].first
        }
        val numbered = disks.filter { (_, label) ->
            label != null && Regex("""^(?:Disk|Side)\b|^(?:Front)$""").containsMatchIn(label)
        }
        if (numbered.isNotEmpty()) return numbered.minBy { orderKey(it.second, it.first) }.first
        return disks.minBy { it.first.lowercase() }.first
    }
}
