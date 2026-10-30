package com.pocket6502.hints

/** Which hint is due now. Pure, so it's unit tested without Android. */
object HintRules {
    /**
     * The first hint in [catalog] that isn't [seen], whose condition holds
     * for [signals] and whose targets are all [onScreen]; null for none.
     */
    fun next(
        signals: HintSignals,
        onScreen: Set<HintTarget>,
        seen: Set<String>,
        catalog: List<HintSpec> = HintCatalog.ALL
    ): HintSpec? = catalog.firstOrNull { spec ->
        spec.id.key !in seen && stillDue(spec, signals, onScreen)
    }

    /**
     * [spec] makes sense now: its layer is in front, its targets are on
     * screen and its condition holds.
     */
    fun stillDue(spec: HintSpec, signals: HintSignals, onScreen: Set<HintTarget>): Boolean =
        signals.front == spec.layer && onScreen.containsAll(spec.targets) && spec.due(signals)
}
