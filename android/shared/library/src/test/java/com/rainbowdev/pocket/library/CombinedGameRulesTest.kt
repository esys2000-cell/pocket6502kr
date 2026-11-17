package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.DiskNames
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitRom
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.OrbSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.InputStream

/** The Orb's and the Kit's game rules in one app ([CombinedGameRules]). */
class CombinedGameRulesTest {

    private val orb = ORB_GAMES
    private val kit = KIT_GAMES
    private val rules = CombinedGameRules(
        listOf(
            CombinedGameRules.Family(orb, OrbSlots.ALL, OrbModel.CATALOG.groups),
            CombinedGameRules.Family(kit, KitSlots.ALL, KitModel.CATALOG.groups)
        )
    )

    @Test
    fun aFileIsTheFamilysWhoseBootingDriveTakesItElseTheFirsts() {
        assertEquals(OrbModel.MARK_GROUP, rules.gamesGroupFor("Lode.dsk"))
        assertEquals(KitModel.GROUP, rules.gamesGroupFor("Blocks.kit"))
        assertEquals(OrbModel.MARK_GROUP, rules.gamesGroupFor("readme.txt"))
        assertEquals("kit", rules.startProblem("Blocks.kit") { InputStream.nullInputStream() })
        assertEquals("kit title", rules.naming.displayTitle("Blocks.kit"))
        assertEquals("orb title", rules.naming.displayTitle("Lode.dsk"))
    }

    /** A zip is the family's of the disk read inside it; one not read is the first family's. */
    @Test
    fun aZipIsTheFamilysOfItsDisk() {
        val folder = rules.forDisks(DiskNames(mapOf("Blocks.zip" to "Blocks.kit")))
        assertEquals(KitModel.GROUP, folder.gamesGroupFor("Blocks.zip"))
        assertEquals(KitModel.GROUP, folder.gamesGroupFor("Blocks.kit.gz"))
        assertEquals(OrbModel.MARK_GROUP, rules.gamesGroupFor("Blocks.zip"))
        assertEquals(OrbModel.MARK_GROUP, folder.gamesGroupFor("Other.zip"))
        assertEquals(listOf(listOf(0, 2), listOf(1)), folder.naming.groups(listOf("Blocks.zip", "Lode.dsk", "Blocks 2.kit")))
    }

    /** Each family groups only its own disks, and the groups point into the folder's whole list. */
    @Test
    fun disksAreGroupedWithinTheirFamily() {
        val names = listOf("a.dsk", "b.kit", "c.dsk", "d.kit")
        assertEquals(setOf(listOf(0, 2), listOf(1, 3)), rules.naming.groups(names).toSet())
    }

    @Test
    fun onlyTheFamilysOwnDisksAreOffered() {
        assertEquals(listOf("a.kit", "c.kit"), rules.naming.disksToOffer("a.kit", listOf("a.kit", "b.dsk", "c.kit")))
        assertEquals("kit", rules.naming.guessBoot(listOf("a.kit" to null)))
        assertNull(rules.naming.guessBoot(emptyList()))
    }

    @Test
    fun aGroupsRomsAreItsFamilys() {
        assertEquals(OrbRom.entries, rules.romChoices(OrbModel.GRAND_GROUP))
        assertEquals(listOf(KitRom), rules.romChoices(KitModel.GROUP))
        assertEquals("orb.rom", rules.romFile(OrbRom.ROM_A))
        assertEquals("kit.rom", rules.romFile(KitRom))
        assertEquals(KitRom, rules.romChoice(KitModel.GROUP, "1"))
    }

    @Test
    fun aCatalogsMachineIsTheFamilysThatKnowsIt() {
        assertEquals(KitModel.GROUP, rules.groupNamed("Kit"))
        assertEquals(OrbModel.MARK_GROUP, rules.group(OrbModel.MARK_GROUP.id))
        assertNull(rules.groupNamed("Zx"))
        assertEquals(listOf("orb.json", "kit.json"), rules.catalogAssets)
    }

    @Test
    fun familiesSharingAGroupIdAreRefused() {
        val twice = CombinedGameRules.Family(kit, KitSlots.ALL, OrbModel.CATALOG.groups)
        assertThrows(IllegalArgumentException::class.java) {
            CombinedGameRules(listOf(CombinedGameRules.Family(orb, OrbSlots.ALL, OrbModel.CATALOG.groups), twice))
        }
    }
}
