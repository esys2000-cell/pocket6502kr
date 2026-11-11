package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RomCatalogTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun validationDistinguishesSizeAndHashFailures() {
        val file = temporaryFolder.newFile("fixture.rom")
        file.writeText("abc")
        val matchingSpec = RomSpec(
            canonicalName = file.name,
            size = 3,
            sha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            models = setOf(OrbModel.MARK_III),
            usage = "FIXTURE",
            kind = RomKind.MACHINE
        )

        assertEquals(RomValidationState.VALID, RomCatalog.validate(file, matchingSpec))
        assertEquals(
            RomValidationState.INVALID_SIZE,
            RomCatalog.validate(file, matchingSpec.copy(size = 4))
        )
        assertEquals(
            RomValidationState.INVALID_HASH,
            RomCatalog.validate(file, matchingSpec.copy(sha256 = "00"))
        )
    }

    @Test
    fun aRomInASubfolderIsFound() {
        val basic = file("basic.bin")
        val search = catalog.findIn(listOf(folder("Machines", folder("Firmware", basic))))
        assertEquals(mapOf("basic.bin" to basic), search.found)
        assertTrue(search.complete)
    }

    @Test
    fun theCopyNearestTheTopWins() {
        val top = file("BASIC.BIN")
        assertSame(top, catalog.findIn(listOf(folder("A", file("basic.bin")), top)).found["basic.bin"])
        val shallower = file("basic.bin")
        val search = catalog.findIn(listOf(folder("A", folder("Deep", file("basic.bin"))), folder("Z", shallower)))
        assertSame(shallower, search.found["basic.bin"])
    }

    @Test
    fun aSubfolderThatCantBeReadIsSkippedAndSaidSo() {
        val kernal = file("kernal.bin")
        val search = catalog.findIn(listOf(unreadable("Locked"), kernal))
        assertEquals(mapOf("kernal.bin" to kernal), search.found)
        assertFalse(search.complete)
    }

    private class Entry(override val name: String, override val isFile: Boolean, private val inside: List<Entry>?) :
        RomFolderEntry<Entry> {
        override fun entries() = inside
    }

    private fun file(name: String) = Entry(name, isFile = true, inside = null)
    private fun folder(name: String, vararg inside: Entry) = Entry(name, isFile = false, inside = inside.toList())
    private fun unreadable(name: String) = Entry(name, isFile = false, inside = null)

    private val catalog = RomCatalog(listOf("basic.bin", "kernal.bin").map {
        RomSpec(canonicalName = it, size = 1, sha256 = "", models = setOf(OrbModel.MARK_III), usage = it, kind = RomKind.MACHINE)
    })
}
