package com.pocket6502.check

import android.content.Intent
import android.graphics.Point
import android.graphics.Rect
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.input.AppleKeyboardFamily
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.rainbowdev.pocket.controls.CustomInputProfileStore
import com.rainbowdev.pocket.input.InputSelection
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Custom-controls profiles as the user keeps them, on the phone (tools/check.bat
 * app): one 0.9.0 saved, one made and edited in PROFILES, and one shared and
 * opened again (another app opening the file reaches the same import as
 * IMPORT's file picker). check.bat backs up the app's data first and puts
 * it back after, as for [AppCheck].
 */
@RunWith(AndroidJUnit4::class)
class ProfileCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    /** A profile file as 0.9.0 saved it is listed in PROFILES. */
    @Test
    fun aProfileSavedBy090IsListed() = app.check {
        val file = Saved090.writeProfile(checkContext)
        try {
            launchOnTouchscreen(AppleModel.IIGS)
            openProfiles()
            profileRow(Saved090.PROFILE_NAME)
        } finally {
            file.delete()
        }
    }

    /** NEW, a control added and SAVE; then EDIT, another added and SAVE: both kept, and the profile listed, after restarts. */
    @Test
    fun aProfileMadeAndEditedIsKeptAfterARestart() = app.check {
        makeProfile(MADE)
        close()
        launchOnTouchscreen(AppleModel.IIE_ENHANCED)
        openProfiles()
        profileRow(MADE).click()
        tap("EDIT")
        waitFor("SAVE")
        addControl("B1")
        tap("SAVE")
        waitForControls(MADE, 2)
        close()
        launchOnTouchscreen(AppleModel.IIE_ENHANCED)
        openProfiles()
        profileRow(MADE)
    }

    /** SHARE writes the profile's file; opened again, it's imported, named anew, and kept with its control. */
    @Test
    fun aSharedProfileOpensAsANewProfile() = app.check {
        makeProfile(MADE)
        profileRow(MADE).click()
        tap("SHARE")
        val shared = waitForSharedFile()
        // The share sheet.
        back()
        close()
        val uri = FileProvider.getUriForFile(checkContext, "${checkContext.packageName}.fileprovider", shared)
        launchOnTouchscreen(
            AppleModel.IIE_ENHANCED,
            opening = Intent(Intent.ACTION_VIEW).setDataAndType(uri, PROFILE_MIME).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
        find(By.text("IMPORT PROFILE")) ?: throw TourError("opening $shared didn't import it (on screen: ${textsOnScreen()})")
        nameProfile(IMPORTED, before = emptySet())
        tap("SAVE")
        waitForControls(IMPORTED, 1)
    }

    // --- Steps ---

    /** The app afresh on [model], on TOUCHSCREEN (PROFILES is its); opening [opening] if given. */
    private fun TourDriver.launchOnTouchscreen(model: AppleModel, opening: Intent? = null) {
        CheckRoms.assume(model)
        launch(opening) {
            machine.setModel(model)
            input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
        }
    }

    private fun TourDriver.openProfiles() {
        tap("INPUT")
        tap("PROFILES")
    }

    /** On the IIe: PROFILES → NEW, named [name], with a B0 button on the left strip, saved; back on PROFILES. */
    private fun TourDriver.makeProfile(name: String) {
        forgetCheckProfiles()
        launchOnTouchscreen(AppleModel.IIE_ENHANCED)
        openProfiles()
        val before = editBoxes()
        tap("NEW")
        nameProfile(name, before)
        addControl("B0")
        tap("SAVE")
        waitForControls(name, 1)
    }

    /** The check's own profiles, left by an earlier test of the run: gone, so their names are free. Call with the app closed. */
    private fun forgetCheckProfiles() {
        val family = AppleKeyboardFamily.APPLE_IIE
        CustomInputProfileStore.list(checkContext, family).getOrThrow().profiles
            .filter { it.name == MADE || it.name == IMPORTED }
            .forEach { CustomInputProfileStore.delete(checkContext, family, it.id).getOrThrow() }
    }

    private fun TourDriver.editBoxes(): Set<Rect> = findAllNow(By.clazz(EDIT_TEXT)).mapTo(HashSet()) { it.visibleBounds }

    /** The name dialog: [name] typed in its box (the one not on screen [before] it), then OPEN EDITOR. */
    private fun TourDriver.nameProfile(name: String, before: Set<Rect>) {
        val box = find(By.text("OPEN EDITOR"))?.let { findAllNow(By.clazz(EDIT_TEXT)).firstOrNull { it.visibleBounds !in before } }
            ?: throw TourError("no name box (on screen: ${textsOnScreen()})")
        box.text = name
        putAwayTypingKeyboard()
        tap("OPEN EDITOR")
        waitFor("SAVE")
    }

    /**
     * The editor's palette tile [tile] dragged onto the left strip: sideways,
     * as the palette needs, to the strip's label's column.
     */
    private fun TourDriver.addControl(tile: String) {
        val from = find(By.text(tile)) ?: throw TourError("no $tile in the palette (on screen: ${textsOnScreen()})")
        val strip = find(By.text("LEFT")) ?: throw TourError("no LEFT strip in the editor (on screen: ${textsOnScreen()})")
        from.drag(Point(strip.visibleBounds.centerX(), from.visibleBounds.centerY()))
        settle()
    }

    /** PROFILES' row for [name], scrolled to. */
    private fun TourDriver.profileRow(name: String): UiObject2 =
        find(By.text(name))
            ?: scrollTo(name, listHolding("MY PROFILES"))
            ?: throw TourError("no $name in PROFILES (on screen: ${textsOnScreen()})")

    /** The IIe's profile [name] is stored with [count] controls (the save is in the background). */
    private fun TourDriver.waitForControls(name: String, count: Int) {
        val deadline = System.currentTimeMillis() + STATE_MS
        var stored: Int? = null
        while (System.currentTimeMillis() < deadline) {
            stored = CustomInputProfileStore.list(checkContext, AppleKeyboardFamily.APPLE_IIE).getOrNull()
                ?.profiles?.firstOrNull { it.name == name }?.controls?.size
            if (stored == count) return
            settle(POLL_MS)
        }
        throw TourError("$name is stored with ${stored ?: "no"} controls, not $count")
    }

    /** The file SHARE wrote for the share sheet. */
    private fun waitForSharedFile(): File {
        val deadline = System.currentTimeMillis() + STATE_MS
        while (System.currentTimeMillis() < deadline) {
            File(checkContext.cacheDir, SHARED_DIR).listFiles { f -> f.name.endsWith(SHARED_SUFFIX) }
                ?.singleOrNull()?.let { return it }
            Thread.sleep(POLL_MS)
        }
        throw TourError("SHARE wrote no profile file")
    }

    private companion object {
        /** The check's profiles: made in PROFILES, and the shared one imported. */
        const val MADE = "Pocket check"
        const val IMPORTED = "Pocket check import"
        const val EDIT_TEXT = "android.widget.EditText"
        /** Where SHARE writes the file it sends, and its type (ProfileTransfer). */
        const val SHARED_DIR = "shared_profiles"
        const val SHARED_SUFFIX = ".pocket6502profile"
        const val PROFILE_MIME = "application/vnd.pocket6502.profile+json"
    }
}
