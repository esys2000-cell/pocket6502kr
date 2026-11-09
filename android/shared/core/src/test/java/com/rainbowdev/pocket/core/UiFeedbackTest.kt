package com.rainbowdev.pocket.core

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class UiFeedbackTest {
    private val dialog = ScreenPart.of("")
    private val ui = UiFeedback(dialog)

    @Test
    fun reportsAddUpLineByLineWithoutRepeats() {
        ui.report("Couldn't save A.dsk")
        ui.report(listOf("Couldn't save A.dsk", "Line one\nLine two", " "))
        assertEquals("Couldn't save A.dsk\nLine one\nLine two", dialog.current)
    }

    @Test
    fun onlyOkClearsTheMessages() {
        ui.report("Something")
        ui.report(emptyList())
        assertEquals("Something", dialog.current)
        ui.dismissReport()
        assertEquals("", dialog.current)
    }

    @Test
    fun noticesAndMissingDisksReachTheScreen() = runBlocking {
        val notice = async(start = CoroutineStart.UNDISPATCHED) { ui.notices.first() }
        val missing = async(start = CoroutineStart.UNDISPATCHED) { ui.diskUnavailable.first() }
        ui.notice("Starting", long = true)
        ui.diskUnavailable("Karateka.dsk")
        assertEquals(Notice("Starting", long = true), notice.await())
        assertEquals("Karateka.dsk", missing.await())
    }
}
