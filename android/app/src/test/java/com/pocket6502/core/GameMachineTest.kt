package com.pocket6502.core

import com.pocket6502.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    }

    @Test
    fun theIigsIsOfferedInDebugBuildsOnly() {
        assertEquals(BuildConfig.DEBUG, AppleModel.IIGS.offered)
        assertEquals(BuildConfig.DEBUG, AppleModel.IIGS in AppleModel.OFFERED)
        for (model in appleIIModels) assertTrue("$model is always offered", model.offered)
    }
}
