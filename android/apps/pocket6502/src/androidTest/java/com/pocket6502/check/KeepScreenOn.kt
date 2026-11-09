package com.pocket6502.check

import androidx.test.core.app.ActivityScenario
import com.pocket6502.debug.KeepScreenOnActivity
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * Keeps the phone's screen on through a check with no screen of its own
 * (the engine checks), by showing [KeepScreenOnActivity] around it. The
 * app's checks keep it on with the app's own window (TourDriver.launch).
 */
class KeepScreenOn : TestRule {
    override fun apply(base: Statement, description: Description) = object : Statement() {
        override fun evaluate() {
            ActivityScenario.launch(KeepScreenOnActivity::class.java).use { base.evaluate() }
        }
    }
}
