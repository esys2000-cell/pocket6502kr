package com.pocket6502.debug

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager

/**
 * An empty screen that keeps the phone's screen on while it shows: the
 * phone checks (tools/check.bat) open it around the checks that have no
 * screen of their own, so the phone doesn't lock between the app's. Debug
 * builds only; it goes when the check's process does.
 */
class KeepScreenOnActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
