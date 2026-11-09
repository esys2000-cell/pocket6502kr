package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.FakeEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ClipboardPasteTest {
    private val engine = FakeEngine()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var alive = true
    private val progress = CopyOnWriteArrayList<PasteUi?>()
    private val ended = CountDownLatch(1)

    private val paste = ClipboardPaste(
        engine = engine,
        scope = scope,
        alive = { alive },
        fastestSpeedPercent = { 390 },
        userSpeedPercent = { 100 },
        onProgress = { progress += it; if (it == null) ended.countDown() },
        pollMs = 5
    )

    @After fun tearDown() = scope.cancel()

    @Test fun `runs at the fastest speed and puts the user's back when it ends`() {
        engine.pasteRemaining = 3
        assertTrue(paste.start(ByteArray(5), charCount = 5))
        assertEquals(390, engine.speedPercent)
        assertEquals(PasteUi(0, 5), progress.first())
        // Wait for a poll to report 2 of 5 before saying it's all taken.
        val deadline = System.currentTimeMillis() + 2000
        while (PasteUi(2, 5) !in progress && System.currentTimeMillis() < deadline) Thread.sleep(2)
        assertTrue(PasteUi(2, 5) in progress)
        engine.pasteRemaining = -1 // the program took everything
        assertTrue(ended.await(2, TimeUnit.SECONDS))
        assertNull(progress.last())
        assertEquals(100, engine.speedPercent)
        assertFalse(paste.active)
    }

    @Test fun `a command is typed unseen at the user's speed`() {
        engine.speedPercent = 100
        engine.pasteRemaining = 3
        paste.start(ByteArray(5), charCount = 5, style = PasteStyle.COMMAND)
        assertEquals(PasteUi(0, 5, PasteStyle.COMMAND), progress.first())
        assertFalse(progress.first()!!.shown)
        assertEquals("no speed-up", 100, engine.speedPercent)
        engine.pasteRemaining = -1
        assertTrue(ended.await(2, TimeUnit.SECONDS))
        assertEquals(100, engine.speedPercent)
    }

    @Test fun `cancel tells the engine and ends once`() {
        engine.pasteRemaining = 5
        paste.start(ByteArray(5), charCount = 5)
        paste.cancel()
        assertTrue(engine.pasteCancelled)
        assertEquals(1, progress.count { it == null })
        assertEquals(100, engine.speedPercent)
    }

    @Test fun `nothing starts when the machine is off, the text is empty or the engine refuses`() {
        alive = false
        assertFalse(paste.start(ByteArray(3), charCount = 3))
        alive = true
        assertFalse(paste.start(ByteArray(0), charCount = 0))
        engine.pasteAccepted = false
        assertFalse(paste.start(ByteArray(3), charCount = 3))
        assertTrue(progress.isEmpty())
        assertNull(engine.speedPercent)
    }

    @Test fun `a stopped machine ends it without touching the speed`() {
        engine.pasteRemaining = 5
        paste.start(ByteArray(5), charCount = 5)
        engine.speedPercent = null
        alive = false
        assertTrue(ended.await(2, TimeUnit.SECONDS))
        assertNull(engine.speedPercent)
    }
}
