package com.pocket6502.apple.disk.library

import com.pocket6502.apple.core.AppleLibrary
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleModel.Companion.APPLE_II_GROUP
import com.pocket6502.apple.core.AppleModel.Companion.IIGS_GROUP
import com.pocket6502.apple.core.AppleRoms
import com.pocket6502.apple.core.AppleSlots
import com.pocket6502.apple.core.AsimovNaming
import com.pocket6502.apple.core.IigsRom
import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.DiskNames
import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.library.CardChoices
import com.rainbowdev.pocket.library.CardMachine
import com.rainbowdev.pocket.library.Certainty
import com.rainbowdev.pocket.library.CombinedGameRules
import com.rainbowdev.pocket.library.DiskCatalog
import com.rainbowdev.pocket.library.FileMachine
import com.rainbowdev.pocket.library.FileMachines
import com.rainbowdev.pocket.library.FolderFiles
import com.rainbowdev.pocket.library.GameGrouper
import com.rainbowdev.pocket.library.LibraryDisk
import com.rainbowdev.pocket.library.LibraryEdits
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The library's cards on Pocket6502's catalogs and disk names: Asimov's Apple II and IIgs games as players have them. */
class GameGrouperTest {
    private companion object {
        /** Every Apple disk's machines: the II / IIe and the IIgs take them all. */
        val APPLES = listOf(APPLE_II_GROUP, IIGS_GROUP)
    }

    private val titleRules = AsimovNaming.NAMING.titles
    private val nameRules = AsimovNaming.NAMING.names

    private val catalog: DiskCatalog by lazy {
        DiskCatalog.of(rules.catalogAssets) { File("src/main/assets/$it").readText() }
    }

    private val rules = AppleLibrary.rules

    private fun build(vararg names: String, edits: LibraryEdits = LibraryEdits()) =
        GameGrouper.build(names.toList(), catalog, rules, AppleRoms.catalog, AppleModel.CATALOG, AppleSlots.ALL, edits)

    /** The Apple as the app has it: its files recognised ([FileMachines]), a II's or a IIgs's. */
    private val appleRules = CombinedGameRules(FileMachines(listOf(FileMachines.Family(rules, AppleModel.CATALOG))))

    /** Cards of [names], each of [recognised] (file name → group) recognised as that group's by its files; the rest not looked at yet. */
    private fun buildWithGroups(names: List<String>, recognised: Map<String, ModelGroup>, edits: LibraryEdits = LibraryEdits()) =
        GameGrouper.build(names, catalog, appleRules, AppleRoms.catalog, AppleModel.CATALOG, AppleSlots.ALL, edits, FolderFiles(DiskNames.BY_NAME,
            recognised.mapValues { (_, group) -> FileMachine.Known(group, Certainty.BY_SIGNATURE, APPLES) }))

    @Test
    fun catalogLoads() {
        assertTrue(catalog.games.size > 2000)
        assertTrue(catalog.disks.size > 5000)
        assertEquals("ultima-v-warriors-of-destiny", catalog.disk("ULTIMA_V_PROGRAM.DSK")?.gameId)
    }

    /**
     * The IIgs catalog is read with the Apple II one: its games are IIgs
     * games, and the IIgs disks Asimov files with the Apple II games (San
     * Inc's packs) are in it, as releases of the same game.
     */
    @Test
    fun bothCatalogsLoadAsOne() {
        val alienMind = catalog.disk("Alien Mind Dk1.2mg")!!.gameId
        assertEquals("IIgs", catalog.game(alienMind)!!.machine)
        assertEquals(alienMind, catalog.disk("alien mind GS PRODOS (san inc pack).po")?.gameId)
        assertTrue(catalog.games.values.count { it.machine == "IIgs" } > 300)
        // A zip of one disk is listed under its own name too: the app runs it unzipped.
        assertEquals(catalog.disk("Arkanoid.2mg")?.gameId, catalog.disk("Arkanoid.zip")?.gameId)
    }

    /** Two catalogs that both list a disk are a build mistake, not a merge. */
    /** A card's kind is where BOOT puts its disk: a hard disk's slot for a .hdv, D1's for a floppy. */
    @Test
    fun aCardsKindIsTheBootSlotOfItsDisk() {
        assertEquals(MediaKind.HARD_DISK, build("Total Replay.hdv").single().bootKind)
        assertEquals(MediaKind.FLOPPY, build("Karateka.dsk").single().bootKind)
        assertEquals(MediaKind.FLOPPY, build("Karateka.dsk.gz").single().bootKind)
    }

    /** A zip's kind is its disk's, as the folder's listing read it; a zip not read has none yet. */
    @Test
    fun aZipsKindIsItsDisks() {
        val disks = DiskNames(mapOf("Total Replay.zip" to "Total Replay.hdv"))
        val card = GameGrouper.build(listOf("Total Replay.zip"), catalog, rules, AppleRoms.catalog, AppleModel.CATALOG, AppleSlots.ALL,
            folder = FolderFiles(disks, emptyMap())).single()
        assertEquals(MediaKind.HARD_DISK, card.bootKind)
        assertEquals("Total Replay.hdv", card.disks.single().holds)
        assertNull(build("Karateka.zip").single().bootKind)
    }

    @Test(expected = IllegalArgumentException::class)
    fun overlappingCatalogsFail() {
        val one = DiskCatalog(mapOf("g" to DiskCatalog.Game("g", "G")), mapOf("g.dsk" to DiskCatalog.Disk("g.dsk", "g")))
        one + DiskCatalog(emptyMap(), mapOf("g.dsk" to DiskCatalog.Disk("g.dsk", "h")))
    }

    /** A release that only runs on ROM 01 boots on it under AUTO; the user's choice still wins. */
    @Test
    fun aRomOneOnlyReleaseBootsOnRomOne() {
        val game = build("Alien Mind Dk1.2mg", "Alien Mind Dk2.2mg").single()
        assertEquals(IigsRom.ROM_01, game.romChoiceFor("Alien Mind Dk1.2mg"))
        val chosen = build("Alien Mind Dk1.2mg", edits = LibraryEdits(choices = mapOf(game.id to CardChoices(rom = "03")))).single()
        assertEquals(IigsRom.ROM_03, chosen.romChoiceFor("Alien Mind Dk1.2mg"))
        // Another release of the same game, with no mark: AUTO.
        assertNull(build("alien mind GS PRODOS (san inc pack).po").single().romChoiceFor("alien mind GS PRODOS (san inc pack).po"))
    }

    /** A game's MODEL is the one chosen on its page, of its own group; any other reads as SYS. */
    @Test
    fun aGameStartsOnTheModelChosenForItOfItsGroup() {
        val game = build("Karateka.dsk").single()
        assertEquals("SYS until one is chosen", GameChoice.Default, game.model)
        val chosen = build("Karateka.dsk", edits = LibraryEdits(choices = mapOf(game.id to CardChoices(model = AppleModel.II_PLUS.storedId)))).single()
        assertEquals(GameChoice.Own(AppleModel.II_PLUS), chosen.model)
        val ofTheIigs = build("Karateka.dsk", edits = LibraryEdits(choices = mapOf(game.id to CardChoices(model = AppleModel.IIGS.storedId)))).single()
        assertEquals("the IIgs isn't an Apple II game's model", GameChoice.Default, ofTheIigs.model)
    }

    /** "and" is where a compilation splits, never a title of its own. */
    @Test
    fun compilationAndIsNotATitle() {
        val game = build("Spyhunter_and_mario.dsk").single()
        assertEquals(listOf("Spy Hunter", "Mario"), game.contains)
    }

    /** Buckets give the same groups as comparing every pair (as build_catalog.py does),
     *  work disks joining the crack they're named after. */
    @Test
    fun bucketsMatchEveryPair() {
        val names = catalog.disks.keys.take(1500)
        val titles = names.map(titleRules::title)
        val parent = IntArray(names.size) { it }
        fun find(i: Int): Int { var x = i; while (parent[x] != x) x = parent[x]; return x }
        for (i in names.indices) for (j in 0 until i) {
            if (titleRules.sameGame(titles[i], titles[j])) parent[find(i)] = find(j)
        }
        for (i in names.indices) for (j in names.indices) {
            if (i != j && titleRules.isCompanionOf(names[i], names[j])) parent[find(i)] = find(j)
        }
        val pairwise = names.indices.groupBy(::find).values.map { it.toSet() }.toSet()
        val buckets = titleRules.groups(names).map { it.toSet() }.toSet()
        assertEquals(pairwise, buckets)
    }

    @Test
    fun linksThroughAChain() {
        val groups = titleRules.groups(listOf("ultima_v.dsk", "ultima_v_program.dsk", "ultima_v_britannia.dsk"))
        assertEquals(1, groups.size)
    }

    @Test
    fun ultimaVWithMissingDisks() {
        val games = build(
            "ultima_v_britannia.dsk", "ultima_v_dungeon.dsk", "ultima_v_dwelling.dsk",
            "ultima_v_keep.dsk", "ultima_v_underworld.dsk"
        )
        assertEquals(1, games.size)
        val g = games[0]
        assertEquals("Ultima V", g.title)
        assertEquals("Warriors of Destiny", g.subtitle)
        assertEquals(5, g.presentDisks.size)
        assertEquals(setOf("Program", "Castle", "Towne"), g.missingDisks.map { it.label }.toSet())
        assertNull(g.bootDisk)
        assertEquals("Program", g.missingBootLabel)
    }

    @Test
    fun catalogBootDisk() {
        val g = build("ultima_v_program.dsk", "ultima_v_britannia.dsk").single()
        assertEquals("ultima_v_program.dsk", g.bootDisk)
        assertTrue(g.bootSure)
        assertEquals("Program", g.disks.first().label)
        assertFalse(g.bootChosen)
    }

    /** CHANGE on a catalog card: the user's disk wins; the catalog's is kept for the undo. */
    @Test
    fun pickOverridesTheCatalogBootDisk() {
        val files = arrayOf("ultima_v_program.dsk", "ultima_v_britannia.dsk")
        val id = build(*files).single().id
        val g = build(*files, edits = LibraryEdits(choices = mapOf(id to CardChoices(boot = "ultima_v_britannia.dsk")))).single()
        assertEquals("ultima_v_britannia.dsk", g.bootDisk)
        assertTrue(g.bootChosen)
        assertEquals("ultima_v_program.dsk", g.usualBootDisk)
        assertFalse(g.bootAsks)
    }

    /** ★ BOOT: on every disk that can start the game, and only when there's a choice. */
    @Test
    fun bootChoicesAreThePlayableDisksWhenThereIsAChoice() {
        assertEquals(emptyList<LibraryDisk>(), build("ultima_v_program.dsk").single().bootChoices)
        val g = build("ultima_v_program.dsk", "ultima_v_britannia.dsk").single()
        assertEquals(setOf("ultima_v_program.dsk", "ultima_v_britannia.dsk"), g.bootChoices.map { it.fileName }.toSet())
    }

    /** Making the usual disk the boot disk again keeps no edit: the card follows the catalog. */
    @Test
    fun pickingTheUsualDiskKeepsNoEdit() {
        val g = build("ultima_v_program.dsk", "ultima_v_britannia.dsk").single()
        assertEquals(null, g.bootPick("ultima_v_program.dsk"))
        assertEquals("ultima_v_britannia.dsk", g.bootPick("ultima_v_britannia.dsk"))
        // Where BOOT would ask, every pick is kept: there's no usual disk to fall back on.
        val guess = build("Ultima V - Disk 1.dsk", "Ultima V - Disk 2.dsk").single()
        assertEquals("Ultima V - Disk 1.dsk", guess.bootPick("Ultima V - Disk 1.dsk"))
    }

    @Test
    fun renamedDiskJoinsTheCatalogGameWhenTheTitleMatches() {
        val g = build("ultima_v_program.dsk", "ultima_v_britannia.dsk", "Ultima V - Towne.dsk").single()
        assertEquals(3, g.presentDisks.size)
        assertTrue(g.presentDisks.any { it.fileName == "Ultima V - Towne.dsk" })
    }

    @Test
    fun anUnpackedAsimovZipIsOneCardWithBothDisks() {
        // What the Asimov browser saves from "A Question of Scruples (4am crack).zip".
        val g = build(
            "A Question of Scruples (4am crack) - Disk A (Program Disk).dsk",
            "A Question of Scruples (4am crack) - Disk B (Questions Disk).dsk"
        ).single()
        assertEquals(2, g.presentDisks.size)
    }

    @Test
    fun renamedSetWithConsistentNamesIsOneCard() {
        val g = build("Ultima V - Disk 1.dsk", "Ultima V - Disk 2.dsk", "Ultima V - Disk 3.dsk").single()
        assertFalse(g.inCatalog)
        assertEquals("Ultima V", g.title)
        assertEquals(listOf("Disk 1", "Disk 2", "Disk 3"), g.disks.map { it.label })
        assertEquals("Ultima V - Disk 1.dsk", g.bootDisk)
        assertFalse(g.bootSure)
        assertTrue("a guess: BOOT asks", g.bootAsks)
    }

    /** BOOT's question answered once: that disk boots from then on, no asking. */
    @Test
    fun pickedBootDiskIsRememberedAndNeverGuessed() {
        val files = arrayOf("Ultima V - Disk 1.dsk", "Ultima V - Disk 2.dsk", "Ultima V - Disk 3.dsk")
        val card = build(*files).single()
        val (pinned, cardId) = LibraryEdits().pin(card, ::id)
        val edits = pinned.withCard(cardId) { it.copy(boot = "ultima v - disk 2.dsk") }
        val g = build(*files, edits = edits).single()
        assertEquals("Ultima V - Disk 2.dsk", g.bootDisk)
        assertTrue(g.bootChosen)
        assertFalse(g.bootAsks)
        assertTrue("without the pick, BOOT would ask", g.usualBootAsks)
        // The picked disk gone from the folder: back to asking.
        val gone = build("Ultima V - Disk 1.dsk", "Ultima V - Disk 3.dsk", edits = edits).single()
        assertFalse(gone.bootChosen)
        assertTrue(gone.bootAsks)
    }

    /** A pick made before the card had a saved id moves to the saved id. */
    @Test
    fun pinCarriesTheBootPick() {
        val card = build(*quest).single()
        val (pinned, cardId) = LibraryEdits(choices = mapOf(card.id to CardChoices(boot = "my quest - disk 3.dsk"))).pin(card, ::id)
        assertEquals(mapOf(cardId to CardChoices(boot = "my quest - disk 3.dsk")), pinned.choices)
        assertEquals("My Quest - Disk 3.dsk", build(*quest, edits = pinned).single().bootDisk)
    }

    @Test
    fun wastelandRenamedBootDiskIsItsOwnCardUntilMoved() {
        val files = arrayOf("wastboot_mydisk.dsk", "wastmst1.dsk", "wastmst2.dsk", "wastmst3.dsk", "wastmst4.dsk")
        val before = build(*files)
        assertEquals(2, before.size)
        val wasteland = before.first { it.inCatalog }
        assertEquals("Boot", wasteland.missingBootLabel)

        val after = build(
            *files,
            edits = LibraryEdits(
                moves = mapOf("wastboot_mydisk.dsk" to wasteland.id),
                asDisk = mapOf("wastboot_mydisk.dsk" to "wastboot.dsk")
            )
        ).single()
        assertEquals("wastboot_mydisk.dsk", after.bootDisk)
        assertTrue(after.missingDisks.isEmpty())
    }

    /**
     * A disk moved onto a card never outranks the card's own disk for BOOT,
     * however its name reads ("Disk 1" used to win the guess over bandits.dsk).
     */
    @Test
    fun movedInDiskNeverBecomesTheBootDisk() {
        val bandits = build(
            "bandits.dsk", "boulderdash_1.dsk",
            edits = LibraryEdits(moves = mapOf("boulderdash_1.dsk" to "bandits"))
        ).single { it.id == "bandits" }
        assertEquals(2, bandits.presentDisks.size)
        assertEquals("bandits.dsk", bandits.bootDisk)
        assertTrue("its only own disk: no guess", bandits.bootSure)
        // One release of its own: no headings, the moved disk is just a row (last).
        assertTrue(bandits.releases.isEmpty())
        assertEquals("boulderdash_1.dsk", bandits.disks.last().fileName)
        // BOOT starts the card's own disk at once; the moved one is picked with its ☆ BOOT.
        assertFalse(bandits.bootAsks)
        assertEquals(2, bandits.bootChoices.size)
    }

    /** A card of one release, nothing added: BOOT starts at once, as before. */
    @Test
    fun bootStartsAtOnceWithoutAnAddedDisk() {
        val bandits = build("bandits.dsk").single()
        assertTrue(bandits.bootSure)
        assertFalse(bandits.bootAsks)
    }

    /** Two releases of its own: headings, and a moved disk under Other disks. */
    @Test
    fun movedDiskOnACardWithTwoReleases() {
        val bandits = build(
            "bandits.dsk", "bandits (san inc crack).dsk", "boulderdash_1.dsk",
            edits = LibraryEdits(moves = mapOf("boulderdash_1.dsk" to "bandits"))
        ).single { it.id == "bandits" }
        assertEquals(listOf("Release 1", "san inc crack", "Other disks"), bandits.releases.map { it.name })
    }

    /** With several own disks, BOOT still guesses, but only among them. */
    @Test
    fun movedInDiskIsLeftOutOfTheGuess() {
        val bandits = build(
            "bandits.dsk", "bandits (san inc crack).dsk", "boulderdash_1.dsk",
            edits = LibraryEdits(moves = mapOf("boulderdash_1.dsk" to "bandits"))
        ).single { it.id == "bandits" }
        assertTrue(bandits.bootDisk in setOf("bandits.dsk", "bandits (san inc crack).dsk"))
        assertFalse(bandits.bootSure)
    }

    @Test
    fun zorkGamesStaySeparateInTheCatalog() {
        val games = build("zork_1.dsk", "zork_2.dsk", "zork_3.dsk")
        assertEquals(3, games.size)
    }

    @Test
    fun iigsAndCompilations() {
        val gs = catalog.games.values.first { it.machine == "IIgs" }
        val gsDisk = catalog.disksByGame.getValue(gs.id).first()
        assertEquals(IIGS_GROUP, build(gsDisk.fileName).single().group)

        val comp = catalog.games.values.first { it.contains.size >= 3 }
        val compDisk = catalog.disksByGame.getValue(comp.id).first()
        assertEquals(comp.contains, build(compDisk.fileName).single().contains)
    }

    /** A disk the catalog doesn't know is a IIgs game when it was found to be a IIgs disk. */
    @Test
    fun anUnknownIigsDiskMakesAIigsCard() {
        val names = listOf("Mystery GS Game.po", "Homebrew.dsk")
        val games = buildWithGroups(names, mapOf("Mystery GS Game.po" to IIGS_GROUP))
        val mystery = games.single { it.title.startsWith("Mystery") }
        val homebrew = games.single { it.title.startsWith("Homebrew") }
        assertEquals(CardMachine.Recognized(IIGS_GROUP, Certainty.BY_SIGNATURE, APPLES), mystery.machine)
        assertEquals("not looked at yet: the games group, until it is", CardMachine.Assumed(APPLE_II_GROUP, APPLES), homebrew.machine)
    }

    /**
     * ROM chosen on a IIgs game's card is kept; so is one on an Apple II
     * 5.25" game's, which can start on the IIgs too (its family's).
     */
    @Test
    fun aCardKeepsTheRomChosenForItsIigs() {
        val names = listOf("Mystery GS Game.po", "Homebrew.dsk")
        val groups = mapOf("Mystery GS Game.po" to IIGS_GROUP)
        val ids = buildWithGroups(names, groups).map { it.id }
        val edits = LibraryEdits(choices = ids.associateWith { CardChoices(rom = "01") })
        val games = buildWithGroups(names, groups, edits)
        assertEquals(GameChoice.Own(IigsRom.ROM_01), games.single { it.group == IIGS_GROUP }.romChoice)
        val appleII = games.single { it.group == APPLE_II_GROUP }
        assertEquals("a 5.25\" disk starts on the IIgs too", listOf(APPLE_II_GROUP, IIGS_GROUP), appleII.bootGroups)
        assertEquals(GameChoice.Own(IigsRom.ROM_01), appleII.romChoice)
    }

    /** A ROM chosen before the card had a saved id moves to the saved id. */
    @Test
    fun pinCarriesTheRomChoice() {
        val names = listOf("Mystery GS Game.po")
        val groups = mapOf("Mystery GS Game.po" to IIGS_GROUP)
        val card = buildWithGroups(names, groups).single()
        val (pinned, cardId) = LibraryEdits(choices = mapOf(card.id to CardChoices(rom = "01"))).pin(card, ::id)
        assertEquals(mapOf(cardId to CardChoices(rom = "01")), pinned.choices)
        assertEquals(GameChoice.Own(IigsRom.ROM_01), buildWithGroups(names, groups, pinned).single().romChoice)
    }

    /** A model chosen before the card had a saved id moves to the saved id, as its ROM does. */
    @Test
    fun pinCarriesTheModelChoice() {
        val names = listOf("My Quest.dsk")
        val card = build(*names.toTypedArray()).single()
        val (pinned, cardId) = LibraryEdits(choices = mapOf(card.id to CardChoices(model = AppleModel.II_PLUS.storedId))).pin(card, ::id)
        assertEquals(mapOf(cardId to CardChoices(model = AppleModel.II_PLUS.storedId)), pinned.choices)
        assertEquals(GameChoice.Own(AppleModel.II_PLUS), build(*names.toTypedArray(), edits = pinned).single().model)
    }

    /** The catalog wins: a catalogued Apple II game stays one whatever its disk looks like. */
    @Test
    fun theCatalogWinsOverTheDisk() {
        val apple2 = catalog.disk("ULTIMA_V_PROGRAM.DSK")!!
        val game = buildWithGroups(listOf(apple2.fileName), mapOf(apple2.fileName to IIGS_GROUP)).single()
        assertEquals(CardMachine.Named(APPLE_II_GROUP, APPLES), game.machine)
    }

    /** MACHINE on the page beats the catalog: the user's word is last (MR-b). */
    @Test
    fun theUsersMachineBeatsTheCatalog() {
        val apple2 = catalog.disk("ULTIMA_V_PROGRAM.DSK")!!
        val id = buildWithGroups(listOf(apple2.fileName), emptyMap()).single().id
        val chosen = buildWithGroups(listOf(apple2.fileName), emptyMap(), LibraryEdits(choices = mapOf(id to CardChoices(machine = IIGS_GROUP.id)))).single()
        assertEquals("and AUTO is still the catalog's", CardMachine.Chosen(IIGS_GROUP, APPLES, auto = CardMachine.Named(APPLE_II_GROUP, APPLES)), chosen.machine)
        assertEquals("its model is AUTO", GameChoice.Default, chosen.model)
    }

    /** A chosen machine its disks can't be (a later version's, or a family since removed) is AUTO, and kept. */
    @Test
    fun aMachineItsDisksCantBeIsAuto() {
        val id = buildWithGroups(listOf("My Quest.dsk"), emptyMap()).single().id
        val card = buildWithGroups(listOf("My Quest.dsk"), emptyMap(), LibraryEdits(choices = mapOf(id to CardChoices(machine = "a_later_machine")))).single()
        assertEquals(CardMachine.Assumed(APPLE_II_GROUP, APPLES), card.machine)
    }

    /** A machine chosen before the card had a saved id moves to the saved id, as its ROM and model do. */
    @Test
    fun pinCarriesTheMachineChoice() {
        val names = listOf("My Quest.po")
        val card = buildWithGroups(names, emptyMap()).single()
        val (pinned, cardId) = LibraryEdits(choices = mapOf(card.id to CardChoices(machine = IIGS_GROUP.id))).pin(card, ::id)
        assertEquals(mapOf(cardId to CardChoices(machine = IIGS_GROUP.id)), pinned.choices)
        assertEquals(IIGS_GROUP, buildWithGroups(names, emptyMap(), pinned).single().group)
    }

    @Test
    fun renameAndNewGame() {
        val g = build("Karateka.dsk").single()
        val renamed = build("Karateka.dsk", edits = LibraryEdits(choices = mapOf(g.id to CardChoices(name = "My Karate")))).single()
        assertEquals("My Karate", renamed.title)

        val split = build(
            "ultima_v_program.dsk", "ultima_v_britannia.dsk",
            edits = LibraryEdits(moves = mapOf("ultima_v_britannia.dsk" to GameGrouper.localId("ultima_v_britannia.dsk")))
        )
        assertEquals(2, split.size)
    }

    /** PROGRAMS: the user's list wins over the catalog's; an empty list means one program. */
    @Test
    fun programsOnDisk() {
        val name = "Choplifter, Star Blazer, Robot Battle, Night Crawler.dsk"
        val plain = build(name).single()
        assertEquals(0, plain.contains.size)
        val four = listOf("Choplifter", "Star Blazer", "Robot Battle", "Night Crawler")
        assertEquals(four, build(name, edits = LibraryEdits(choices = mapOf(plain.id to CardChoices(programs = four)))).single().contains)

        val comp = build("joust,choplifter.dsk").single()
        assertEquals(listOf("Joust", "Choplifter"), comp.contains)
        assertEquals(0, build("joust,choplifter.dsk", edits = LibraryEdits(choices = mapOf(comp.id to CardChoices(programs = emptyList())))).single().contains.size)
    }

    @Test
    fun pinCarriesTitles() {
        val card = build("My Comp.dsk").single()
        val (pinned, id) = LibraryEdits(choices = mapOf(card.id to CardChoices(programs = listOf("A", "B")))).pin(card) { "local:/x" }
        assertEquals(mapOf(id to CardChoices(programs = listOf("A", "B"))), pinned.choices)
    }

    @Test
    fun namesForUnknownDisks() {
        assertEquals("Ancient Legends", nameRules.displayTitle("Ancient Legends - Disk 1.dsk"))
        assertEquals("Beyond Castle Wolfenstien", nameRules.displayTitle("beyond_castle_wolfenstien.dsk"))
        assertEquals("Wavy Navy", nameRules.displayTitle("Wavy Navy (4am crack).dsk"))
        assertEquals(listOf("4am crack"), nameRules.tags("Wavy Navy (4am crack).dsk"))
        assertEquals(listOf("1988", "Origin"), nameRules.tags("Ultima V (1988)(Origin)(Disk 2 of 4 Side A)[!].dsk"))
        assertEquals("Disk 2", nameRules.diskLabel("Ultima V - Disk 2.dsk"))
        assertEquals("Side B", nameRules.diskLabel("prince of persia side b.dsk"))
        // A version number is not a disk number.
        assertEquals(null, nameRules.diskLabel("Rocky's Boots 4.0 (4am crack).dsk"))
        assertEquals(null, nameRules.diskLabel("Rocky's Boots 4.0 (4am crack).zip"))
        assertEquals("Disk 2", nameRules.diskLabel("ultima5 2.dsk"))
        assertEquals("Might and Magic" to "Secret of the Inner Sanctum",
            GameGrouper.splitSubtitle("Might and Magic: Secret of the Inner Sanctum"))
    }

    /**
     * New title on a compilation already alone on its card made it a plain
     * card with no "6 TITLES"; PUT BACK must bring the catalog title back.
     */
    @Test
    fun putBackUndoesNewTitle() {
        val name = "autobahn_burnout_formula1racer_intlgranprix_nightdriver_spyhunter.dsk"
        assertEquals(6, build(name).single().contains.size)

        val moved = LibraryEdits(moves = mapOf(name to GameGrouper.localId(name)))
        assertTrue(moved.isMoved(name.uppercase()))
        assertEquals("a plain card: no compilation list", 0, build(name, edits = moved).single().contains.size)

        val back = moved.withoutMove(name)
        assertFalse(back.isMoved(name))
        val restored = build(name, edits = back).single()
        assertEquals(6, restored.contains.size)
        assertEquals("autobahn-burnout-formula1racer-intlgranprix-nightdriver-spyhunter", restored.id)
    }

    @Test
    fun putBackAlsoForgetsAsWhichDisk() {
        val e = LibraryEdits(moves = mapOf("x.dsk" to "g"), asDisk = mapOf("x.dsk" to "y.dsk"), choices = mapOf("g" to CardChoices(name = "G")))
        val back = e.withoutMove("X.DSK")
        assertTrue(back.moves.isEmpty())
        assertTrue(back.asDisk.isEmpty())
        assertEquals("renames are kept", "G", back.of("g").name)
    }

    /** Copies of one game from different crackers are one card, a heading each. */
    @Test
    fun releasesAreHeadingsWithTheirOwnBoot() {
        val game = build(
            "wavy navy (4am crack).dsk", "wavy navy (4am crack) work disk.dsk",
            "wavy navy (compatiboot).dsk", "wavy_navy.dsk"
        ).single()
        assertEquals("wavy-navy", game.id)
        assertEquals(listOf("4am crack", "compatiboot", "Release 3"), game.releases.map { it.name })
        val crack = game.releases[0]
        assertEquals("wavy navy (4am crack).dsk", crack.bootDisk?.fileName)
        assertEquals("the work disk sits under its crack", 2, crack.disks.size)
        assertEquals("wavy navy (compatiboot).dsk", game.releases[1].bootDisk?.fileName)
        assertEquals("BOOT starts the first release", "wavy navy (4am crack).dsk", game.bootDisk)
        assertTrue(game.bootSure)
    }

    /** A 4am work disk is the cracker's scratch disk: never boots, never missing. */
    @Test
    fun workDiskNeverBootsOrIsMissing() {
        val alone = build("wavy navy (4am crack) work disk.dsk").single()
        val work = alone.presentDisks.single()
        assertTrue(work.extra)
        assertFalse(work.boot)
        assertTrue("the crack itself is what's missing", alone.missingDisks.single().boot)
        assertNull("the work disk never boots", alone.bootDisk)
        assertEquals("BOOT asks for the crack", "wavy navy (4am crack).dsk", alone.missingDisks.single().fileName)
        val crack = build("wavy navy (4am crack).dsk").single()
        assertTrue("no missing work disk", crack.missingDisks.isEmpty())
    }

    /** Docs and spare copies don't count as missing disks of Ultima V. */
    @Test
    fun extrasAreNotMissing() {
        val game = build("ultima_v_program.dsk", "ultima_v_britannia.dsk").single()
        val missing = game.missingDisks.map { it.fileName }.toSet()
        assertTrue("towne" , "ultima_v_towne.dsk" in missing)
        assertFalse("ultima_v.dsk" in missing)
        assertFalse("ultima_v_britannia_old.dsk" in missing)
        assertFalse("ultima_v_docs_s1.dsk" in missing)
        assertTrue("one release: no headings", game.releases.isEmpty())
        assertEquals("ultima_v_program.dsk", game.bootDisk)

        val docs = build("ultima_v_docs_s1.dsk", "ultima_v_program.dsk").single()
        assertEquals("docs never boot", "ultima_v_program.dsk", docs.bootDisk)
        assertEquals(listOf("Docs", "Release 3"), docs.releases.map { it.name })
        assertNull("no BOOT under Docs", docs.releases[0].bootDisk)
    }

    // Home-made cards (your own dumps, not in the catalog) keep their id.

    private val quest = arrayOf("My Quest - Disk 1.dsk", "My Quest - Disk 2.dsk", "My Quest - Disk 3.dsk")
    private var nextId = 0
    private fun id() = GameGrouper.CARD_PREFIX + "card-" + (++nextId)

    /** The bug: without a saved id, adding a disk that sorts first changes the card's id. */
    @Test
    fun unsavedIdChangesWhenADiskSortsFirst() {
        val before = build(*quest).single()
        val after = build("My Quest - Boot.dsk", *quest).single()
        assertTrue(GameGrouper.needsPin(before.id))
        assertFalse("id came from the first file name", before.id == after.id)
    }

    @Test
    fun renamedCardKeepsNameWhenADiskIsAdded() {
        val card = build(*quest).single()
        val (pinned, cardId) = LibraryEdits().pin(card, ::id)
        val edits = pinned.withCard(cardId) { it.copy(name = "Quest for Glory") }
        val after = build("My Quest - Boot.dsk", *quest, edits = edits).single()
        assertEquals(cardId, after.id)
        assertEquals("Quest for Glory", after.title)
        assertEquals(4, after.presentDisks.size)
    }

    /** A disk moved onto a home-made card stays on it when the card's files change. */
    @Test
    fun movedDiskStaysOnTheSameCard() {
        val card = build(*quest, "Karateka.dsk").single { it.presentDisks.size == 3 }
        val (pinned, cardId) = LibraryEdits().pin(card, ::id)
        val edits = pinned.copy(moves = pinned.moves + ("karateka.dsk" to cardId))
        val after = build("My Quest - Boot.dsk", *quest, "Karateka.dsk", edits = edits)
        assertEquals("one card with all five disks", 1, after.size)
        assertEquals(cardId, after.single().id)
    }

    /** Pinning carries a rename and moves made under the file-name id. */
    @Test
    fun pinCarriesRenameAndMovesOver() {
        val card = build(*quest).single()
        val old = LibraryEdits(choices = mapOf(card.id to CardChoices(name = "Mine")), moves = mapOf("x.dsk" to card.id))
        val (e, cardId) = old.pin(card, ::id)
        assertEquals("Mine", e.of(cardId).name)
        assertEquals(mapOf("x.dsk" to cardId), e.moves)
        assertEquals(quest.map { it.lowercase() }.toSet(), e.cards.keys)
        assertEquals("pinning twice changes nothing", e to cardId, e.pin(build(*quest, edits = e).single(), ::id))
    }

    /** Catalog games already have a fixed id: nothing is saved. */
    @Test
    fun catalogGamesAreNotPinned() {
        val game = build("ultima_v_program.dsk").single()
        val (e, gameId) = LibraryEdits().pin(game, ::id)
        assertEquals(game.id, gameId)
        assertEquals(LibraryEdits(), e)
    }

    /** All the files of a saved card deleted: nothing is shown, the saved edits stay. */
    @Test
    fun deletedFilesLeaveNoCard() {
        val (e, _) = LibraryEdits().pin(build(*quest).single(), ::id)
        val games = build("Karateka.dsk", edits = e)
        assertEquals(listOf(GameGrouper.localId("Karateka.dsk")), games.map { it.id })
    }

    /** New title splits a disk off onto a new card; the old card keeps its id. */
    @Test
    fun newTitleSplitsOffAndOldCardKeepsId() {
        val (e0, cardId) = LibraryEdits().pin(build(*quest).single(), ::id)
        val splitId = id()
        val e = e0.copy(moves = e0.moves + ("my quest - disk 3.dsk" to splitId), cards = e0.cards - "my quest - disk 3.dsk")
        val games = build(*quest, edits = e).associateBy { it.id }
        assertEquals(setOf(cardId, splitId), games.keys)
        assertEquals(2, games.getValue(cardId).presentDisks.size)
        assertEquals(1, games.getValue(splitId).presentDisks.size)
    }

    /** Two saved cards whose disks the matcher joins: each keeps its own disks. */
    @Test
    fun twoSavedCardsStayApart() {
        val a = build("My Quest - Disk 1.dsk").single()
        val (e1, idA) = LibraryEdits().pin(a, ::id)
        val b = build("My Quest - Disk 2.dsk", edits = e1).single()
        val (e2, idB) = e1.pin(b, ::id)
        val games = build(*quest, edits = e2).associateBy { it.id }
        assertEquals(setOf(idA, idB), games.keys)
        assertEquals("the new disk joins the first", 2, games.getValue(idA).presentDisks.size)
    }

    @Test
    fun cardIdsCantClashWithFileNameIds() {
        assertFalse(GameGrouper.needsPin(GameGrouper.newCardId()))
        assertTrue(GameGrouper.needsPin(GameGrouper.localId("x.dsk")))
        assertFalse(GameGrouper.needsPin("ultima-v-warriors-of-destiny"))
    }
}
