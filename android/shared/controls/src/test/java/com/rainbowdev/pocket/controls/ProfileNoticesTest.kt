package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KitKeyboard
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** [ProfileNotices]: what an import found, and how it's told. */
class ProfileNoticesTest {
    private fun keys(n: Int) = List(n) { UnpressableKey(KeyPlace.Strip("k$it"), "~") }

    @Test
    fun itSaysHowManyKeysAreNotValidAndHowManyLabelsWereShortened() {
        assertEquals(
            "3 keys are not valid on the Kit One. They are highlighted in the editor. 1 key label was shortened to fit.",
            ProfileNotices(keys(3), shortenedLabels = 1).text("Kit One")
        )
    }

    @Test
    fun oneKeyAndSeveralLabelsReadAsOneAndMany() {
        assertEquals("1 key is not valid on the Kit One. It is highlighted in the editor.", ProfileNotices(keys(1)).text("Kit One"))
        assertEquals("2 key labels were shortened to fit.", ProfileNotices(shortenedLabels = 2).text("Kit One"))
    }

    @Test
    fun itStaysShortHoweverManyKeysThereAre() {
        assertEquals(
            "a count only, never the keys themselves",
            "55 keys are not valid on the Kit One. They are highlighted in the editor.",
            ProfileNotices(keys(55)).text("Kit One")
        )
    }

    @Test
    fun nothingFoundSaysNothing() {
        assertTrue(ProfileNotices.NONE.isEmpty)
        assertEquals("", ProfileNotices.NONE.text("Kit One"))
    }

    @Test
    fun anImportWithAKeyItCantPressAndALongLabelLoadsAndSaysSo() {
        val profile = CustomInputProfile(
            id = "shared",
            controls = listOf(
                CustomControl("tilde", CustomSide.LEFT, LogicalBounds(0f, 1f, 6f, 3.5f), ControlSettings.Key("~", "~")),
                CustomControl("pod", CustomSide.LEFT, LogicalBounds(6f, 1f, 6f, 3.5f), ControlSettings.Key("E", "ESCAPE POD"))
            )
        )
        val file = ProfileCodec.encodeExport(KitModel.CATALOG.keyboards.profileFormat, KitKeyboard, profile).toString()

        val imported = CustomInputProfileStore.parseExport(file, KitModel.CATALOG.keyboards)

        assertEquals(listOf(UnpressableKey(KeyPlace.Strip("tilde"), "~")), imported.notices.unpressableKeys)
        assertEquals("ESCAPE POD is cut to 8 characters", 1, imported.notices.shortenedLabels)
        assertEquals("ESCAPE P", imported.profile.controls.single { it.id == "pod" }.let { (it.settings as ControlSettings.Key).text })
    }

    @Test
    fun anImportWithNothingWrongHasNoNotices() {
        val profile = CustomInputProfile(
            id = "fine",
            controls = listOf(CustomControl("space", CustomSide.LEFT, LogicalBounds(0f, 1f, 6f, 3.5f), ControlSettings.Key("SPC", "SPACE")))
        )
        val file = ProfileCodec.encodeExport(OrbModel.CATALOG.keyboards.profileFormat, OrbKeyboard.SMALL, profile).toString()

        assertTrue(CustomInputProfileStore.parseExport(file, OrbModel.CATALOG.keyboards).notices.isEmpty)
    }

    @Test
    fun aLabelIsCutOnlyWhenSomeOfItIsLost() {
        assertTrue("9 characters on a line", KeyLabelRules.cuts("ESCAPE PO"))
        assertTrue("3 lines", KeyLabelRules.cuts("A\nB\nC"))
        assertFalse("8 characters fit", KeyLabelRules.cuts("DOCK OFF"))
        assertFalse("spaces at the ends are tidied, not cut", KeyLabelRules.cuts("  LOOK  "))
        assertFalse("a blank line is dropped, not cut", KeyLabelRules.cuts("A\n\nB"))
    }
}
