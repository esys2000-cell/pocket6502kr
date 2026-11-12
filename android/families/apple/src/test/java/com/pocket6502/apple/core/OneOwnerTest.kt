package com.pocket6502.apple.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OneOwnerTest {
    private val first = Any()
    private val second = Any()
    private val owner = OneOwner<Any>()

    @Test
    fun aSecondClaimantIsRefusedWhileTheFirstHasIt() {
        assertTrue(owner.claim(first))
        assertFalse(owner.claim(second))
    }

    @Test
    fun theOwnerCanClaimAgain() {
        owner.claim(first)
        assertTrue(owner.claim(first))
    }

    @Test
    fun onceReleasedAnotherCanClaimIt() {
        owner.claim(first)
        owner.release(first)
        assertTrue(owner.claim(second))
    }

    @Test
    fun onlyTheOwnerCanReleaseIt() {
        owner.claim(first)
        owner.release(second)
        assertFalse(owner.claim(second))
    }
}
