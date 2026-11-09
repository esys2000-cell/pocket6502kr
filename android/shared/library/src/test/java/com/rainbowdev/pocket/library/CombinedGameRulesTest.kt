package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.media.DiskNaming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.InputStream
import java.nio.channels.FileChannel

/** The Orb's and the Kit's game rules in one app ([CombinedGameRules]). */
class CombinedGameRulesTest {

    private object KitRom : RomChoice {
        override val group = "kit"
        override val label = "1"
        override val title = "Kit ROM 1"
    }

    /** A family's rules whose every answer says whose they are: [who]. */
    private class Rules(
        val who: String,
        val home: ModelGroup,
        val machine: String,
        val roms: Map<ModelGroup, List<RomChoice>>
    ) : GameRules {
        override val catalogAssets = listOf("$who.json")
        override val naming = object : DiskNaming {
            /** Every name it's given as one game, so names it shouldn't get would show. */
            override fun groups(names: List<String>) = listOf(names.indices.toList())
            override fun displayTitle(fileName: String) = "$who title"
            override fun tags(fileName: String) = listOf(who)
            override fun diskLabel(fileName: String, gameFiles: List<String>) = who
            override fun orderKey(label: String?, fileName: String) = who
            override fun guessBoot(disks: List<Pair<String, String?>>) = who
            override fun disksToOffer(current: String, names: List<String>) = names
        }
        override fun gamesGroupFor(fileName: String) = home
        override fun groupNamed(machine: String) = home.takeIf { machine == this.machine }
        override fun group(id: String) = home.takeIf { it.id == id }
        override fun groupBySize(fileName: String, size: Long) = home
        override fun groupByContents(fileName: String, channel: FileChannel) = home
        override fun romChoices(group: ModelGroup) = roms[group].orEmpty()
        override fun romFile(choice: RomChoice) = "$who.rom"
        override fun startProblem(fileName: String, open: () -> InputStream) = who
    }

    private val orb = Rules("orb", OrbModel.MARK_GROUP, "Mark", mapOf(OrbModel.GRAND_GROUP to OrbRom.entries))
    private val kit = Rules("kit", KitModel.GROUP, "Kit", mapOf(KitModel.GROUP to listOf(KitRom)))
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
