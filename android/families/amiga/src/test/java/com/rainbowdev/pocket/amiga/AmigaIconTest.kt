package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.media.LhaArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Workbench icons ([AmigaIcon]) as WHDLoad games carry them, from the stand-in archive Icons.lha (made in the DiskObject layout). */
class AmigaIconTest {
    private val lha = LhaArchive(File(javaClass.getResource("/whdload/Icons.lha")!!.toURI()))
    private fun bytes(path: String) = lha.read(lha.find(path)!!)
    private fun icon(path: String) = AmigaIcon.read(bytes(path))!!

    @Test
    fun aWhdloadIconNamesWhdloadItsSlaveAndItsSettings() {
        val game = icon("Game/Game.info")
        assertEquals("WHDLoad", game.defaultTool)
        assertTrue(game.runsWhdload)
        assertEquals("any case", "Game.slave", game.value("slave"))
        assertEquals(
            "its settings: not the bracketed one or the comment",
            listOf("SLAVE=Game.slave", "PRELOAD", "CUSTOM1=1"),
            game.settings
        )
        assertTrue("WHDLoad by its path too", icon("Game/Game AGA.info").runsWhdload)
    }

    @Test
    fun aNewIconsPictureInTheToolTypesIsntSettings() {
        // As Turrican II's icon on WHDownload has it: its settings, then the picture NewIcons keeps in tool types.
        val turrican = AmigaIcon("WHDLoad", listOf(
            "Slave=Turrican2.slave", "Preload",
            "*** DON'T EDIT THE FOLLOWING LINES!! ***",
            "IM1=C||%!`B0", "IM1=H.gD3b0", "IM2=\\2mG!"
        ))
        assertEquals("the settings before the picture, none of its lines", listOf("Slave=Turrican2.slave", "Preload"), turrican.settings)
    }

    @Test
    fun aDrawersIconAndAnotherProgramsArentWhdloads() {
        val drawer = icon("Game.info")
        assertNull("a drawer's runs nothing", drawer.defaultTool)
        assertFalse(drawer.runsWhdload)
        assertFalse("the ReadMe's runs MultiView", icon("Game/ReadMe.info").runsWhdload)
    }

    @Test
    fun whatIsntAnIconOrIsCutShortIsNone() {
        assertNull(AmigaIcon.read(bytes("Game/Game.slave")))
        assertNull(AmigaIcon.read(bytes("Game/Game.info").copyOf(90)))
    }
}
