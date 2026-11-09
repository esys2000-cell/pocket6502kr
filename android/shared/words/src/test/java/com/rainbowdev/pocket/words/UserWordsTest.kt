package com.rainbowdev.pocket.words

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.io.path.createTempDirectory

class UserWordsTest {

    @Test
    fun usesAreCountedAndForgettingHides() {
        var u = UserWords().used(listOf("frobozz", "frobozz", "zork"))
        assertEquals(1, u.count("frobozz"))   // once per command
        assertEquals(setOf("frobozz", "zork"), u.saved)
        u = u.forget("frobozz")
        assertEquals(setOf("zork"), u.saved)
        assertEquals(setOf("frobozz"), u.hidden)
        assertEquals(u.serialize(), u.forget("lamp").serialize())   // not saved: nothing to forget
    }

    @Test
    fun theLeastUsedGoFirstWhenFullHiddenBeforeAll() {
        var u = UserWords().used("keepme").used("keepme").used("gone").forget("gone")
        for (i in 0 until UserWords.MAX) u = u.used("w" + ('a' + i / 26) + ('a' + i % 26))
        assertEquals(UserWords.MAX, u.size)
        assertEquals(2, u.count("keepme"))
        assertTrue("gone" !in u.hidden)
        assertEquals(0, u.count("waa"))   // then the oldest of the least used
    }

    @Test
    fun readBackAsWritten() {
        val u = UserWords().used("frobozz").used("frobozz").used("zork").used("taek").forget("taek")
        val back = UserWords.parse(u.serialize())
        assertEquals(u.serialize(), back.serialize())
        assertEquals(setOf("taek"), back.hidden)
        assertEquals(0, UserWords.parse("x\t3\nBAD\t2\nok\tzz\nneg\t-1\n").size)
    }

    @Test
    fun theStoreKeepsThemInAFile() {
        val dir = createTempDirectory("words").toFile()
        try {
            val store = UserWordsStore.inAppFiles(dir)
            assertEquals(0, store.load().size)   // nothing yet
            store.save(UserWords().used("frobozz"))
            assertEquals(setOf("frobozz"), store.load().saved)
        } finally {
            dir.deleteRecursively()
        }
    }
}
