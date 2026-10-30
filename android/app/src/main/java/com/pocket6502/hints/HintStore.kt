package com.pocket6502.hints

/** Where hints keep their two settings (PreferencesManager in the app, a map in tests). */
interface HintStore {
    var enabled: Boolean
    var seen: Set<String>
}
