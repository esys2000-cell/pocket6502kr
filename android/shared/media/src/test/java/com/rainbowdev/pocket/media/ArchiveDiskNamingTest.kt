package com.rainbowdev.pocket.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The general archive-name rules with only the words every archive shares. */
class ArchiveDiskNamingTest {
    private val common = ArchiveDiskNaming(ArchiveWords.COMMON)

    private val tosecSet = listOf(
        "Ultima V - Warriors of Destiny (1988)(Origin)(Disk 1 of 3 Side A)[!].d64",
        "Ultima V - Warriors of Destiny (1988)(Origin)(Disk 1 of 3 Side B)[!].d64",
        "Ultima V - Warriors of Destiny (1988)(Origin)(Disk 2 of 3 Side A)[!].d64"
    )

    @Test
    fun aTosecSetIsOneGameNamedWithoutItsTags() {
        val folder = tosecSet + "Boulder Dash (1984)(First Star).d64"
        assertEquals(listOf(listOf(0, 1, 2), listOf(3)), common.groups(folder))
        assertEquals("Ultima V - Warriors of Destiny", common.displayTitle(tosecSet[0]))
        assertEquals(listOf("1988", "Origin"), common.tags(tosecSet[0]))
        assertEquals("Disk 1 Side B", common.diskLabel(tosecSet[1], tosecSet))
    }

    @Test
    fun aDiskNamedForItsJobIsLabelledFromTheWords() {
        val set = listOf("wasteland.d64", "wasteland_boot.d64", "wasteland_data.d64")
        assertEquals(listOf(listOf(0, 1, 2)), common.groups(set))
        assertEquals("Boot", common.diskLabel(set[1], set))
        assertEquals("wasteland_boot.d64", common.guessBoot(set.map { it to common.diskLabel(it, set) }))
    }

    @Test
    fun companionDisksGoTogetherOnlyWhenTheArchiveNamesThem() {
        val folder = listOf("Spy Kit (Kids) work disk.d64", "Spy Kit (Kids).d64")
        assertNull(common.titles.companionPrefix(folder[0]))
        val withCompanions = ArchiveDiskNaming(words(companionDisk = Regex("""\bwork\s+disk\b""")))
        assertEquals("spy kit (kids)", withCompanions.titles.companionPrefix(folder[0]))
        assertEquals(listOf(listOf(0, 1)), withCompanions.groups(folder))
    }

    @Test
    fun releaseNoiseComesFromTheWords() {
        assertEquals("Frogger Cracked", common.displayTitle("frogger_cracked.d64"))
        val withNoise = ArchiveDiskNaming(words(noise = listOf(Regex("""(?i)\bcracked\b"""))))
        assertEquals("Frogger", withNoise.displayTitle("frogger_cracked.d64"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun roleLabelsMustBeDiskLabels() {
        ArchiveWords(diskLabels = mapOf("boot" to "Boot"), roleLabels = setOf("boot", "intro"), keepUpper = emptySet())
    }

    private fun words(noise: List<Regex> = emptyList(), companionDisk: Regex? = null) = ArchiveWords(
        ArchiveWords.COMMON.diskLabels,
        ArchiveWords.COMMON.roleLabels,
        ArchiveWords.COMMON.keepUpper,
        noise = noise,
        companionDisk = companionDisk
    )
}
