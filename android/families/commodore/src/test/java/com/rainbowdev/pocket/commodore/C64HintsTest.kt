package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.design.hints.HintCatalog
import com.rainbowdev.pocket.design.hints.HintCatalogs
import com.rainbowdev.pocket.design.hints.HintId
import org.junit.Assert.assertEquals
import org.junit.Test

class C64HintsTest {
    @Test
    fun itWritesEveryHintLeftToAFamilyAndNoOther() {
        assertEquals(HintCatalog.FAMILY_WRITTEN, C64Hints.FAMILY.written.keys)
    }

    @Test
    fun itsTextsAreShownOnTheC64sAndSeenApart() {
        val catalogs = HintCatalogs(listOf(HintCatalogs.Family(C64Model.CATALOG, C64Hints.FAMILY)), emptyList())
        val lists = catalogs.of(C64Model.C64).single { it.id == HintId.WORDS_LISTS }
        assertEquals(C64Hints.FAMILY.written.getValue(HintId.WORDS_LISTS), lists.text)
        assertEquals("${HintId.WORDS_LISTS.key}.c64", lists.seenKey)
    }
}
