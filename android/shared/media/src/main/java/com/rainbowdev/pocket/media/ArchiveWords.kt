package com.rainbowdev.pocket.media

/**
 * What one game archive's file names say beyond the general rules
 * ([ArchiveTitles], [ArchiveNames]): its words for a disk's job, the
 * release noise it adds, and its own spellings. A family names its
 * archive's words; [COMMON] are those every archive shares.
 */
class ArchiveWords(
    /** Last words that name a disk's job, each with its label ("prog" is "Program"). */
    val diskLabels: Map<String, String>,
    /**
     * Of [diskLabels], those never part of a game's name: trusted after a
     * one-word title ("wizardry_boot") or as an extra word ("Rings of Zilfin" + "Boot").
     */
    val roleLabels: Set<String>,
    /** Words a title keeps in capitals ("3d", "usa"). */
    val keepUpper: Set<String>,
    /** Release noise the archive adds to names: never part of a title. */
    val noise: List<Regex> = emptyList(),
    /** Noise that comes after a disk number, not after the title ("demonswinter1_cracked"). */
    val suffixNoise: List<Regex> = emptyList(),
    /** Spellings read as other words before anything else, in lower case. */
    val spellings: Map<String, String> = emptyMap(),
    /**
     * A companion disk named after the disk it goes with ("Microzine 12 (4am
     * crack) work disk"), in lower case; null when the archive has none.
     */
    val companionDisk: Regex? = null
) {
    init {
        require(diskLabels.keys.containsAll(roleLabels)) { "Role labels ${roleLabels - diskLabels.keys} aren't disk labels" }
    }

    companion object {
        /** The words every archive shares: a disk's common jobs, and capitals no title loses. */
        val COMMON = ArchiveWords(
            diskLabels = mapOf(
                "boot" to "Boot", "program" to "Program", "prog" to "Program", "player" to "Player",
                "master" to "Master", "character" to "Character", "characters" to "Characters",
                "char" to "Character", "roster" to "Roster", "scenario" to "Scenario", "scen" to "Scenario",
                "data" to "Data", "save" to "Save", "game" to "Game", "play" to "Play",
                "xtra" to "Extra", "utilities" to "Utilities", "utility" to "Utility"
            ),
            roleLabels = setOf(
                "boot", "program", "scenario", "scen", "character", "characters", "char",
                "master", "player", "data", "utilities", "utility", "save", "game", "roster"
            ),
            keepUpper = setOf("usa", "ufo", "3d", "rpg", "abc", "bc", "hero")
        )
    }
}
