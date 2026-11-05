package com.pocket6502.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A toast over the game: [long] stays about 3.5 s, else about 2 s. */
data class Notice(val text: String, val long: Boolean = false)

/**
 * What the emulator screen is told: its state, the OK dialog's messages and
 * the toasts. The ViewModel and the parts it hands work to (boot, disks,
 * saves) all speak to the screen through this one object, so none of them
 * needs the others to show something.
 */
class UiFeedback(initial: EmulatorUiState) {

    private val _state = MutableStateFlow(initial)
    val state: StateFlow<EmulatorUiState> = _state.asStateFlow()

    /** The state now. */
    val current: EmulatorUiState get() = _state.value

    fun update(change: (EmulatorUiState) -> EmulatorUiState) = _state.update(change)

    /**
     * Adds [messages] to the OK dialog. Messages are only ever added (a line
     * already showing isn't repeated); only OK ([dismissReport]) clears them,
     * so one step can't wipe what an earlier one reported.
     */
    fun report(messages: List<String>) {
        val lines = messages.flatMap { it.lines() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return
        _state.update { s ->
            val showing = s.errorMsg.lines().filter { it.isNotBlank() }
            s.copy(errorMsg = (showing + lines.filter { it !in showing }).joinToString("\n"))
        }
    }

    fun report(message: String) = report(listOf(message))

    /** OK was tapped. */
    fun dismissReport() = _state.update { it.copy(errorMsg = "") }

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
