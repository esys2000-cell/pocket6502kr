package com.rainbowdev.pocket.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** A toast over the game: [long] stays about 3.5 s, else about 2 s. */
data class Notice(val text: String, val long: Boolean = false)

/**
 * What every owner tells the user: the OK dialog's messages ([dialog], its
 * part of the screen's state) and the toasts. The ViewModel and the parts
 * it hands work to (boot, disks, saves) all report through this one
 * object, so none of them needs the others to show something.
 */
class UiFeedback(private val dialog: ScreenPart<String>) {

    /**
     * Adds [messages] to the OK dialog. Messages are only ever added (a line
     * already showing isn't repeated); only OK ([dismissReport]) clears them,
     * so one step can't wipe what an earlier one reported.
     */
    fun report(messages: List<String>) {
        val lines = messages.flatMap { it.lines() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return
        dialog.update { text ->
            val showing = text.lines().filter { it.isNotBlank() }
            (showing + lines.filter { it !in showing }).joinToString("\n")
        }
    }

    fun report(message: String) = report(listOf(message))

    /** OK was tapped. */
    fun dismissReport() = dialog.update { "" }

    private val _notices = MutableSharedFlow<Notice>(extraBufferCapacity = 4)

    /** Short notes shown over the game (a toast that goes by itself), e.g. START A PROGRAM's progress. */
    val notices: SharedFlow<Notice> = _notices.asSharedFlow()

    fun notice(text: String, long: Boolean = false) {
        _notices.tryEmit(Notice(text, long))
    }

    private val _diskUnavailable = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /**
     * File names of disks that couldn't be opened: the disk library shows
     * "Folder changed. UPDATE" when one is emitted.
     */
    val diskUnavailable: SharedFlow<String> = _diskUnavailable.asSharedFlow()

    fun diskUnavailable(fileName: String) {
        _diskUnavailable.tryEmit(fileName)
    }
}
