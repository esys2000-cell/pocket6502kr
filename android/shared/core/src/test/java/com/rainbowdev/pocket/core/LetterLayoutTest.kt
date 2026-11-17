package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LetterLayoutTest {
    private val extras = listOf("1ST", "2ND", "3RD", "4TH")

    private fun letters(layout: LetterLayout, left: Boolean) =
        layout.strip(left, extras).filter { it.length == 1 }.joinToString("")

    @Test
    fun aToZIsAToMThenNToZWithTwoExtrasAStrip() {
        assertEquals(characters(LEFT_LETTERS) + listOf("1ST", "2ND"), LetterLayout.ALPHABET.strip(left = true, extras))
        assertEquals(characters(RIGHT_LETTERS) + listOf("3RD", "4TH"), LetterLayout.ALPHABET.strip(left = false, extras))
    }

    @Test
    fun everyLayoutHasEveryLetterOnceAndEveryExtraInOrder() {
        for (layout in LetterLayout.entries) {
            val both = layout.strip(left = true, extras) + layout.strip(left = false, extras)
            assertEquals("$layout", COLUMNS * ROWS * 2, both.size)
            assertEquals("$layout", ('A'..'Z').joinToString(""), both.filter { it.length == 1 }.sorted().joinToString(""))
            assertEquals("$layout", extras, both.filter { it in extras })
        }
    }

    @Test
    fun tunedKeepsEachLetterOnItsQwertyHand() {
        assertEquals("QWERTASDFGZXCVB".toSet(), letters(LetterLayout.TUNED, left = true).toSet())
    }

    @Test
    fun holdingTheLayerKeyGoesThroughEveryLayoutAndBack() {
        val seen = generateSequence(LetterLayout.ALPHABET) { it.next }.take(LetterLayout.entries.size + 1).toList()
        assertEquals(LetterLayout.entries, seen.dropLast(1))
        assertEquals(LetterLayout.ALPHABET, seen.last())
    }

    @Test
    fun theLayoutsHaveTheirOwnNames() {
        val labels = LetterLayout.entries.map { it.label }
        assertEquals(labels, labels.distinct())
    }
}
