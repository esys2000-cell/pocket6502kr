package com.rainbowdev.pocket.design.hints

/** Where hints keep their two settings ([AppHintStore] in the app, a map in tests). */
interface HintStore {
    var enabled: Boolean
    var seen: Set<String>
}
