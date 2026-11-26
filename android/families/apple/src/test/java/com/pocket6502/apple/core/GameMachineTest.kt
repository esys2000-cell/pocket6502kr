package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.LastModels
import org.junit.Assert.assertEquals
import org.junit.Test

/** The machine follows the game: which model BOOT starts a library game on, the IIgs one of the Apple II family's. */
class GameMachineTest {
    private val appleIIModels = AppleModel.entries.filter { it.isAppleII }

    /** A disk only the IIgs's drives take (an 800K one) starts on the IIgs, whatever the family last used. */
    @Test
    fun aGameOnlyTheIigsTakesStartsTheIigs() {
        for (appleII in appleIIModels) {
            assertEquals(AppleModel.IIGS, lastModels(appleII).forGame(iigsOnly, GameChoice.Default))
        }
    }

    /** A 5.25" disk both engines take starts on the family's last used: the II-to-IIe one, or the IIgs. */
    @Test
    fun aGameBothTakeStartsOnTheFamilysLastUsedIigsIncluded() {
        for (appleII in appleIIModels) {
            assertEquals(appleII, lastModels(appleII).forGame(both, GameChoice.Default))
        }
        assertEquals(AppleModel.IIGS, lastModels(AppleModel.IIGS).forGame(both, GameChoice.Default))
        assertEquals("one only the II-to-IIe take starts on their default", AppleModel.DEFAULT,
            lastModels(AppleModel.IIGS).forGame(appleIIOnly, GameChoice.Default))
    }

    /** The IIgs chosen in SYS → MODEL is the Apple II family's from then on, as any of its models is. */
    @Test
    fun usingTheIigsMakesItTheFamilysModel() {
        val models = lastModels(AppleModel.II_PLUS).using(AppleModel.IIGS)
        assertEquals(AppleModel.IIGS, models.forFamily(AppleModel.FAMILY))
        assertEquals(AppleModel.IIE_ORIGINAL, models.using(AppleModel.IIE_ORIGINAL).forFamily(AppleModel.FAMILY))
    }

    @Test
    fun theFamilysModelIsTheKeptOneThenTheCurrentOneThenItsDefault() {
        val iie = AppleModel.IIE_ORIGINAL.storedId
        val iigs = AppleModel.IIGS.storedId
        fun family(kept: Int?, current: Int?) =
            LastModels.of(AppleModel.CATALOG, { kept }, current).forFamily(AppleModel.FAMILY)
        assertEquals(AppleModel.II_PLUS, family(kept = AppleModel.II_PLUS.storedId, current = iie))
        assertEquals("nothing kept yet", AppleModel.IIE_ORIGINAL, family(kept = null, current = iie))
        assertEquals("a kept IIgs is the family's", AppleModel.IIGS, family(kept = iigs, current = iie))
        assertEquals("a model this version doesn't know", AppleModel.DEFAULT, family(kept = -7, current = null))
    }

    @Test
    fun theCatalogsGroupsAreItsModelsAndGamesStartOnTheDefaultsGroup() {
        assertEquals(listOf(AppleModel.APPLE_II_GROUP, AppleModel.IIGS_GROUP), AppleModel.CATALOG.groups)
        assertEquals(AppleModel.APPLE_II_GROUP, AppleModel.CATALOG.gamesGroup)
        assertEquals(AppleModel.IIGS, AppleModel.CATALOG.defaultOf(AppleModel.IIGS_GROUP))
        assertEquals(AppleModel.DEFAULT, AppleModel.CATALOG.defaultOf(AppleModel.APPLE_II_GROUP))
    }

    private fun lastModels(last: AppleModel) = LastModels.of(AppleModel.CATALOG, { last.storedId }, AppleModel.IIGS.storedId)

    private val iigsOnly = listOf(AppleModel.IIGS_GROUP)
    private val appleIIOnly = listOf(AppleModel.APPLE_II_GROUP)
    private val both = listOf(AppleModel.APPLE_II_GROUP, AppleModel.IIGS_GROUP)

    /** The IIgs runs the II-to-IIe's software, so AUTO may start their games on it; they don't run the IIgs's. */
    @Test
    fun theIigsRunsAppleIISoftwareAndNotTheOtherWayRound() {
        assertEquals(setOf(AppleModel.APPLE_II_GROUP), AppleModel.IIGS_GROUP.runs)
        assertEquals(emptySet<Any>(), AppleModel.APPLE_II_GROUP.runs)
    }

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
