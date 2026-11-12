package com.pocket6502.apple.core

import com.rainbowdev.pocket.media.ArchiveDiskNaming
import com.rainbowdev.pocket.media.ArchiveWords

/**
 * How Apple II disks are named, as on the Asimov archive: the general rules
 * for archives' names ([ArchiveDiskNaming]) with Asimov's words. The rules
 * were tuned and checked against its ~6,000 disk names; tools/asimov's
 * matcher.py and names.py are Python copies the catalog is built with, and
 * MatcherParityTest checks they agree on every catalog name.
 */
object AsimovNaming {
    val WORDS = ArchiveWords(
        diskLabels = ArchiveWords.COMMON.diskLabels + mapOf(
            "dungeon" to "Dungeon", "dung" to "Dungeon", "dun" to "Dungeon", "town" to "Town", "towne" to "Towne",
            "castle" to "Castle", "keep" to "Keep", "dwelling" to "Dwelling", "dwell" to "Dwelling",
            "britannia" to "Britannia", "brit" to "Britannia", "br" to "Britannia",
            "underworld" to "Underworld", "under" to "Underworld", "galaxy" to "Galaxy", "galactic" to "Galactic"
        ),
        roleLabels = ArchiveWords.COMMON.roleLabels,
        keepUpper = ArchiveWords.COMMON.keepUpper + setOf("gs", "dos"),
        noise = listOf(
            """\b(?:gs\s+)?prodos(?:\s+gs)?\b""", """\bdos\b(?=\s*$)""", """\b\d+k\s+file\b""",
            """\bsan\s+inc\s+pack\b""", """\b4am\s+pack\b""", """\bwork\s+disk\b""",
            """\b(?:clean\s+)?crack(?:ed)?\b(?:\s+by\s+.*)?$""", """\bcompatiboot\b""",
            """[_\s](?:hr|f|f_hr)$""", """\bdisk\s+image\b"""
        ).map { Regex(it, RegexOption.IGNORE_CASE) },
        suffixNoise = listOf(
            """\b(?:clean\s+)?crack(?:ed)?\b(?:\s+by\s+.*)?$""", """[_\s](?:hr|f|f_hr)$"""
        ).map { Regex(it, RegexOption.IGNORE_CASE) },
        // "Jawbreaker ][" is Jawbreaker II, not Jawbreaker: a Roman ii, so a trailing "2" isn't taken for a disk number.
        spellings = mapOf("][" to " ii "),
        // 4am's "work disk", named after the crack it goes with.
        companionDisk = Regex("""\bwork\s+disk(?:\s*\d{1,2})?\b""")
    )

    val NAMING = ArchiveDiskNaming(WORDS)
}
