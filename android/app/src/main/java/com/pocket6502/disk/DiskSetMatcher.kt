package com.pocket6502.disk

/**
 * Guesses which disks in a folder belong to the same game, from their file
 * names, for the quick disk swap menu on the toolbar.
 *
 * Each name is boiled down to its title: "Ultima V (1988)(Origin)(Disk 2 of
 * 4 Side A)[!].dsk", "ultima_v_disk2.dsk" and "Ultima 5 - 2.dsk" are all
 * "ultima 5". Disks with the same title are the same game. So are disks named
 * for what they hold when only that last word differs and it's a known disk
 * label ("ultima_v_castle", "ultima_v_dungeon").
 *
 * The rules were tuned and checked against the ~6,000 disk names on the
 * Asimov archive; see the tests. Things names alone can't settle: a bare
 * trailing number is taken as a disk number, as it nearly always is there
 * ("amnesia_2", "ultima_1" for Ultima I's first disk), so "zork_1" and
 * "zork_2" count as one game; and Roman numerals are sequels ("ultima_iv").
 *
 * When nothing matches, the whole folder is offered with the closest names
 * first.
 *
 * tools/asimov/matcher.py is a Python copy the catalog is built with; keep
 * them the same. MatcherParityTest checks they agree on every catalog name.
 */
object DiskSetMatcher {

    private val romanNumerals = listOf(
        "i", "ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x",
        "xi", "xii", "xiii", "xiv", "xv", "xvi", "xvii", "xviii", "xix", "xx"
    ).withIndex().associate { (index, numeral) -> numeral to (index + 1).toString() }

    /**
     * Last words that name a disk's job. Two disks whose titles differ only
     * in one of these are the same game; any other last word ("Street Sports
     * Baseball" vs "Soccer") means two games.
     */
    private val diskLabels = setOf(
        "boot", "program", "prog", "player", "master", "character", "characters", "char",
        "roster", "scenario", "scen", "data", "save", "game", "play", "dungeon", "dung", "dun",
        "town", "towne", "castle", "keep", "dwelling", "dwell", "britannia", "brit", "br",
        "underworld", "under", "galaxy", "galactic", "xtra", "utilities", "utility"
    )

    /**
     * The labels trusted after a one-word title ("wizardry_boot") or as an
     * extra word ("Rings of Zilfin" + "Boot"): ones that are never part of a
     * game's name.
     */
    private val roleLabels = setOf(
        "boot", "program", "scenario", "scen", "character", "characters", "char",
        "master", "player", "data", "utilities", "utility", "save", "game", "roster"
    )

    private const val SEP = """[\s._\-,]"""

    /** "(4am crack) work disk", "work disk 2": the crack's companion disk. */
    private val workDisk = Regex("""\bwork\s+disk(?:\s*\d{1,2})?\b""")

    /** Disk markers, removed wherever they are, (...) included. In order. */
    private val diskMarkers = listOf(
        workDisk,
        // Disk 2, disk2, Side A, side_b, Disk 1 of 4.
        Regex("""(?<![a-z0-9])(?:disk|disc|side)$SEP*(?:\d{1,2}|[a-h])\b(?:\s*of\s*\d+)?"""),
        Regex("""(?<![a-z0-9])(?:disk|disc)\s+[a-h]\b"""),
        // 1of2, 2 of 4.
        Regex("""(?<=[\s_\-.])\d{1,2}\s*of\s*\d{1,2}\b"""),
        // _d2, _s1.
        Regex("""(?<=[\s_\-.])[ds]\d{1,2}\b"""),
        // "Infiltrator - Front", "- Back".
        Regex("""(?<=[\s_\-.])(?:front|back)\b"""),
        // "... side A boot disk": a leftover "disk" at the end.
        Regex("""(?<![a-z0-9])(?:disk|disc|side)\s*$""")
    )

    /** "amnesia_2", "phantasie3_1", "dark_crystal_1a": a disk number. */
    private val trailingNumber = Regex("""(?<=[a-z\s_\-.])(\d{1,2})([a-h])?$""")

    /** "Gertrude's Puzzles 1.2": a version, so its "2" isn't a disk number. */
    private val versionEnd = Regex("""\d\.\d{1,2}[a-h]?$""")
    private val dashNumber = Regex("""\s-\s*\d{1,2}\s*$""")
    private val extension = Regex("""\.[a-z0-9]{1,4}$""", RegexOption.IGNORE_CASE)
    private val flags = Regex("""\[[^\[\]]*]""")
    private val possessive = Regex("""'s\b""")
    private val bracketed = Regex("""\([^()]*\)""")
    private val word = Regex("""[a-z]+|\d+""")
    private const val TRIM = " ._-,"

    /**
     * The title of [fileName] as words: no extension, tags, flags or disk
     * marker, Roman numerals as numbers. "The Bard's Tale II side B
     * character disk.nib" is [the, bards, tale, 2, character].
     */
    fun title(fileName: String): List<String> {
        var stem = extension.replace(fileName.trim(), "").lowercase()
        // "Jawbreaker ][" is Jawbreaker II, not Jawbreaker: a Roman ii, so a
        // trailing "2" isn't taken for a disk number.
        stem = stem.replace("][", " ii ")
        stem = flags.replace(stem, " ")
        stem = possessive.replace(stem, "s")
        var marked = false
        for (marker in diskMarkers) {
            val stripped = marker.replace(stem, " ")
            if (stripped != stem) marked = true
            stem = stripped
        }
        stem = bracketed.replace(stem, " ")
        if (!marked) stem = dashNumber.replace(stem, " ")
        stem = stem.trim { it in TRIM }
        if (!marked) {
            val number = trailingNumber.find(stem)?.takeUnless { versionEnd.containsMatchIn(stem) }
            if (number != null) {
                val before = stem.substring(0, number.range.first).trim { it in " ._-" }
                if (before.isNotEmpty()) stem = before
            }
        }
        return word.findAll(stem).map { match ->
            val w = romanNumerals[match.value] ?: match.value
            if (w[0].isDigit()) w.trimStart('0').ifEmpty { "0" } else w
        }.toList()
    }

    /** Whether disks with titles [a] and [b] (see [title]) are one game. */
    fun sameGame(a: List<String>, b: List<String>): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        if (a.size == b.size && a.dropLast(1) == b.dropLast(1)) {
            val labels = if (a.size - 1 >= 2) diskLabels else roleLabels
            return a.last() in labels && b.last() in labels
        }
        val (short, long) = if (a.size < b.size) a to b else b to a
        return long.size == short.size + 1 && long.dropLast(1) == short && long.last() in roleLabels
    }

    /**
     * What a work disk is named after: "Microzine 12 (4am crack) work
     * disk.dsk" is "microzine 12 (4am crack)". Null if it isn't a work disk.
     */
    fun workPrefix(fileName: String): String? {
        val stem = extension.replace(fileName.trim(), "").lowercase()
        val m = workDisk.find(stem) ?: return null
        return stem.substring(0, m.range.first).trim { it in TRIM }.ifEmpty { null }
    }

    /**
     * Whether [work] is the work disk of [disk]. 4am names it after the crack,
     * so the crack's name starts with the same words ("Microzine 12 (4am
     * crack) side A"). Exact text, unlike titles, so Microzine 1's work disk
     * doesn't go with Microzine 12.
     */
    fun isWorkOf(work: String, disk: String): Boolean {
        val p = workPrefix(work) ?: return false
        if (workPrefix(disk) != null) return false
        val stem = extension.replace(disk.trim(), "").lowercase()
        return stem.startsWith(p) && (stem.length == p.length || !stem[p.length].isLetterOrDigit())
    }

    /**
     * The disks to offer for [current] out of [names] (the disk images in its
     * folder), [current] first: the same game's other disks by name, or else
     * the whole folder, closest names first.
     */
    fun disksToOffer(current: String, names: List<String>): List<String> {
        val others = names.filter { it != current }
        val currentTitle = title(current)
        val titles = others.associateWith { title(it) }
        val sameGame = others.filter {
            sameGame(currentTitle, titles.getValue(it)) || isWorkOf(it, current) || isWorkOf(current, it)
        }
        if (sameGame.isNotEmpty()) return listOf(current) + sameGame.sortedBy { it.lowercase() }
        val closest = compareBy<String>(
            { -commonPrefix(currentTitle.joinToString(""), titles.getValue(it).joinToString("")) },
            { -commonPrefix(currentTitle, titles.getValue(it)) },
            { editRatio(currentTitle.joinToString(""), titles.getValue(it).joinToString("")) },
            { it.lowercase() }
        )
        return listOf(current) + others.sortedWith(closest)
    }

    /**
     * Sorts [names] into games: lists of indexes into [names], each game in
     * the order its first disk appears. Disks are one game when linked
     * through any chain of [sameGame] matches (ultima_v ~ ultima_v_program ~
     * ultima_v_britannia), so the order of [names] doesn't matter.
     *
     * Only disks that share a bucket are compared: [sameGame] says yes only
     * when two titles are equal, or equal apart from their last word, or one
     * is the other plus a word. So each title goes in two buckets, itself and
     * itself minus its last word, and the work grows with the number of
     * disks rather than with its square.
     */
    fun groups(names: List<String>): List<List<Int>> {
        val titles = names.map(::title)
        val parent = IntArray(names.size) { it }
        fun find(i: Int): Int {
            var x = i
            while (parent[x] != x) {
                parent[x] = parent[parent[x]]
                x = parent[x]
            }
            return x
        }
        val buckets = HashMap<List<String>, MutableList<Int>>()
        titles.forEachIndexed { i, t ->
            if (t.isEmpty()) return@forEachIndexed
            buckets.getOrPut(t) { mutableListOf() } += i
            if (t.size > 1) buckets.getOrPut(t.dropLast(1)) { mutableListOf() } += i
        }
        for (members in buckets.values) {
            for (a in 1 until members.size) {
                for (b in 0 until a) {
                    val i = members[a]
                    val j = members[b]
                    if (find(i) != find(j) && sameGame(titles[i], titles[j])) {
                        parent[find(i)] = find(j)
                    }
                }
            }
        }
        // A 4am work disk goes with the crack it's named after (isWorkOf).
        val works = names.indices.filter { workPrefix(names[it]) != null }
        for (i in works) {
            for (j in names.indices) {
                if (j != i && find(i) != find(j) && isWorkOf(names[i], names[j])) {
                    parent[find(i)] = find(j)
                }
            }
        }
        val byRoot = LinkedHashMap<Int, MutableList<Int>>()
        for (i in names.indices) byRoot.getOrPut(find(i)) { mutableListOf() } += i
        return byRoot.values.toList()
    }

    private fun commonPrefix(a: String, b: String): Int {
        var n = 0
        while (n < a.length && n < b.length && a[n] == b[n]) n++
        return n
    }

    private fun commonPrefix(a: List<String>, b: List<String>): Int {
        var n = 0
        while (n < a.size && n < b.size && a[n] == b[n]) n++
        return n
    }

    /** Levenshtein distance over the longer length: 0 is equal, 1 nothing alike. */
    private fun editRatio(a: String, b: String): Double {
        val longest = maxOf(a.length, b.length)
        if (longest == 0) return 0.0
        var previous = IntArray(b.length + 1) { it }
        var row = IntArray(b.length + 1)
        for (i in 1..a.length) {
            row[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                row[j] = minOf(previous[j] + 1, row[j - 1] + 1, previous[j - 1] + cost)
            }
            previous = row.also { row = previous }
        }
        return previous[b.length].toDouble() / longest
    }
}
