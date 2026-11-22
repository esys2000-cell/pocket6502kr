package com.rainbowdev.pocket.atari

import java.io.File

/** Save states of libretro-atari800's, changed for the tests. */
internal object AtariStates {
    /**
     * [state] naming [to] where it named the file [from] (the same length,
     * so the state stays whole): a file that isn't there, as a state saved
     * on the phone before patch 0014 names, its path cut short.
     */
    fun renameFile(state: File, from: String, to: String) {
        require(from.length == to.length) { "the same length, so the state's lengths still hold" }
        val bytes = state.readBytes()
        val at = String(bytes, Charsets.ISO_8859_1).indexOf(from)
        check(at >= 0) { "the state doesn't name $from" }
        to.toByteArray(Charsets.ISO_8859_1).copyInto(bytes, at)
        state.writeBytes(bytes)
    }
}
