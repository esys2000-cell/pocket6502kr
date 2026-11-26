package com.rainbowdev.pocket.libretro

import org.junit.rules.TemporaryFolder

/** A start's [CoreFolders] for a test: a game folder and a save folder, new ones in this temporary folder. */
fun TemporaryFolder.coreFolders(): CoreFolders = CoreFolders(game = newFolder(), saves = newFolder())
