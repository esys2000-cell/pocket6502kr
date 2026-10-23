package com.pocket6502.disk.library

import com.pocket6502.disk.DiskSetMatcher

/** One disk row of a game: a file in the folder, or a catalog disk that isn't there. */
data class LibraryDisk(
    /** The file in the folder; for a missing disk, the catalog's file name. */
    val fileName: String,
    val label: String?,
    val set: Int?,
    val boot: Boolean,
    val present: Boolean
)

/** One card in the grid: a game, made of one or more disks. */
data class LibraryGame(
    /** The catalog's game id, or "local:" + a file name for games the catalog doesn't know. */
    val id: String,
    val title: String,
    val subtitle: String?,
    val tags: List<String>,
    /** Present and missing disks, in order. */
    val disks: List<LibraryDisk>,
    /** The games on a compilation disk; empty for one game. */
    val contains: List<String>,
    val isIIgs: Boolean,
    val inCatalog: Boolean,
    /** The file BOOT uses, or null when it isn't known or isn't in the folder. */
    val bootDisk: String?,
    /** True when [bootDisk] comes from the catalog (or is the only disk), false for a guess. */
    val bootSure: Boolean,
    /** The label of the catalog's boot disk when it isn't in the folder. */
    val missingBootLabel: String?,
    val isHardDisk: Boolean
) {
    val presentDisks: List<LibraryDisk> get() = disks.filter { it.present }
    val missingDisks: List<LibraryDisk> get() = disks.filter { !it.present }
    val fullTitle: String get() = if (subtitle != null) "$title: $subtitle" else title
}

/** What the user changed by hand in one folder: RENAME and MOVE TO TITLE…. */
data class LibraryEdits(
    /** File name (lower case) → the game id it was moved to. */
    val moves: Map<String, String> = emptyMap(),
    /** File name (lower case) → the catalog disk it stands in for (AS WHICH DISK?). */
    val asDisk: Map<String, String> = emptyMap(),
    /** Game id → the title the user gave it. */
    val renames: Map<String, String> = emptyMap()
) {
    fun isMoved(fileName: String): Boolean = fileName.lowercase() in moves

    /** PUT BACK: forgets the move, so the disk goes where the catalog or matcher puts it. */
    fun withoutMove(fileName: String): LibraryEdits {
        val key = fileName.lowercase()
        return copy(moves = moves - key, asDisk = asDisk - key)
    }
}

/**
 * Sorts the disk files of one folder into games (DISK_BROWSER_DESIGN.md
 * section 8, "How the app uses it"). For each disk, the first rule that
 * applies: the user's MOVE TO TITLE…; its file name in the catalog; else the
 * matcher, joining a catalog game of the same folder when the titles match.
 */
object GameGrouper {

    const val LOCAL_PREFIX = "local:"

    fun localId(fileName: String) = LOCAL_PREFIX + fileName.lowercase()

    fun build(fileNames: List<String>, catalog: DiskCatalog, edits: LibraryEdits = LibraryEdits()): List<LibraryGame> {
        val names = fileNames.distinct()
        val gameOf = HashMap<String, String>(names.size * 2)

        // 1. MOVE TO TITLE… always wins.
        val free = ArrayList<String>(names.size)
        for (name in names) {
            val moved = edits.moves[name.lowercase()]
            if (moved != null) gameOf[name] = moved else free += name
        }

        // 2. Names in the catalog keep their game; 3. the rest are grouped by the matcher.
        val groups = DiskSetMatcher.groups(free)
        for (group in groups) {
            val members = group.map { free[it] }
            val known = members.filter { catalog.disk(it) != null }
            known.forEach { gameOf[it] = catalog.disk(it)!!.gameId }
            val unknown = members.filter { catalog.disk(it) == null }
            if (unknown.isEmpty()) continue
            val catalogGames = known.map { catalog.disk(it)!!.gameId }.distinct()
            val target = catalogGames.singleOrNull() ?: localId(unknown.minBy { it.lowercase() })
            unknown.forEach { gameOf[it] = target }
        }

        return names.groupBy { gameOf.getValue(it) }
            .map { (id, files) -> gameFor(id, files, catalog, edits) }
            .sortedWith(compareBy({ sortKey(it.title) }, { it.id }))
    }

    private fun sortKey(title: String): String {
        val t = title.lowercase()
        return if (t.startsWith("the ")) t.removePrefix("the ") else t
    }

    private fun gameFor(id: String, files: List<String>, catalog: DiskCatalog, edits: LibraryEdits): LibraryGame {
        val game = catalog.game(id)
        val matcherBase = files.map(DiskSetMatcher::title).minByOrNull { it.size }.orEmpty()

        val present = files.map { name ->
            val standIn = edits.asDisk[name.lowercase()]?.let(catalog::disk)?.takeIf { it.gameId == id }
            val entry = standIn ?: catalog.disk(name)?.takeIf { it.gameId == id }
            if (entry != null) {
                LibraryDisk(name, entry.label, entry.set, entry.boot, present = true)
            } else {
                LibraryDisk(name, DiskNames.diskLabel(name, matcherBase), null, boot = false, present = true)
            }
        }

        // Missing disks: the catalog disks of the sets the folder has disks from.
        val covered = HashSet<String>()
        files.forEach { name ->
            covered += name.lowercase()
            edits.asDisk[name.lowercase()]?.let { covered += it }
        }
        val presentSets = present.mapNotNull { it.set }.toSet()
        val missing = if (game == null || presentSets.isEmpty()) emptyList() else {
            catalog.disksByGame[id].orEmpty()
                .filter { it.set in presentSets && it.fileName !in covered }
                .map { LibraryDisk(it.fileName, it.label, it.set, it.boot, present = false) }
        }

        val ordered = (present + missing).sortedWith(
            compareBy<LibraryDisk>({ it.set ?: Int.MAX_VALUE }, { if (it.boot) 0 else 1 }, { DiskNames.orderKey(it.label, it.fileName) })
        )

        // Which disk BOOT uses (section 6).
        var bootDisk: String? = null
        var bootSure = false
        var missingBoot: String? = null
        val catalogBoot = present.firstOrNull { it.boot }
        when {
            present.size == 1 -> { bootDisk = present[0].fileName; bootSure = true }
            catalogBoot != null -> { bootDisk = catalogBoot.fileName; bootSure = true }
            missing.any { it.boot } -> missingBoot = missing.first { it.boot }.label ?: "Boot"
            else -> bootDisk = DiskNames.guessBoot(present.map { it.fileName to it.label })
        }

        val rawTitle = edits.renames[id] ?: game?.title ?: bestTitle(files)
        val (title, subtitle) = DiskNames.splitSubtitle(rawTitle)
        return LibraryGame(
            id = id,
            title = title,
            subtitle = subtitle,
            tags = files.flatMap(DiskNames::tags).distinct().take(3),
            disks = ordered,
            contains = game?.contains.orEmpty(),
            isIIgs = game?.isIIgs == true,
            inCatalog = game != null,
            bootDisk = bootDisk,
            bootSure = bootSure,
            missingBootLabel = missingBoot,
            isHardDisk = files.any { it.substringAfterLast('.', "").lowercase() == "hdv" }
        )
    }

    /** The commonest readable title among the files, preferring ones with spaces. */
    private fun bestTitle(files: List<String>): String {
        val counts = files.map(DiskNames::displayTitle).groupingBy { it }.eachCount()
        return counts.entries.sortedWith(
            compareByDescending<Map.Entry<String, Int>> { ' ' in it.key }
                .thenByDescending { it.value }
                .thenBy { it.key.lowercase() }
        ).first().key
    }
}
