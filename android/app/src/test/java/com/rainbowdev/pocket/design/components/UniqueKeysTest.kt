package com.rainbowdev.pocket.design.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UniqueKeysTest {
    @Test
    fun differentIdsKeepTheirOwnKeys() {
        val keys = UniqueKeys.of(listOf("a", "b", "c")) { it }
        assertEquals(listOf("a", "b", "c"), keys.keys)
        assertTrue(keys.repeated.isEmpty())
    }

    @Test
    fun aRepeatedIdGetsANumberAndIsReported() {
        val keys = UniqueKeys.of(listOf("a", "b", "a", "a")) { it }
        assertEquals(listOf("a", "b", "a#2", "a#3"), keys.keys)
        assertEquals(setOf("a"), keys.repeated)
    }

    @Test
    fun keysNeverRepeatEvenWhenAnIdLooksLikeANumberedOne() {
        // "a#2" is a real id here, so the second "a" must not take it.
        val keys = UniqueKeys.of(listOf("a", "a#2", "a")) { it }
        assertEquals(3, keys.keys.toSet().size)
        assertEquals(listOf("a", "a#2", "a#3"), keys.keys)
    }

    @Test
    fun thePrefixKeepsDifferentKindsOfRowApart() {
        val keys = UniqueKeys.of(listOf("x"), prefix = "game:") { it }
        assertEquals(listOf("game:x"), keys.keys)
    }

    @Test
    fun anEmptyListHasNoKeys() {
        assertTrue(UniqueKeys.of(emptyList<String>()) { it }.keys.isEmpty())
    }
}
