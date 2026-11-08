package com.pocket6502.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** The machine follows the game: which model BOOT starts a library game on. */
class GameMachineTest {
    private val appleIIModels = AppleModel.entries.filter { it.isAppleII }

    @Test
    fun aIigsGameStartsTheIigs() {
        for (appleII in appleIIModels) {
            assertEquals(AppleModel.IIGS, lastModels(appleII).forGame(AppleModel.IIGS_GROUP))
        }
    }

    @Test
    fun anAppleIIGameStartsTheIIOrIIeInUseOrLastUsed() {
        for (appleII in appleIIModels) {
            assertEquals(appleII, lastModels(appleII).forGame(null))
            assertEquals(appleII, lastModels(appleII).forGame(AppleModel.APPLE_II_GROUP))
        }
    }

    @Test
    fun usingTheIigsKeepsTheAppleIIGamesMachine() {
        val models = lastModels(AppleModel.II_PLUS).using(AppleModel.IIGS)
        assertEquals(AppleModel.II_PLUS, models.forGame(null))
        assertEquals(AppleModel.IIE_ORIGINAL, models.using(AppleModel.IIE_ORIGINAL).forGame(null))
    }

    @Test
    fun aGroupThisVersionDoesntKnowStartsOnTheGamesGroup() {
        val unknown = ModelGroup("apple_iic", settingKey = null)
        assertEquals(AppleModel.II_PLUS, lastModels(AppleModel.II_PLUS).forGame(unknown))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aModelIsOnlyItsOwnGroups() {
        LastModels(AppleModel.APPLE_II_GROUP, mapOf(AppleModel.APPLE_II_GROUP to AppleModel.IIGS))
    }

    private fun lastModels(appleII: AppleModel) =
        AppleModel.lastModels(kept = appleII.nativeId, current = AppleModel.IIGS.nativeId)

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
