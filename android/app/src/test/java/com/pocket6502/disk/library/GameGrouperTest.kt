package com.pocket6502.disk.library

import com.pocket6502.disk.DiskSetMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GameGrouperTest {

    private val catalog: DiskCatalog by lazy {
        DiskCatalog.parse(File("src/main/assets/${DiskCatalog.ASSET}").readText())
    }

    private fun build(vararg names: String, edits: LibraryEdits = LibraryEdits()) =
        GameGrouper.build(names.toList(), catalog, edits)

    @Test
    fun catalogLoads() {
        assertTrue(catalog.games.size > 2000)
        assertTrue(catalog.disks.size > 5000)
        assertEquals("ultima-v-warriors-of-destiny", catalog.disk("ULTIMA_V_PROGRAM.DSK")?.gameId)
    }

    /** "and" is where a compilation splits, never a title of its own. */
    @Test
    fun compilationAndIsNotATitle() {
        val game = build("Spyhunter_and_mario.dsk").single()
        assertEquals(listOf("Spy Hunter", "Mario"), game.contains)
    }

    /** The top bar count stays short however many titles there are. */
    @Test
    fun titleCountIsCapped() {
        assertEquals("1 TITLE", titleCountText(1))
        assertEquals("0 TITLES", titleCountText(0))
        assertEquals("28 TITLES", titleCountText(28))
        assertEquals("9999 TITLES", titleCountText(9999))
        assertEquals("9999+ TITLES", titleCountText(10000))
        assertEquals("9999+ TITLES", titleCountText(Int.MAX_VALUE))
        assertTrue(titleCountText(Int.MAX_VALUE).length <= 12)
    }

    /** Buckets give the same groups as comparing every pair (as build_catalog.py does). */
    @Test
    fun bucketsMatchEveryPair() {
        val names = catalog.disks.keys.take(1500)
        val titles = names.map(DiskSetMatcher::title)
        val parent = IntArray(names.size) { it }
        fun find(i: Int): Int { var x = i; while (parent[x] != x) x = parent[x]; return x }
        for (i in names.indices) for (j in 0 until i) {
            if (DiskSetMatcher.sameGame(titles[i], titles[j])) parent[find(i)] = find(j)
        }
        val pairwise = names.indices.groupBy(::find).values.map { it.toSet() }.toSet()
        val buckets = DiskSetMatcher.groups(names).map { it.toSet() }.toSet()
        assertEquals(pairwise, buckets)
    }

    @Test
    fun linksThroughAChain() {
        val groups = DiskSetMatcher.groups(listOf("ultima_v.dsk", "ultima_v_program.dsk", "ultima_v_britannia.dsk"))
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
    }

    @Test
    fun renamedDiskJoinsTheCatalogGameWhenTheTitleMatches() {
        val g = build("ultima_v_program.dsk", "ultima_v_britannia.dsk", "Ultima V - Towne.dsk").single()
        assertEquals(3, g.presentDisks.size)
        assertTrue(g.presentDisks.any { it.fileName == "Ultima V - Towne.dsk" })
    }

    @Test
    fun renamedSetWithConsistentNamesIsOneCard() {
        val g = build("Ultima V - Disk 1.dsk", "Ultima V - Disk 2.dsk", "Ultima V - Disk 3.dsk").single()
        assertFalse(g.inCatalog)
        assertEquals("Ultima V", g.title)
        assertEquals(listOf("Disk 1", "Disk 2", "Disk 3"), g.disks.map { it.label })
        assertEquals("Ultima V - Disk 1.dsk", g.bootDisk)
        assertFalse(g.bootSure)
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

    @Test
    fun zorkGamesStaySeparateInTheCatalog() {
        val games = build("zork_1.dsk", "zork_2.dsk", "zork_3.dsk")
        assertEquals(3, games.size)
    }

    @Test
    fun iigsAndCompilations() {
        val gs = catalog.games.values.first { it.isIIgs }
        val gsDisk = catalog.disksByGame.getValue(gs.id).first()
        assertTrue(build(gsDisk.fileName).single().isIIgs)

        val comp = catalog.games.values.first { it.contains.size >= 3 }
        val compDisk = catalog.disksByGame.getValue(comp.id).first()
        assertEquals(comp.contains, build(compDisk.fileName).single().contains)
    }

    @Test
    fun renameAndNewGame() {
        val g = build("Karateka.dsk").single()
        val renamed = build("Karateka.dsk", edits = LibraryEdits(renames = mapOf(g.id to "My Karate"))).single()
        assertEquals("My Karate", renamed.title)

        val split = build(
            "ultima_v_program.dsk", "ultima_v_britannia.dsk",
            edits = LibraryEdits(moves = mapOf("ultima_v_britannia.dsk" to GameGrouper.localId("ultima_v_britannia.dsk")))
        )
        assertEquals(2, split.size)
    }

    @Test
    fun namesForUnknownDisks() {
        assertEquals("Ancient Legends", DiskNames.displayTitle("Ancient Legends - Disk 1.dsk"))
        assertEquals("Beyond Castle Wolfenstien", DiskNames.displayTitle("beyond_castle_wolfenstien.dsk"))
        assertEquals("Wavy Navy", DiskNames.displayTitle("Wavy Navy (4am crack).dsk"))
        assertEquals(listOf("4am crack"), DiskNames.tags("Wavy Navy (4am crack).dsk"))
        assertEquals(listOf("1988", "Origin"), DiskNames.tags("Ultima V (1988)(Origin)(Disk 2 of 4 Side A)[!].dsk"))
        assertEquals("Disk 2", DiskNames.diskLabel("Ultima V - Disk 2.dsk"))
        assertEquals("Side B", DiskNames.diskLabel("prince of persia side b.dsk"))
        // A version number is not a disk number.
        assertEquals(null, DiskNames.diskLabel("Rocky's Boots 4.0 (4am crack).dsk"))
        assertEquals(null, DiskNames.diskLabel("Rocky's Boots 4.0 (4am crack).zip"))
        assertEquals("Disk 2", DiskNames.diskLabel("ultima5 2.dsk"))
        assertEquals("Might and Magic" to "Secret of the Inner Sanctum",
            DiskNames.splitSubtitle("Might and Magic: Secret of the Inner Sanctum"))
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
        val e = LibraryEdits(moves = mapOf("x.dsk" to "g"), asDisk = mapOf("x.dsk" to "y.dsk"), renames = mapOf("g" to "G"))
        val back = e.withoutMove("X.DSK")
        assertTrue(back.moves.isEmpty())
        assertTrue(back.asDisk.isEmpty())
        assertEquals("renames are kept", mapOf("g" to "G"), back.renames)
    }
}
