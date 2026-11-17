package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.LastModels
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
            assertEquals(appleII, lastModels(appleII).forGame(AppleModel.APPLE_II_GROUP))
        }
    }

    @Test
    fun usingTheIigsKeepsTheAppleIIGamesMachine() {
        val models = lastModels(AppleModel.II_PLUS).using(AppleModel.IIGS)
        assertEquals(AppleModel.II_PLUS, models.forGame(AppleModel.APPLE_II_GROUP))
        assertEquals(AppleModel.IIE_ORIGINAL, models.using(AppleModel.IIE_ORIGINAL).forGame(AppleModel.APPLE_II_GROUP))
    }

    @Test
    fun eachGroupsModelIsTheKeptOneThenTheCurrentOneThenItsDefault() {
        val iie = AppleModel.IIE_ORIGINAL.storedId
        val iigs = AppleModel.IIGS.storedId
        fun appleII(kept: Int?, current: Int?) =
            LastModels.of(AppleModel.CATALOG, { kept }, current).forGame(AppleModel.APPLE_II_GROUP)
        assertEquals(AppleModel.II_PLUS, appleII(kept = AppleModel.II_PLUS.storedId, current = iie))
        assertEquals("nothing kept yet", AppleModel.IIE_ORIGINAL, appleII(kept = null, current = iie))
        assertEquals(AppleModel.DEFAULT, appleII(kept = null, current = iigs))
        assertEquals("a kept IIgs is no II / IIe", AppleModel.DEFAULT, appleII(kept = iigs, current = iigs))
        assertEquals("a model this version doesn't know", AppleModel.DEFAULT, appleII(kept = -7, current = null))
    }

    @Test
    fun theCatalogsGroupsAreItsModelsAndGamesStartOnTheDefaultsGroup() {
        assertEquals(listOf(AppleModel.APPLE_II_GROUP, AppleModel.IIGS_GROUP), AppleModel.CATALOG.groups)
        assertEquals(AppleModel.APPLE_II_GROUP, AppleModel.CATALOG.gamesGroup)
        assertEquals(AppleModel.IIGS, AppleModel.CATALOG.defaultOf(AppleModel.IIGS_GROUP))
        assertEquals(AppleModel.DEFAULT, AppleModel.CATALOG.defaultOf(AppleModel.APPLE_II_GROUP))
    }

    private fun lastModels(appleII: AppleModel) =
        LastModels.of(AppleModel.CATALOG, { group -> appleII.storedId.takeIf { group == appleII.group } }, AppleModel.IIGS.storedId)

    @Test
    fun onlyTheIigsIsNotAnAppleII() {
        assertEquals(listOf(AppleModel.IIGS), AppleModel.entries.filter { !it.isAppleII })
        assertEquals(listOf(AppleModel.IIGS), AppleModel.entries.filter { it.group == AppleModel.IIGS_GROUP })
    }

    @Test
    fun theStoredIdIsTheNativeIdSoSettingsAndSavesReadAsBefore() {
        for (model in AppleModel.entries) assertEquals(model.nativeId, model.storedId)
    }
}
