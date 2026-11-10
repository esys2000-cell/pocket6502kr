package com.rainbowdev.pocket.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FolderNameTest {
    private val others = listOf("Ultima", "karateka.dsk")

    @Test
    fun aNewNameNothingElseHasIsFine() {
        assertNull(FolderName.problem("Old Games", others))
        assertNull(FolderName.problem("  Spaced out  ", others))
    }

    @Test
    fun aNameIsNeeded() {
        assertEquals("Type a name", FolderName.problem("   ", others))
    }

    @Test
    fun theSystemsOwnNamesAndFatsCharactersAreRefused() {
        assertNotNull(FolderName.problem(".", others))
        assertNotNull(FolderName.problem("..", others))
        for (bad in listOf("a/b", "a\\b", "a:b", "a*b", "a?b", "a\"b", "a<b", "a>b", "a|b", "a\tb")) {
            assertNotNull(bad, FolderName.problem(bad, others))
        }
    }

    @Test
    fun aNameTooLongInBytesIsRefused() {
        assertNull(FolderName.problem("a".repeat(255), others))
        assertEquals("That name is too long", FolderName.problem("a".repeat(256), others))
        // 128 two-byte letters are 256 bytes.
        assertEquals("That name is too long", FolderName.problem("é".repeat(128), others))
    }

    /** Memory cards don't tell "ULTIMA" from "Ultima", and a file and a folder can't share a name. */
    @Test
    fun aNameSomethingHereHasIsRefusedWhateverItsCase() {
        assertEquals("Something here is already called ULTIMA", FolderName.problem("ULTIMA", others))
        assertNotNull(FolderName.problem("Karateka.DSK", others))
    }
}
