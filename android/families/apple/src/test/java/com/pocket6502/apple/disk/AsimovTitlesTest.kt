package com.pocket6502.apple.disk

import com.pocket6502.apple.core.AsimovNaming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Most names here are real ones from the Asimov archive. */
class AsimovTitlesTest {
    private val titleRules = AsimovNaming.NAMING.titles

    private fun title(file: String) = titleRules.title(file).joinToString(" ")
    private fun same(a: String, b: String) =
        titleRules.sameGame(titleRules.title(a), titleRules.title(b))
    private fun offer(current: String, folder: List<String>) =
        titleRules.disksToOffer(current, folder)

    @Test
    fun stripsDiskMarkers() {
        assertEquals("ultima 5", title("Ultima V - Disk 2.dsk"))
        assertEquals("ultima 5", title("Ultima V Disk2.dsk"))
        assertEquals("ultima 5", title("ultima v - side a.dsk"))
        assertEquals("ultima 5", title("Ultima V_D3.dsk"))
        assertEquals("ultima 5", title("Ultima V - 4.dsk"))
        assertEquals("ultima 5", title("Ultima V (Disk 2 of 4).woz"))
        assertEquals("ultima 5", title("ultima_v_disk2.dsk"))
        assertEquals("ultima 5", title("ultima_5_side_b.dsk"))
        assertEquals("infiltrator", title("Infiltrator - Front.DSK"))
        assertEquals("california games", title("california-games-2of2.dsk"))
        assertEquals("dark crystal", title("dark_crystal_1a.dsk"))
        assertEquals("tapper", title("Tapper (4am crack) work disk.dsk"))
    }

    @Test
    fun aWorkDiskGoesWithTheCrackItIsNamedAfter() {
        val work = "Spellakazam revision 2 (4am crack) work disk.dsk"
        assertTrue(titleRules.isCompanionOf(work, "Spellakazam revision 2 (4am crack).dsk"))
        assertTrue(titleRules.isCompanionOf("Microzine 12 (4am crack) work disk.dsk", "Microzine 12 (4am crack) side A.dsk"))
        assertFalse(titleRules.isCompanionOf("Microzine 1 (4am crack) work disk.dsk", "Microzine 12 (4am crack) side A.dsk"))
        assertFalse(titleRules.isCompanionOf(work, work))
        assertEquals(
            "basic electronics electronic math",
            title("Basic Electronics - Electronic Math (4am crack) work disk 2.dsk")
        )
        val folder = listOf(
            "Microzine 1 (4am crack) side A.dsk", "Microzine 1 (4am crack) side B.dsk",
            "Microzine 1 (4am crack) work disk.dsk", "Microzine 12 (4am crack) side A.dsk",
            "Microzine 12 (4am crack) side B.dsk", "Microzine 12 (4am crack) work disk.dsk"
        )
        assertEquals(listOf(listOf(0, 1, 2), listOf(3, 4, 5)), titleRules.groups(folder))
        assertEquals(
            listOf(work, "Spellakazam revision 2 (4am crack).dsk"),
            offer(work, listOf("Spellakazam revision 2 (4am crack).dsk", work, "Spellicopter.dsk"))
        )
    }

    @Test
    fun aVersionIsNotADiskNumber() {
        assertEquals("gertrudes puzzles 1 2", title("Gertrude's Puzzles 1.2 (4am crack).dsk"))
        assertFalse(same("Gertrude's Puzzles 1.0 (4am crack).dsk", "Gertrude's Puzzles 1.2 (4am crack).dsk"))
    }

    @Test
    fun stripsTagsAndFlags() {
        assertEquals("ultima 5", title("Ultima V (1988)(Origin)(Disk 2 of 4 Side A)[!].dsk"))
        assertEquals("prince of persia", title("prince of persia side a (sinc inc crack).dsk"))
        assertEquals(
            "the bards tale 1 character",
            title("The Bard's Tale I side B character disk.nib")
        )
    }

    @Test
    fun aTrailingNumberIsADiskNumber() {
        assertEquals("amnesia", title("amnesia_2.dsk"))
        assertEquals("phantasie 3", title("phantasie3_1.dsk"))
        assertEquals("ultima", title("ultima_1.dsk"))
        // Unless there's a disk marker: then the number is part of the title.
        assertEquals("ultima 1", title("ultima1_disk1.dsk"))
    }

    @Test
    fun keepsPlainTitles() {
        assertEquals("ultima 4", title("Ultima IV.dsk"))
        assertEquals("karateka", title("Karateka.woz"))
        assertEquals("lode runner", title("Lode Runner (1983)(Broderbund).dsk"))
    }

    @Test
    fun numberedDisksMatch() {
        assertTrue(same("Ultima V - Disk 1.dsk", "ultima_5_disk2.dsk"))
        assertTrue(same("ultima1_disk1.dsk", "Ultima 1 - Disk 2.dsk"))
        assertTrue(same("Ultima V.dsk", "Ultima V - Disk 2.dsk"))
        assertTrue(same("Karateka side a.dsk", "Karateka side b.dsk"))
        assertTrue(same("amnesia_1.dsk", "amnesia_4.dsk"))
        assertTrue(same("Infiltrator - Front.DSK", "infiltrator_2.dsk"))
        assertTrue(
            same(
                "prince of persia side a (sinc inc crack).dsk",
                "prince of persia side b (sinc inc crack).dsk"
            )
        )
        assertTrue(
            same(
                "Rings of Zilfin (4am crack) disk 1.dsk",
                "Rings of Zilfin (Extension 1200 crack) - Boot, Side 1.dsk"
            )
        )
    }

    @Test
    fun namedDisksMatch() {
        assertTrue(same("ultima_v_castle.dsk", "ultima_v_dungeon.dsk"))
        assertTrue(same("ultima_v_castle (cracked).dsk", "ultima_5_towne.dsk"))
        assertTrue(same("bards_tale_iii_boot.dsk", "bards_tale_iii_character.dsk"))
        assertTrue(
            same(
                "The Bard's Tale I side A boot disk.nib",
                "The Bard's Tale I side B character disk.nib"
            )
        )
        assertTrue(same("wizardry_boot.dsk", "wizardry_scenario.dsk"))
    }

    @Test
    fun sequelsDontMatch() {
        assertFalse(same("bards_tale_ii_boot.dsk", "bards_tale_iii_boot.dsk"))
        assertFalse(same("summer_games_ii.dsk", "summer_games_iii.dsk"))
        assertFalse(same("ultima_iv.dsk", "ultima_v.dsk"))
        assertFalse(same("Ultima - Disk 1.dsk", "Ultima II - Disk 1.dsk"))
        assertFalse(same("ultima1_disk1.dsk", "ultima2_disk1.dsk"))
        assertFalse(same("the_bards_tale.dsk", "the_bards_tale_ii.dsk"))
        assertFalse(same("Zork I.dsk", "Zork II.dsk"))
    }

    @Test
    fun differentGamesDontMatch() {
        assertFalse(same("Street Sports Baseball.DSK", "Street Sports Soccer (4am crack).dsk"))
        assertFalse(same("murder_on_the_zinderneuf.dsk", "murder_on_the_mississippi_1.dsk"))
        assertFalse(same("star_wars_arcade.dsk", "star_wars_empire.dsk"))
        assertFalse(same("Sword of Kadash.dsk", "Sword of Fargoal.dsk"))
        assertFalse(same("Dark Side of the Moon.dsk", "Dark Side of Xeen.dsk"))
        assertFalse(same("space_invaders.dsk", "space_quest.dsk"))
        assertFalse(same("lode_runner.dsk", "lode_runner_championship.dsk"))
        assertFalse(same("Math Blaster.dsk", "Math Blaster Plus.dsk"))
    }

    @Test
    fun releasesOfOneGameMatch() {
        assertTrue(same("Choplifter (4am crack).dsk", "Choplifter (san inc crack).dsk"))
        assertTrue(same("Choplifter.dsk", "Choplifter (cracked).dsk"))
    }

    @Test
    fun offersEveryDiskOfTheGameWithCurrentFirst() {
        val folder = listOf(
            "karateka.dsk",
            "ultima_iv.dsk",
            "ultima_v_britannia.dsk",
            "ultima_v_castle.dsk",
            "ultima_5_dungeon.dsk",
            "ultima_v_dwelling.dsk",
            "ultima_v_keep.dsk",
            "ultima_v_program.dsk"
        )
        assertEquals(
            listOf(
                "ultima_v_castle.dsk",
                "ultima_5_dungeon.dsk",
                "ultima_v_britannia.dsk",
                "ultima_v_dwelling.dsk",
                "ultima_v_keep.dsk",
                "ultima_v_program.dsk"
            ),
            offer("ultima_v_castle.dsk", folder)
        )
    }

    @Test
    fun abbreviatedNamedDisksMatch() {
        assertTrue(same("u5boot.do", "u5brit.do"))
        assertTrue(same("bt1_boot.dsk", "bt1_char.dsk"))
    }

    @Test
    fun otherwiseOffersTheWholeFolderClosestFirst() {
        // "alt" isn't a disk label, so no match; the closest names lead.
        val folder = listOf(
            "karateka.dsk", "Death Sword.2mg", "lode_runner.dsk", "deathsword.do",
            "Deathsword_alt.DSK", "wavy_navy.dsk"
        )
        assertEquals(
            listOf("Deathsword_alt.DSK", "deathsword.do", "Death Sword.2mg"),
            offer("Deathsword_alt.DSK", folder).take(3)
        )
        assertEquals(folder.size, offer("Deathsword_alt.DSK", folder).size)
    }
}
