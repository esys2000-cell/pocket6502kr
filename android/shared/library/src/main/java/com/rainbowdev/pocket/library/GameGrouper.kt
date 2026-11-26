package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.DiskNames
import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.RomChoices
import com.rainbowdev.pocket.core.bootSlotFor
import com.rainbowdev.pocket.media.DiskNaming

/** One disk row of a game: a file in the folder, or a catalog disk that isn't there. */
data class LibraryDisk(
    /** The file in the folder; for a missing disk, the catalog's file name. */
    val fileName: String,
    val label: String?,
    val set: Int?,
    val boot: Boolean,
    val present: Boolean,
    /** A 4am work disk, docs or spare copy: never boots, never listed as missing. */
    val extra: Boolean = false,
    /** The name of its release ("4am crack"), when the game has several. */
    val release: String? = null,
    /** The ROM its release only runs on (the catalog's [DiskCatalog.Disk.rom]); null: any. */
    val rom: RomChoice? = null,
    /**
     * The disk the file holds, which decides the drive it goes in
     * ([DiskNames]); null when that isn't known (a zip not read).
     */
    val holds: String? = Packing.diskName(fileName)
)

/** The disks of one release of a game, for a heading on the game page. */
data class LibraryRelease(
    val set: Int?,
    /** "4am crack", "Release 3"; "Other disks" for ones the catalog doesn't know. */
    val name: String,
    val disks: List<LibraryDisk>
) {
    /** The disk BOOT on this heading starts: the catalog's boot disk, or its only playable one. */
    val bootDisk: LibraryDisk?
        get() = disks.firstOrNull { it.present && it.boot }
            ?: disks.filter { it.present && !it.extra }.singleOrNull()?.takeIf { disks.none { d -> d.boot } }
}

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
    /** The machine BOOT starts it on, and why ([CardMachine]). */
    val machine: CardMachine,
    val inCatalog: Boolean,
    /** The file BOOT uses, or null when it isn't known or isn't in the folder. */
    val bootDisk: String?,
    /** True when [bootDisk] comes from the catalog (or is the only disk), false for a guess. */
    val bootSure: Boolean,
    /** The label of the catalog's boot disk when it isn't in the folder. */
    val missingBootLabel: String?,
    /** The kind of the booting slot its boot disk goes in ([bootSlotFor]); null when no booting slot takes it. */
    val bootKind: MediaKind?,
    /** That slot's badge for its boot disk ([MediaSlot.badgeFor]); null for a floppy, or when no booting slot takes it. */
    val bootBadge: String? = bootKind?.badge,
    /** True when [bootDisk] is the disk the user picked (★ BOOT, or answering BOOT): it never asks then. */
    val bootChosen: Boolean = false,
    /** The disk BOOT would start without the user's pick (null: none, e.g. the boot disk is missing). */
    val usualBootDisk: String? = bootDisk,
    /** Whether BOOT would ask without the user's pick. */
    val usualBootAsks: Boolean = false,
    /** The ROM chosen on its page ([RomChoices]), one of its [bootGroups]', else AUTO; always AUTO when there's no choice. */
    val romChoice: GameChoice<RomChoice> = GameChoice.Default,
    /** The model chosen on its page, one of its [bootGroups]', else AUTO: its catalog's, else its family's last used (SYS → MODEL). Default while its machine is unknown. */
    val model: GameChoice<MachineModel> = GameChoice.Default,
    /** The model its catalog says it needs, by the catalog's name for it ([DiskCatalog.Game.model]); null: any. */
    val catalogModel: String? = null
) {
    /** The model group BOOT starts it on; null while its machine is [unknown][CardMachine.Unknown]. */
    val group: ModelGroup? get() = machine.group

    /**
     * The groups whose models BOOT can start it on: its [group] first, then
     * the others of that family whose drives take its disks (an Apple II
     * 5.25" game's II-to-IIe and IIgs). Empty while its machine is unknown.
     */
    val bootGroups: List<ModelGroup> get() = group?.let(machine::groupsWith).orEmpty()

    /**
     * The groups AUTO may start it on: its [group] first, then the others of
     * [bootGroups] that run its software (an Apple II game's IIgs; a IIgs
     * game's none). Empty while its machine is unknown.
     */
    val autoGroups: List<ModelGroup> get() = group?.let(machine::autoGroupsWith).orEmpty()

    /**
     * The ROM BOOT starts [fileName] (one of its disks) on: the one the user
     * chose, else the one that disk's release only runs on (the catalog's);
     * null: AUTO, the first of the choices that's there.
     */
    fun romChoiceFor(fileName: String): RomChoice? = when (romChoice) {
        is GameChoice.Own -> romChoice.value
        GameChoice.Default -> disks.firstOrNull { it.fileName.equals(fileName, ignoreCase = true) }?.rom
    }

    /** The disk the card's file [fileName] holds ([LibraryDisk.holds]); null when that isn't known. */
    fun diskIn(fileName: String): String? = disks.firstOrNull { it.fileName == fileName }?.holds

    /**
     * The model its catalog names ([catalogModel]), as one of [models] of
     * SYS's variant ([last]: the TV standard SYS → MODEL has); null when it
     * names none, none its group has, or its machine is unknown.
     */
    fun catalogModelOf(models: ModelCatalog, last: LastModels): MachineModel? {
        val group = group ?: return null
        return catalogModel?.let { models.catalogModel(it, last.forFamily(group.family)) }
    }

    /** The model BOOT starts it on: its own, else AUTO's ([autoModel]); null while its machine is unknown. */
    fun startsOn(models: ModelCatalog, last: LastModels): MachineModel? {
        if (group == null) return null
        return last.forGame(autoGroups, model, catalogModelOf(models, last))
    }

    /** AUTO's model, whatever is chosen: its catalog's, else its family's last used ([LastModels.auto]); null while its machine is unknown. */
    fun autoModel(models: ModelCatalog, last: LastModels): MachineModel? {
        if (group == null) return null
        return last.auto(autoGroups, catalogModelOf(models, last))
    }

    val presentDisks: List<LibraryDisk> get() = disks.filter { it.present }
    val missingDisks: List<LibraryDisk> get() = disks.filter { !it.present }
    val fullTitle: String get() = if (subtitle != null) "$title: $subtitle" else title

    /**
     * The disks that can be made the boot disk (★ BOOT on their row): the
     * card's own disks here that start the game; extras only when that's all
     * there is. Empty when there's nothing to choose between.
     */
    val bootChoices: List<LibraryDisk>
        get() = presentDisks.filter { !it.extra || presentDisks.all { d -> d.extra } }.takeIf { it.size > 1 }.orEmpty()

    /**
     * What to save when the user makes [fileName] the boot disk: the name, or
     * null when it's the disk BOOT starts anyway, so no edit is kept and the
     * card follows the catalog (or its only disk) again.
     */
    fun bootPick(fileName: String): String? =
        if (fileName == usualBootDisk && !usualBootAsks) null else fileName

    /**
     * ▶ BOOT asks which disk instead of starting one: its disk is only a
     * guess and the user hasn't picked one. Any other disk on the card is
     * picked with its ☆ BOOT.
     */
    val bootAsks: Boolean get() = !bootChosen && !bootSure

    /**
     * The disks by release, in order, when they're from more than one of the
     * game's own releases (DISK_BROWSER_DESIGN.md section 4); empty otherwise,
     * so the page shows no headings. Disks the catalog doesn't know as this
     * game's don't count as a release: one moved onto a one-release card is
     * just another row. With two releases or more they go under "Other disks".
     */
    val releases: List<LibraryRelease>
        get() {
            val bySet = disks.groupBy { it.set }
            if (bySet.keys.count { it != null } < 2) return emptyList()
            return bySet.map { (set, ds) ->
                LibraryRelease(set, ds.firstNotNullOfOrNull { it.release } ?: if (set == null) "Other disks" else "Release $set", ds)
            }
        }
}

/**
 * A program's file for START A PROGRAM: [disk] the disk image's file name (lower
 * case, a card can have several), [file] the name exactly as in the DOS 3.3
 * catalog, [type] its type letter (A, I, B, T).
 */
data class StartFile(val disk: String, val file: String, val type: FileType)

/**
 * What the user chose for one card, by hand: kept under its id in
 * [LibraryEdits.choices], so a card's choices move and go together.
 */
data class CardChoices(
    /** The title the user gave it (RENAME). */
    val name: String? = null,
    /** The programs on its disk (PROGRAMS); an empty list means "one program"; null: the catalog's. */
    val programs: List<String>? = null,
    /**
     * Program → the file START A PROGRAM starts for it: programs moved
     * across from a disk's file list, or linked, in PROGRAMS (schema 2).
     */
    val starts: Map<String, StartFile> = emptyMap(),
    /** The disk (file name, lower case) the user picked when BOOT asked which; BOOT starts it from then on without asking. */
    val boot: String? = null,
    /**
     * The label of the ROM the user chose for it (ROM on its page;
     * [GameRules.romChoice]); null: AUTO. A label this version doesn't know
     * is AUTO here, and kept.
     */
    val rom: String? = null,
    /**
     * The stored id of the model the user chose for it (MODEL on its page);
     * null: SYS (SYS → MODEL's). An id not of the game's group reads as SYS
     * here, and is kept.
     */
    val model: Int? = null,
    /**
     * The [ModelGroup.id] of the machine the user chose for it (MACHINE on
     * its page, or the answer when BOOT asked); null: AUTO. One its disks
     * can't be, or this version doesn't know, is AUTO here, and kept.
     */
    val machine: String? = null
) {
    /** True when the user chose nothing: no entry is kept. */
    val isEmpty: Boolean get() = this == NONE

    /** These without what was about the disks [gone] (file names, lower case): BOOT's disk, START A PROGRAM's files on them. */
    fun withoutDisks(gone: Set<String>): CardChoices =
        copy(boot = boot?.takeUnless { it in gone }, starts = starts.filterValues { it.disk !in gone })

    companion object {
        val NONE = CardChoices()
    }
}

/**
 * What one folder's cards keep across UPDATE, which re-reads only its files:
 * what the user changed by hand, each card's in its [CardChoices] (RENAME,
 * PROGRAMS, the disk BOOT starts, ROM, MODEL, MACHINE), MOVE TO
 * TITLE…, the saved ids of home-made cards, and which download each file
 * came in.
 */
data class LibraryEdits(
    /** File name (lower case) → the game id it was moved to. */
    val moves: Map<String, String> = emptyMap(),
    /** File name (lower case) → the catalog disk it stands in for (AS WHICH DISK?). */
    val asDisk: Map<String, String> = emptyMap(),
    /**
     * File name (lower case) → the saved id of the home-made card it's on
     * (DISK_BROWSER_DESIGN.md section 4, "Home-made cards keep their id").
     * Written when such a card is first edited, so files coming and going
     * don't change its id, and its name, picture and moved disks stay.
     */
    val cards: Map<String, String> = emptyMap(),
    /**
     * File name (lower case) → the download it came in, as the id of the card
     * that download's files share ([GameGrouper.CARD_PREFIX] and the
     * download's own id). Written by the online library when a zip unpacks
     * several files, so a game whose file names the catalog can't place
     * stays one card ([GameGrouper.build]).
     */
    val downloads: Map<String, String> = emptyMap(),
    /** Game id → what the user chose for it; a card with no choices has no entry. */
    val choices: Map<String, CardChoices> = emptyMap()
) {
    /** What the user chose for the card [id]. */
    fun of(id: String): CardChoices = choices[id] ?: CardChoices.NONE

    /** These with the card [id]'s choices [change]d; a card left with none keeps no entry. */
    fun withCard(id: String, change: (CardChoices) -> CardChoices): LibraryEdits {
        val changed = change(of(id))
        return copy(choices = if (changed.isEmpty) choices - id else choices + (id to changed))
    }

    fun isMoved(fileName: String): Boolean = fileName.lowercase() in moves

    companion object {
        /** At most this many programs on one card (PROGRAMS). */
        const val MAX_PROGRAMS = 64
        /** The longest a program or a card's name can be: RENAME's limit. */
        const val MAX_TITLE_CHARS = 80

        /** A programs list as it's kept: trimmed, cut to the limits, no blanks or repeats. */
        fun cleanPrograms(programs: List<String>): List<String> =
            programs.map { it.trim().take(MAX_TITLE_CHARS).trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .take(MAX_PROGRAMS)
    }

    /** A download's files, just [saved] into the folder, share the card [cardId] from now on. */
    fun withDownload(saved: DownloadSaved, cardId: String): LibraryEdits =
        if (!saved.sharesACard) this else copy(downloads = downloads + saved.files.associate { it.lowercase() to cardId })

    /** [edits] without what was kept for deleted files; [goneCards]: the home-made cards no file is on now, whose pictures go too. */
    data class WithoutFiles(val edits: LibraryEdits, val goneCards: Set<String>)

    /**
     * DELETE took [deleted] (file names) out of the folder: what's kept for
     * them goes (MOVE TO TITLE…, AS WHICH DISK?, card ids, the download
     * they came in, the disk BOOT starts, START A PROGRAM's files on them),
     * and so does a home-made card none of the folder's other files is on,
     * with its name and settings. A catalog game's settings stay: its files
     * may come back.
     */
    fun withoutFiles(deleted: Collection<String>): WithoutFiles {
        val gone = deleted.mapTo(HashSet()) { it.lowercase() }
        val kept = copy(moves = moves - gone, asDisk = asDisk - gone, cards = cards - gone, downloads = downloads - gone)
        val stillOn = (kept.moves.values + kept.cards.values + kept.downloads.values).toSet()
        // A card named after its file has no edits or picture: its first edit gives it a saved id.
        val wasOn = gone.flatMap { listOfNotNull(moves[it], cards[it], downloads[it]) }
        val goneCards = wasOn.filter { it.startsWith(GameGrouper.LOCAL_PREFIX) && it !in stillOn }.toSet()
        val choicesKept = (choices - goneCards).mapValues { (_, c) -> c.withoutDisks(gone) }.filterValues { !it.isEmpty }
        return WithoutFiles(kept.copy(choices = choicesKept), goneCards)
    }

    /** PUT BACK: forgets the move, so the disk goes where the catalog or matcher puts it. */
    fun withoutMove(fileName: String): LibraryEdits {
        val key = fileName.lowercase()
        return copy(moves = moves - key, asDisk = asDisk - key)
    }

    /**
     * Gives [game] a saved id if it's a home-made card that hasn't one yet:
     * its disks are written to [cards], and its choices and moves follow.
     * Returns the edits and the card's id from now on (unchanged for catalog
     * games and cards that already have one).
     */
    fun pin(game: LibraryGame, newId: () -> String = GameGrouper::newCardId): Pair<LibraryEdits, String> {
        if (!GameGrouper.needsPin(game.id)) return this to game.id
        val id = newId()
        val own = game.presentDisks.map { it.fileName.lowercase() }.filter { it !in moves }
        val chosen = choices[game.id]
        return copy(
            cards = cards + own.associateWith { id },
            moves = moves.mapValues { (_, to) -> if (to == game.id) id else to },
            choices = if (chosen == null) choices else choices - game.id + (id to chosen)
        ) to id
    }
}

/**
 * Sorts the disk files of one folder into games (DISK_BROWSER_DESIGN.md
 * section 8, "How the app uses it"). For each disk, the first rule that
 * applies: the user's MOVE TO TITLE…; its file name in the catalog; the
 * download it came in, joining the card of that download's other files;
 * else the matcher, joining a catalog game of the same folder when the
 * titles match.
 */
object GameGrouper {

    const val LOCAL_PREFIX = "local:"

    /**
     * Saved ids of home-made cards: "local:/" + a UUID. A file name can't
     * contain "/", so these never clash with [localId].
     */
    const val CARD_PREFIX = "local:/"

    fun localId(fileName: String) = LOCAL_PREFIX + fileName.lowercase()

    fun newCardId(): String = CARD_PREFIX + java.util.UUID.randomUUID()

    /** A home-made card whose id still comes from a file name. */
    fun needsPin(id: String) = id.startsWith(LOCAL_PREFIX) && !id.startsWith(CARD_PREFIX)

    /**
     * The folder's cards. [diskGroups]: file name (lower case) → the model
     * group its disk was found to be for ([GameRules.groupBySize],
     * [GameRules.groupByContents]); a card the catalog doesn't know starts on
     * the group of the first of its disks that has one. [disks]: the disk
     * each file holds (a zip's as the folder's listing read it).
     */
    fun build(
        fileNames: List<String>,
        catalog: DiskCatalog,
        rules: GameRules,
        roms: RomChoices,
        models: ModelCatalog,
        slots: List<MediaSlot>,
        edits: LibraryEdits = LibraryEdits(),
        folder: FolderFiles = FolderFiles.BY_NAME
    ): List<LibraryGame> {
        val folderRules = rules.forFolder(folder)
        val disks = folder.disks
        val names = fileNames.distinct()
        val gameOf = HashMap<String, String>(names.size * 2)

        // 1. MOVE TO TITLE… always wins.
        val free = ArrayList<String>(names.size)
        for (name in names) {
            val moved = edits.moves[name.lowercase()]
            if (moved != null) gameOf[name] = moved else free += name
        }

        // The catalog's game of each free file it knows, looked up once.
        val catalogGameOf = free.mapNotNull { name -> catalog.disk(name)?.let { name to it.gameId } }.toMap()

        // 2. A download's files the catalog doesn't know join the card of the
        // download's others: its one catalog game, else a card of their own.
        // With several catalog games in it, the matcher decides.
        free.groupBy { edits.downloads[it.lowercase()] }.forEach { (download, files) ->
            if (download == null) return@forEach
            val (known, unknown) = files.partition { it in catalogGameOf }
            if (unknown.isEmpty()) return@forEach
            val catalogGames = known.map(catalogGameOf::getValue).distinct()
            val card = if (known.isEmpty()) download else catalogGames.singleOrNull() ?: return@forEach
            unknown.forEach { gameOf[it] = card }
            free -= unknown.toSet()
        }

        // 3. Names in the catalog keep their game; 4. the rest are grouped by
        // the matcher. A disk on a home-made card with a saved id stays on
        // it; the group's other new disks join that card.
        val groups = folderRules.naming.groups(free)
        for (group in groups) {
            val members = group.map { free[it] }
            val (known, unknown) = members.partition { it in catalogGameOf }
            known.forEach { gameOf[it] = catalogGameOf.getValue(it) }
            if (unknown.isEmpty()) continue
            val pinned = unknown.filter { it.lowercase() in edits.cards }
            pinned.forEach { gameOf[it] = edits.cards.getValue(it.lowercase()) }
            val rest = unknown - pinned.toSet()
            if (rest.isEmpty()) continue
            val catalogGames = known.map(catalogGameOf::getValue).distinct()
            // Several saved cards in one group: the one with the most disks here.
            val savedCard = pinned.groupingBy { gameOf.getValue(it) }.eachCount()
                .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .firstOrNull()?.key
            val target = catalogGames.singleOrNull() ?: savedCard ?: localId(rest.minBy { it.lowercase() })
            rest.forEach { gameOf[it] = target }
        }

        return names.groupBy { gameOf.getValue(it) }
            .map { (id, files) -> gameFor(id, files, catalog, folderRules, roms, models, slots, edits, disks) }
            .sortedWith(compareBy({ sortKey(it.title) }, { it.id }))
    }

    private fun sortKey(title: String): String {
        val t = title.lowercase()
        return if (t.startsWith("the ")) t.removePrefix("the ") else t
    }

    private fun gameFor(
        id: String,
        files: List<String>,
        catalog: DiskCatalog,
        rules: GameRules,
        roms: RomChoices,
        models: ModelCatalog,
        slots: List<MediaSlot>,
        edits: LibraryEdits,
        disks: DiskNames
    ): LibraryGame {
        val game = catalog.game(id)
        val machine = machineOf(id, files, game, rules, edits)
        val group = machine.group
        val bootGroups = group?.let(machine::groupsWith).orEmpty()

        val present = files.map { name ->
            val standIn = edits.asDisk[name.lowercase()]?.let(catalog::disk)?.takeIf { it.gameId == id }
            val entry = standIn ?: catalog.disk(name)?.takeIf { it.gameId == id }
            if (entry != null) {
                LibraryDisk(name, entry.label, entry.set, entry.boot && !entry.extra, present = true,
                    extra = entry.extra, release = game?.releaseName(entry.set), rom = group?.let { roms.choice(it, entry.rom) },
                    holds = disks.of(name))
            } else {
                LibraryDisk(name, rules.naming.diskLabel(name, files), null, boot = false, present = true, holds = disks.of(name))
            }
        }

        // Missing disks: the catalog disks of the sets the folder has disks
        // from, but not extras (a work disk or docs isn't needed to play).
        val covered = HashSet<String>()
        files.forEach { name ->
            covered += name.lowercase()
            edits.asDisk[name.lowercase()]?.let { covered += it }
        }
        val presentSets = present.mapNotNull { it.set }.toSet()
        val missing = if (game == null || presentSets.isEmpty()) emptyList() else {
            catalog.disksByGame[id].orEmpty()
                .filter { it.set in presentSets && it.fileName !in covered && !it.extra }
                .map {
                    LibraryDisk(it.fileName, it.label, it.set, it.boot, present = false,
                        release = game.releaseName(it.set), rom = group?.let { g -> roms.choice(g, it.rom) }, holds = disks.of(it.fileName))
                }
        }

        val ordered = (present + missing).sortedWith(
            compareBy<LibraryDisk>({ it.set ?: Int.MAX_VALUE }, { if (it.boot) 0 else 1 }, { if (it.extra) 1 else 0 },
                { rules.naming.orderKey(it.label, it.fileName) })
        )

        // Which disk BOOT uses (section 6). Extras never: with several
        // releases, the first one (in catalog order) that has its boot disk.
        var bootDisk: String? = null
        var bootSure = false
        var missingBoot: String? = null
        val playable = present.filter { !it.extra }
        // The card's own disks (the catalog knows them as this game's). A disk
        // moved in from another game is only a candidate when there are none:
        // its own game's "Disk 1" mustn't win BOOT over this game's disk.
        val own = playable.filter { it.set != null }
        val candidates = own.ifEmpty { playable }
        val catalogBoot = ordered.firstOrNull { it.present && it.boot }
        when {
            present.size == 1 && !present[0].extra -> { bootDisk = present[0].fileName; bootSure = true }
            catalogBoot != null -> { bootDisk = catalogBoot.fileName; bootSure = true }
            missing.any { it.boot } -> missingBoot = missing.first { it.boot }.label ?: "Boot"
            candidates.size == 1 -> { bootDisk = candidates[0].fileName; bootSure = true }
            else -> bootDisk = rules.naming.guessBoot((candidates.ifEmpty { present }).map { it.fileName to it.label })
        }
        val usualDisk = bootDisk
        val usualAsks = !bootSure
        // The disk the user picked (★ BOOT, or answering BOOT) wins over the
        // catalog and the rest, while it's still on the card.
        val chosen = edits.of(id).boot?.let { pick -> present.firstOrNull { it.fileName.lowercase() == pick } }
        if (chosen != null) { bootDisk = chosen.fileName; bootSure = true; missingBoot = null }
        // Its kind: where BOOT puts its disk (when that isn't known yet, its first one would go).
        val kindDisk = if (bootDisk != null) present.firstOrNull { it.fileName == bootDisk }
            else playable.firstOrNull() ?: present.firstOrNull()
        val kindFile = kindDisk?.holds
        // The machine's own drives: another machine's may take the same format.
        val machineSlots = (machine.group ?: (machine as? CardMachine.Unknown)?.tied?.firstOrNull())
            ?.let { models.modelsOf(it).firstOrNull()?.slots } ?: slots
        val bootSlot = kindFile?.let(machineSlots::bootSlotFor)

        val rawTitle = edits.of(id).name ?: game?.title ?: bestTitle(files, rules.naming)
        val (title, subtitle) = splitSubtitle(rawTitle)
        return LibraryGame(
            id = id,
            title = title,
            subtitle = subtitle,
            tags = files.flatMap(rules.naming::tags).distinct().take(3),
            disks = ordered,
            contains = edits.of(id).programs ?: game?.contains.orEmpty(),
            machine = machine,
            inCatalog = game != null,
            bootDisk = bootDisk,
            bootSure = bootSure,
            missingBootLabel = missingBoot,
            bootKind = bootSlot?.kind,
            bootBadge = kindFile?.let { bootSlot?.badgeFor(it) },
            bootChosen = chosen != null,
            usualBootDisk = usualDisk,
            usualBootAsks = usualAsks,
            romChoice = GameChoice.of(bootGroups.firstNotNullOfOrNull { roms.choice(it, edits.of(id).rom) }),
            model = GameChoice.of(edits.of(id).model?.let(models::byStoredId)?.takeIf { it.group in bootGroups }),
            catalogModel = game?.model
        )
    }

    /**
     * The machine a card of [files] starts on: the user's MACHINE, if its
     * disks could be that machine's; else the catalog's (a catalog game
     * naming none is its family's games' group, as its catalog is that
     * family's); else what its disks were recognised as, in the card's
     * order.
     */
    private fun machineOf(id: String, files: List<String>, game: DiskCatalog.Game?, rules: GameRules, edits: LibraryEdits): CardMachine {
        val fromFiles = CardMachine.of(files.map(rules::machineOf))
        val candidates = fromFiles.candidates
        val auto = if (game != null) CardMachine.Named(game.machine?.let(rules::groupNamed) ?: rules.gamesGroupFor(files.first()), candidates)
            else fromFiles
        return edits.of(id).machine?.let(rules::group)?.takeIf { it in candidates }?.let { CardMachine.Chosen(it, candidates, auto) } ?: auto
    }

    /** "Might and Magic: Secret of the Inner Sanctum" → name and subtitle. */
    fun splitSubtitle(title: String): Pair<String, String?> {
        val i = title.indexOf(": ")
        if (i <= 0) return title to null
        return title.substring(0, i).trim() to title.substring(i + 2).trim().ifEmpty { null }
    }

    /** The commonest readable title among the files, preferring ones with spaces. */
    private fun bestTitle(files: List<String>, naming: DiskNaming): String {
        val counts = files.map(naming::displayTitle).groupingBy { it }.eachCount()
        return counts.entries.sortedWith(
            compareByDescending<Map.Entry<String, Int>> { ' ' in it.key }
                .thenByDescending { it.value }
                .thenBy { it.key.lowercase() }
        ).first().key
    }
}
