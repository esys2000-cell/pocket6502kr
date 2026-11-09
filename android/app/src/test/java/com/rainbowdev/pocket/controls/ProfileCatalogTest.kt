package com.rainbowdev.pocket.controls

import com.pocket6502.input.AppleKeyboardFamily
import com.rainbowdev.pocket.core.KeyboardLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileCatalogTest {
    private val iie = AppleKeyboardFamily.APPLE_IIE

    private val shippedUltima = CustomInputProfile(id = "game-ultima-v", name = "Ultima V")

    @Test
    fun loadListsSavedProfilesThenBuiltInsAndFlagsTheBuiltIns() {
        val mine = CustomInputProfile(id = "8c1e-uuid", name = "Pacman")
        val catalog = ProfileCatalog(FakeStorage(listOf(mine))) { listOf(shippedUltima) }

        val loaded = catalog.load(iie).getOrThrow()

        assertEquals(listOf(mine, shippedUltima), loaded.profiles)
        assertEquals(setOf("game-ultima-v"), loaded.builtInIds)
    }

    @Test
    fun savedFileWithABuiltInIdIsIgnoredSoTheShippedVersionWins() {
        val oldCopy = shippedUltima.copy(name = "Ultima V (old dev build)")
        val catalog = ProfileCatalog(FakeStorage(listOf(oldCopy))) { listOf(shippedUltima) }

        val loaded = catalog.load(iie).getOrThrow()

        assertEquals(listOf(shippedUltima), loaded.profiles)
    }

    @Test
    fun builtInsFailingToLoadStillLeavesThePlayersProfiles() {
        val mine = CustomInputProfile(id = "8c1e-uuid", name = "Pacman")
        val catalog = ProfileCatalog(FakeStorage(listOf(mine))) { error("bad asset") }

        val loaded = catalog.load(iie).getOrThrow()

        assertEquals(listOf(mine), loaded.profiles)
        assertTrue(loaded.builtInIds.isEmpty())
    }

    @Test
    fun builtInCannotBeSavedOrDeleted() {
        val storage = FakeStorage(emptyList())
        val catalog = ProfileCatalog(storage) { listOf(shippedUltima) }

        assertTrue(catalog.save(iie, shippedUltima).isFailure)
        assertTrue(catalog.delete(iie, shippedUltima.id).isFailure)
        assertTrue(storage.saved.isEmpty())
        assertTrue(storage.deleted.isEmpty())
    }

    @Test
    fun playersProfileIsSavedAndDeleted() {
        val mine = CustomInputProfile(id = "8c1e-uuid", name = "Pacman")
        val storage = FakeStorage(emptyList())
        val catalog = ProfileCatalog(storage) { emptyList() }

        assertTrue(catalog.save(iie, mine).isSuccess)
        assertTrue(catalog.delete(iie, mine.id).isSuccess)
        assertEquals(listOf(mine), storage.saved)
        assertEquals(listOf(mine.id), storage.deleted)
    }

    private class FakeStorage(private val stored: List<CustomInputProfile>) : ProfileStorage {
        val saved = mutableListOf<CustomInputProfile>()
        val deleted = mutableListOf<String>()

        override fun list(family: KeyboardLayout) =
            Result.success(CustomInputProfileCatalog(stored, emptyList()))

        override fun save(family: KeyboardLayout, profile: CustomInputProfile): Result<Unit> {
            saved += profile
            return Result.success(Unit)
        }

        override fun delete(family: KeyboardLayout, profileId: String): Result<Unit> {
            deleted += profileId
            return Result.success(Unit)
        }
    }
}
