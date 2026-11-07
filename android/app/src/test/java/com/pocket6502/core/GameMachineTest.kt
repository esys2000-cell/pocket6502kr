package com.pocket6502.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** The machine follows the game: which model BOOT starts a library game on. */
class GameMachineTest {
    private val appleIIModels = AppleModel.entries.filter { it.isAppleII }

    @Test
    fun aIigsGameStartsTheIigs() {
        for (appleII in appleIIModels) {
            assertEquals(AppleModel.IIGS, AppleModel.forGame(isIIgsGame = true, appleII = appleII))
        }
    }

    @Test
    fun anAppleIIGameStartsTheIIOrIIeInUseOrLastUsed() {
        for (appleII in appleIIModels) {
            assertEquals(appleII, AppleModel.forGame(isIIgsGame = false, appleII = appleII))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun theIigsIsNeverTheAppleIIGamesMachine() {
        AppleModel.forGame(isIIgsGame = false, appleII = AppleModel.IIGS)
    }

    @Test
    fun onlyTheIigsIsNotAnAppleII() {
        assertEquals(listOf(AppleModel.IIGS), AppleModel.entries.filter { !it.isAppleII })
        assertEquals(listOf(AppleModel.IIGS), AppleModel.entries.filter { it.group == AppleModel.IIGS_GROUP })
    }

    @Test
    fun theAppleIIInUseIsTheKeptOneThenTheCurrentOneThenTheDefault() {
        val iie = AppleModel.IIE_ORIGINAL.nativeId
        val iigs = AppleModel.IIGS.nativeId
        assertEquals(AppleModel.II_PLUS, AppleModel.appleII(kept = AppleModel.II_PLUS.nativeId, current = iie))
        assertEquals("nothing kept yet", AppleModel.IIE_ORIGINAL, AppleModel.appleII(kept = null, current = iie))
        assertEquals(AppleModel.DEFAULT, AppleModel.appleII(kept = null, current = iigs))
        assertEquals("a kept IIgs is no II / IIe", AppleModel.DEFAULT, AppleModel.appleII(kept = iigs, current = iigs))
    }

    @Test
    fun theStoredIdIsTheNativeIdSoSettingsAndSavesReadAsBefore() {
        for (model in AppleModel.entries) assertEquals(model.nativeId, model.storedId)
    }
}
