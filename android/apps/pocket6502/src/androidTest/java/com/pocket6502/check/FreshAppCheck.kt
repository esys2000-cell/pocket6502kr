package com.pocket6502.check

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleSoundCards
import com.pocket6502.screenshots.TourError
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the app shows before any machine has run since it opened: an engine,
 * once started, stays loaded for the app's life. tools/check.bat runs this
 * class first and on its own, in an app that has just opened; with the
 * other checks, one before it could have started a machine.
 */
@RunWith(AndroidJUnit4::class)
class FreshAppCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    /** SYS → AUDIO on the IIgs: its Mockingboard's switch can't be read or set until the IIgs has run. */
    @Test
    fun theIigsMockingboardWaitsForTheIigsToStart() = app.check {
        CheckRoms.assume(AppleModel.IIGS)
        launch { machine.setModel(AppleModel.IIGS) }
        if (state().machine.emuRunning) throw TourError("a machine is running as the app opens")
        systemMenu("AUDIO")
        val card = AppleSoundCards.IIGS_MOCKINGBOARD
        val waiting = "START THE ${AppleModel.IIGS.label} FIRST"
        find(By.hasDescendant(By.text(card.name.uppercase())).hasDescendant(By.text(waiting)))
            ?: throw TourError("the ${card.name} row doesn't say $waiting (on screen: ${textsOnScreen()})")
    }
}
