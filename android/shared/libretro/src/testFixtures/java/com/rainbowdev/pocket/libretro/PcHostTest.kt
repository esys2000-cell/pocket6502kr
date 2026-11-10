package com.rainbowdev.pocket.libretro

/**
 * Marks a test class (JUnit's `@Category`) that runs the engine's own native
 * code on the PC, through [PcProcessLauncher]. The pcTest task runs these,
 * each class in a JVM of its own, and the unit tests leave them out
 * (pocket.libretro.pc-tests). A JVM takes one game, so a class has one.
 */
interface PcHostTest
