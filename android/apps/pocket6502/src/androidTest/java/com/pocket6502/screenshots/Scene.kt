package com.pocket6502.screenshots

/** A part of [ScreenshotTour]: it starts the app afresh, then saves [shots]. */
internal class Scene(val shots: List<String>, val run: TourDriver.() -> Unit)

internal fun scene(vararg shots: String, run: TourDriver.() -> Unit) = Scene(shots.toList(), run)
