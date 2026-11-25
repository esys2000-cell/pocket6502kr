package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.DiskNames
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.InputStream

/** The Orb's and the Kit's game rules in one app ([CombinedGameRules]). */
class CombinedGameRulesTest {

    private val rules = CombinedGameRules(ORB_AND_KIT_FILES)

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
        val folder = rules.forFolder(FolderFiles(DiskNames(mapOf("Blocks.zip" to "Blocks.kit")), emptyMap()))
        assertEquals(KitModel.GROUP, folder.gamesGroupFor("Blocks.zip"))
        assertEquals(KitModel.GROUP, folder.gamesGroupFor("Blocks.kit.gz"))
        assertEquals(OrbModel.MARK_GROUP, rules.gamesGroupFor("Blocks.zip"))
        assertEquals(OrbModel.MARK_GROUP, folder.gamesGroupFor("Other.zip"))
        assertEquals(listOf(listOf(0, 2), listOf(1)), folder.naming.groups(listOf("Blocks.zip", "Lode.dsk", "Blocks 2.kit")))
    }

    /** A file two families' drives take follows the machine it was recognised as, not the first family. */
    @Test
    fun aSharedFormatsFileIsTheFamilysOfTheMachineItWasRecognisedAs() {
        val kits = FileMachine.Known(KitModel.GROUP, Certainty.BY_SIGNATURE, CRT_CANDIDATES)
        val folder = rules.forFolder(FolderFiles(DiskNames.BY_NAME, mapOf("Blocks.crt" to kits)))
        assertEquals("kit title", folder.naming.displayTitle("Blocks.crt"))
        assertEquals(kits, folder.machineOf("Blocks.crt"))
        assertEquals("not looked at yet: the first family's, as before", "orb title", rules.naming.displayTitle("Blocks.crt"))
        assertEquals(FileMachine.NotLooked(OrbModel.MARK_GROUP, CRT_CANDIDATES), rules.machineOf("Blocks.crt"))
    }

    /** An unknown file is named by its likely machine's family, else its first candidate's. */
    @Test
    fun anUnknownFileIsNamedByItsLikelyMachinesFamily() {
        fun named(likely: com.rainbowdev.pocket.core.ModelGroup?) = rules.forFolder(FolderFiles(DiskNames.BY_NAME,
            mapOf("Gems.crt" to FileMachine.Unknown(CRT_CANDIDATES, CRT_CANDIDATES, likely)))).naming.displayTitle("Gems.crt")
        assertEquals("kit title", named(KitModel.GROUP))
        assertEquals("orb title", named(null))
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
    fun aCatalogsMachineIsTheFamilysThatKnowsIt() {
        assertEquals(KitModel.GROUP, rules.groupNamed("Kit"))
        assertEquals(OrbModel.MARK_GROUP, rules.group(OrbModel.MARK_GROUP.id))
        assertNull(rules.groupNamed("Zx"))
        assertEquals(listOf("orb.json", "kit.json"), rules.catalogAssets)
    }

    @Test
    fun familiesSharingAGroupIdAreRefused() {
        val twice = FileMachines.Family(KIT_GAMES, OrbModel.CATALOG)
        assertThrows(IllegalArgumentException::class.java) {
            CombinedGameRules(FileMachines(listOf(FileMachines.Family(ORB_GAMES, OrbModel.CATALOG), twice)))
        }
    }

    private companion object {
        /** A `.crt`'s machines: both the Orb's (its cartridge port) and the Kit. */
        val CRT_CANDIDATES = listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP, KitModel.GROUP)
    }
}
