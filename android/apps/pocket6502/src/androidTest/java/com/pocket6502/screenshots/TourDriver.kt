package com.pocket6502.screenshots

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.rainbowdev.pocket.core.ModelFamily
import com.rainbowdev.pocket.library.ONLINE_LIBRARIES
import android.util.LogPrinter
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import com.pocket6502.ui.MainActivity
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.MachineSpeeds
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.input.FullKeyboardOpacity
import com.rainbowdev.pocket.input.InputSelection
import com.rainbowdev.pocket.library.EditsCodec
import com.rainbowdev.pocket.saves.GameBookmarkManager
import com.rainbowdev.pocket.saves.SaveStateDisks
import com.rainbowdev.pocket.saves.SessionOnStart
import com.rainbowdev.pocket.ui.AppSettings
import com.rainbowdev.pocket.ui.EmulatorViewModel
import com.rainbowdev.pocket.ui.LensPlace
import com.rainbowdev.pocket.ui.LensSize
import com.rainbowdev.pocket.ui.LensZoom
import com.rainbowdev.pocket.ui.PocketApplication
import com.rainbowdev.pocket.words.WordListChoice
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.regex.Pattern

/** A step of the tour couldn't be done: the shot is skipped, the tour goes on. */
class TourError(message: String) : Exception(message)

/** The save states on the phone, read as the app reads them. */
internal fun appSaves(context: Context): GameBookmarkManager =
    GameBookmarkManager(context, (context.applicationContext as PocketApplication).machines.saves)

/**
 * Drives the real app for [ScreenshotTour]: starts it with chosen settings,
 * taps buttons by the text on them (UiAutomator, which leaves the app's own
 * clock alone, unlike Compose's test rule) and saves screenshots.
 *
 * The tour changes settings, drives and the library as it goes;
 * tools/screenshots.bat backs up the app's data before and puts it back after.
 */
class TourDriver(val shotsDir: File) {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val app = context.applicationContext as PocketApplication
    val settings = app.settings
    private var scenario: ActivityScenario<MainActivity>? = null
    /** The open screen, to finish it directly if [close] hangs. */
    private var activity: MainActivity? = null

    // --- The app ---

    /**
     * Starts the app afresh with the tour's usual settings, then [setUp]
     * on top. A fresh start each scene: the screen reads its settings as it
     * opens, and one scene's menus can't leak into the next. [opening] is
     * what another app asks it to open (a profile file), if anything.
     */
    fun launch(opening: Intent? = null, setUp: AppSettings.() -> Unit = {}) {
        close()
        val models = app.machines.models
        settings.apply {
            // One scene's model doesn't carry into the next. BOOT starts a game on its family's
            // last-used model, so each family's goes back to its default too, whatever the phone
            // last played (a II Plus there gave a SPLIT keyboard instead of the IIe's TOUCHSCREEN).
            machine.setModel(models.default)
            models.families.forEach { machine.setLastModel(models.defaultOf(it)) }
            input.inputSelection = InputSelection.FIRST_LAUNCH.chooseSplit()
            input.fullKeyboardOpacityPercent = FullKeyboardOpacity.DEFAULT
            // The help's SPLIT and WORDS pictures are A–Z, whatever the phone was switched to.
            input.letterLayout = LetterLayout.ALPHABET
            view.videoShaderId = "off"
            // No lens over the shots unless a scene puts one up, wherever the phone left it.
            view.magnifierOn = false
            view.magnifierZoom = LensZoom.DEFAULT
            view.lensPlace = LensPlace.MIDDLE
            view.lensSize = LensSize.DEFAULT
            machine.showBorder = true
            machine.fastLoading = false
            models.all.map { it.speeds }.distinct().forEach { machine.setSpeedPercent(it, MachineSpeeds.STOCK_PERCENT) }
            models.all.mapNotNull { it.controlPorts }.distinct().forEach { machine.setControlPorts(it.default) }
            // Leaving saves the session (see leaveKeepingSession) but no CONTINUE panel shows.
            session.mode = SessionOnStart.DONT_OFFER
            haptics.enabled = false
            // WORDS's lists as a new install has them (English only), whatever the phone had.
            models.keyboards.all.forEach { wordLists.setWordLists(it, WordListChoice.DEFAULT.serialize()) }
            // No hint bubbles over the screenshots.
            hints.enabled = false
            setUp()
        }
        scenario = ActivityScenario.launch(
            opening?.setClass(context, MainActivity::class.java) ?: Intent(context, MainActivity::class.java)
        )
        // A screen that dims and locks mid-tour pauses the app and shoots black.
        device.wakeUp()
        scenario?.onActivity {
            activity = it
            it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        // Something opened (a profile file) puts its own dialog over the toolbar: the caller waits for that.
        if (opening == null) {
            find(By.desc("System"), LAUNCH_TIMEOUT_MS) ?: throw TourError("the app didn't start (no SYS button)")
        } else {
            find(By.pkg(context.packageName), LAUNCH_TIMEOUT_MS) ?: throw TourError("the app didn't start to open ${opening.data}")
        }
        settle(LAUNCH_SETTLE_MS)
    }

    /**
     * Closes the app's screen: like leaving the app, it saves the disks and session.
     *
     * ActivityScenario.close() first waits, with no time limit, for the app's
     * main thread to go quiet. After the 15-haptics shot on 2026-10-28 it never
     * did, until the app was closed by hand. So the close runs on its own
     * thread: if it's slow, the log gets what the main thread is doing (the
     * cause), and if it's stuck, the tour finishes the screen itself.
     */
    fun close() {
        val closing = scenario ?: return
        scenario = null
        val started = System.currentTimeMillis()
        val done = CountDownLatch(1)
        var failure: Throwable? = null
        Thread({
            runCatching { closing.close() }.onFailure { failure = it }
            done.countDown()
        }, "tour-close").start()
        if (!done.await(CLOSE_WATCHDOG_MS, TimeUnit.MILLISECONDS)) {
            Log.w(TAG, "closing the app is taking over ${CLOSE_WATCHDOG_MS / 1000} s; what the main thread is doing:")
            logMainThread()
            if (!done.await(CLOSE_TIMEOUT_MS - CLOSE_WATCHDOG_MS, TimeUnit.MILLISECONDS)) {
                Log.e(TAG, "closing the app is stuck; finishing the screen directly")
                logMainThread()
                // Posted, not waited on: what blocks the close may block a wait too.
                activity?.let { it.runOnUiThread { it.finish() } }
                if (!done.await(CLOSE_AFTER_FINISH_MS, TimeUnit.MILLISECONDS)) {
                    Log.e(TAG, "the app still didn't close; going on anyway")
                }
            }
        }
        activity = null
        failure?.let { Log.w(TAG, "closing the app failed", it) }
        Log.i(TAG, "closed the app in ${System.currentTimeMillis() - started} ms")
        settle(CLOSE_SETTLE_MS)
    }

    /**
     * Leaves the app with Home, as the user does, and waits until the running
     * game is saved as the last session (for CONTINUE). [close] can't be
     * trusted with that: it ends the screen at once, and the session save
     * queued when the app left the screen is dropped with it.
     */
    fun leaveKeepingSession() {
        val sessions = appSaves(context)
        val before = sessions.getSession()?.id
        device.pressHome()
        val deadline = System.currentTimeMillis() + SESSION_SAVE_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            val now = sessions.getSession()?.id
            if (now != null && now != before) {
                Log.i(TAG, "session saved on leaving")
                return
            }
            Thread.sleep(POLL_MS)
        }
        throw TourError("leaving the app saved no session")
    }

    /**
     * What the app's main thread did in [ms], logged as [what]: the tasks it
     * ran (all of them, drawn or not), the screen redraws among them, and the
     * kinds of task that ran most. An idle app runs almost none; one that
     * never stops queuing work never goes idle, and that blocks [close].
     */
    fun logMainThreadWork(what: String, ms: Long = WORK_COUNT_MS) {
        val open = activity ?: throw TourError("the app isn't running")
        val tasks = AtomicInteger()
        val kinds = java.util.concurrent.ConcurrentHashMap<String, Int>()
        val draws = AtomicInteger()
        // Looper calls it with ">>>>> Dispatching to <handler> <callback>: <what>" before each task.
        val printer = android.util.Printer { line ->
            if (line.startsWith(">>>>> Dispatching")) {
                tasks.incrementAndGet()
                val kind = line.substringAfter("Dispatching to ").replace(Regex("\\{[0-9a-f]+\\}"), "")
                    .replace(Regex("@[0-9a-f]+"), "")
                kinds.merge(kind, 1, Int::plus)
            }
        }
        val drawListener = ViewTreeObserver.OnDrawListener { draws.incrementAndGet() }
        val main = Looper.getMainLooper()
        // Posted, not waited on with onActivity: that waits for the app to go idle.
        val started = CountDownLatch(1)
        open.runOnUiThread {
            main.setMessageLogging(printer)
            open.window.decorView.viewTreeObserver.addOnDrawListener(drawListener)
            started.countDown()
        }
        if (!started.await(FIND_TIMEOUT_MS, TimeUnit.MILLISECONDS)) throw TourError("couldn't watch the app")
        settle(ms)
        val stopped = CountDownLatch(1)
        open.runOnUiThread {
            main.setMessageLogging(null)
            open.window.decorView.viewTreeObserver.removeOnDrawListener(drawListener)
            stopped.countDown()
        }
        stopped.await(FIND_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        Log.i(TAG, "in ${ms / 1000} s, $what: ${tasks.get()} main-thread tasks, ${draws.get()} redraws")
        kinds.entries.sortedByDescending { it.value }.take(TOP_KINDS).forEach { (kind, n) ->
            Log.i(TAG, "    $n × $kind")
        }
    }

    /** The main thread's stack and its queued messages, for a close that hangs. */
    private fun logMainThread() {
        val main = Looper.getMainLooper()
        main.thread.stackTrace.forEach { Log.w(TAG, "  at $it") }
        main.dump(LogPrinter(Log.WARN, TAG), "  ")
    }

    /** Runs [block] with the emulator's ViewModel, on the main thread. */
    fun <T> onEmulator(block: (EmulatorViewModel) -> T): T = onViewModel(EmulatorViewModel::class.java, block)

    /** Runs [block] with the screen's ViewModel of [type] (the one its composables get), on the main thread. */
    fun <VM : ViewModel, T> onViewModel(type: Class<VM>, block: (VM) -> T): T {
        val running = scenario ?: throw TourError("the app isn't running")
        var result: Result<T>? = null
        running.onActivity { result = runCatching { block(ViewModelProvider(it)[type]) } }
        return result!!.getOrThrow()
    }

    /** The app in front: another once the app has opened one (a browser). */
    val packageInFront: String get() = fresh().currentPackageName

    fun ejectAll() {
        onEmulator { vm ->
            vm.slots.forEach { vm.ejectDrive(it.id) }
        }
        settle(STEP_MS)
    }

    // --- Finding and tapping ---
    //
    // Compose doesn't tell UiAutomator when a screen changes in place (search
    // results, a page opening), so its node cache goes stale: the 2026-10-28
    // run read an empty SEARCH box under a filtered grid. Every lookup clears
    // the cache first, and waits poll a fresh tree.

    private fun fresh(): UiDevice {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) instrumentation.uiAutomation.clearCache()
        return device
    }

    private fun findNow(selector: BySelector): UiObject2? = fresh().findObject(selector)

    /** Everything on screen now matching [selector]. */
    fun findAllNow(selector: BySelector): List<UiObject2> = fresh().findObjects(selector)

    fun find(selector: BySelector, timeoutMs: Long = FIND_TIMEOUT_MS): UiObject2? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            findNow(selector)?.let { return it }
            if (System.currentTimeMillis() >= deadline) return null
            Thread.sleep(POLL_MS)
        }
    }

    /** The control showing [text]: exactly, else starting with it (Compose joins a row's texts), else by description. */
    fun findText(text: String, timeoutMs: Long = FIND_TIMEOUT_MS): UiObject2? =
        find(By.text(text), timeoutMs)
            ?: findNow(By.textStartsWith(text))
            ?: findNow(By.desc(text))

    fun has(text: String, timeoutMs: Long = SHORT_TIMEOUT_MS): Boolean = findText(text, timeoutMs) != null

    /** [text] on screen; a [TourError] saying what is when it isn't. */
    private fun shown(text: String): UiObject2 =
        findText(text) ?: throw TourError("no \"$text\" on screen (on screen: ${textsOnScreen()})")

    fun tap(text: String, settleMs: Long = STEP_MS) {
        shown(text).click()
        settle(settleMs)
    }

    /** Holds [text] down past the long-press time, then lets go: a key held alone locks. */
    fun hold(text: String) = hold(shown(text))

    /** The lowest control showing exactly [text]: a dialog's button under a title of the same word (PASTE). */
    fun tapButton(text: String) {
        find(By.text(text)) ?: throw TourError("no \"$text\" on screen (on screen: ${textsOnScreen()})")
        findAllNow(By.text(text)).maxByOrNull { it.visibleBounds.top }?.click()
        settle(STEP_MS)
    }

    /** Scrolls the list holding [inList] (e.g. a dialog's first row) until [text] shows, then taps it. */
    fun scrollToAndTap(text: String, inList: String) = scrollToAndTap(text, listHolding(inList))

    /** Scrolls [list] until [text] shows, then taps it: for a list whose first rows may have scrolled away. */
    fun scrollToAndTap(text: String, list: UiObject2) {
        scrollTo(text, list)
        tap(text)
    }

    /** Taps [label] in a list of choices (a game page's MACHINE, MODEL or ROM), marked ● when it's in use and ○ when not. */
    fun choose(label: String) {
        (findNow(By.text("○ $label")) ?: shown("● $label")).click()
        settle(STEP_MS)
    }

    /** The smallest scrollable list showing [inList] (e.g. a dialog's first row). */
    fun listHolding(inList: String): UiObject2 =
        findAllNow(By.scrollable(true).hasDescendant(By.textStartsWith(inList)))
            .minByOrNull { it.visibleBounds.width() * it.visibleBounds.height() }
            ?: throw TourError("no list with \"$inList\" (on screen: ${textsOnScreen()})")

    /** Scrolls [list] down (or [direction]) until [text] shows: it, or null when it never does. */
    fun scrollTo(text: String, list: UiObject2, direction: Direction = Direction.DOWN): UiObject2? =
        scrollUntil(list, direction) { findText(text, timeoutMs = 0) }

    /** A toolbar button, the toolbar dragged sideways to it if the picture's too narrow to show it. */
    fun tapToolbar(text: String) {
        scrollTo(text, listHolding("SYS"), Direction.RIGHT)
            ?: throw TourError("no \"$text\" on the toolbar (on screen: ${textsOnScreen()})")
        tap(text)
    }

    /**
     * Scrolls [list] down until [heading] shows, then up to the list's top
     * (as far as the list goes): a section of a long list framed from its
     * heading, whatever follows it. A scroll travels short of what it's asked
     * (touch slop), so it's measured again after each
     * and the rest scrolled, until the heading is in place. The heading, or
     * null when there's none.
     */
    fun scrollToHeading(heading: String, list: UiObject2): UiObject2? {
        if (scrollTo(heading, list) == null) return null
        val bounds = list.visibleBounds
        val target = bounds.top + (HEADING_MARGIN_DP * density).toInt()
        // Where the heading is now, read afresh: a UiObject2's bounds are the screen's as it is when asked.
        fun top(): Int? = findText(heading, timeoutMs = 0)?.visibleBounds?.top
        repeat(HEADING_SCROLLS) {
            val before = top() ?: return null
            val gap = before - target
            if (gap <= HEADING_TOLERANCE_PX) return findText(heading, timeoutMs = 0)
            // A finger dragged up over the list by the gap, slowly so it doesn't fling.
            val from = bounds.bottom - bounds.height() / 10
            device.swipe(bounds.centerX(), from, bounds.centerX(), (from - gap).coerceAtLeast(bounds.top), HEADING_SWIPE_STEPS)
            settle(POLL_MS)
            val after = top() ?: return null
            Log.i(TAG, "scrollToHeading $heading: ${gap}px to go, ${before - after}px moved (list $bounds, heading at $after)")
            // The list's end, or a drag too short to move it: as close as it gets.
            if (after == before) return findText(heading, timeoutMs = 0)
        }
        return findText(heading, timeoutMs = 0)
    }

    private val density: Float get() = context.resources.displayMetrics.density

    /** Scrolls [list] down until something matches [selector] (all of it on screen): it, or null when nothing does. */
    fun scrollTo(selector: BySelector, list: UiObject2): UiObject2? = scrollUntil(list, Direction.DOWN) { findNow(selector) }

    /** To the list's end in [direction]: where a scroll no longer changes what it shows. */
    private fun scrollUntil(list: UiObject2, direction: Direction, found: () -> UiObject2?): UiObject2? {
        repeat(MAX_SCROLLS) {
            found()?.let { return it }
            val before = textsIn(list)
            list.scroll(direction, SCROLL_PERCENT)
            settle(POLL_MS)
            if (textsIn(list) == before) return found()
        }
        return found()
    }

    private fun textsIn(list: UiObject2): List<String> =
        list.findObjects(By.text(Pattern.compile(".+", Pattern.DOTALL))).mapNotNull { runCatching { it.text }.getOrNull() }

    /** What the tour can see, for the report when something isn't found. */
    fun textsOnScreen(): String =
        findAllNow(By.text(Pattern.compile(".+", Pattern.DOTALL)))
            .mapNotNull { runCatching { it.text }.getOrNull() }
            .distinct().take(40).joinToString(" | ") { "\"$it\"" }

    /** The screen's accessibility tree as [name].xml: exactly what the tour can find. */
    fun dumpScreen(name: String) {
        File(shotsDir, "$name.xml").outputStream().use { fresh().dumpWindowHierarchy(it) }
    }

    fun tapDesc(description: String) {
        val target = find(By.desc(description)) ?: throw TourError("no \"$description\" button on screen")
        target.click()
        settle(STEP_MS)
    }

    /** A key pressed and let go, as a keyboard's arrow or a controller's d-pad sends it ([keyCode]: KEYCODE_DPAD_*). */
    fun pressKey(keyCode: Int) {
        device.pressKeyCode(keyCode)
        settle(STEP_MS)
    }

    /**
     * What has the focus now (framed for a controller's d-pad), or null: its
     * description, else its text. Android's own focus is on the view that
     * holds the whole Compose screen (a nameless android.view.View); the
     * button Compose has focused inside it is focused too, and named.
     */
    fun focusedNow(): String? = findAllNow(By.focused(true))
        .mapNotNull { it.contentDescription ?: it.text }
        .lastOrNull()

        /** Closes the open menu or dialog. */
    fun back() {
        device.pressBack()
        settle(STEP_MS)
    }

    /**
     * Puts the phone's typing keyboard away, as back does while it shows, so
     * what it covered (a dialog's buttons) can be tapped. A dialog asks for the
     * keyboard as it opens, so it's given [SHORT_TIMEOUT_MS] to come up; with
     * none (a hardware keyboard), nothing is pressed: back would close the dialog.
     */
    fun putAwayTypingKeyboard() {
        val deadline = SystemClock.uptimeMillis() + SHORT_TIMEOUT_MS
        while (!typingKeyboardShows()) {
            if (SystemClock.uptimeMillis() >= deadline) return
            settle(POLL_MS)
        }
        device.pressBack()
        settle(STEP_MS)
        if (typingKeyboardShows()) throw TourError("the typing keyboard stayed after back")
    }

    private fun typingKeyboardShows(): Boolean =
        instrumentation.uiAutomation.windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }

    /** RETURN, like a hardware keyboard: past a crack screen's "press a key". */
    fun pressReturn() {
        device.pressKeyCode(KeyEvent.KEYCODE_ENTER)
        settle(STEP_MS)
    }

    /**
     * The machine's text screen (as WORDS reads it), all its rows joined by
     * newlines; null while it shows a picture (no text) or nothing is running.
     */
    private fun screenText(): String? {
        val vm = onEmulator { it }
        val screen = runBlocking { vm.screen.readText() } ?: return null
        return (0 until screen.screenRows).joinToString("\n") { screen.line(it) }
    }

    /** Waits until the machine's text screen shows [text] (any case). */
    fun waitForScreenText(text: String, timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (screenText()?.contains(text, ignoreCase = true) == true) return
            settle(POLL_MS)
        }
        throw TourError("\"$text\" never showed on the machine's screen")
    }

    /** Waits until a line of the machine's text screen is exactly [line] (spaces round it aside): BASIC's answer, not the command. */
    fun waitForScreenLine(line: String, timeoutMs: Long) =
        waitForScreen("a line \"$line\"", timeoutMs) { lines -> lines.any { it.trim() == line } }

    /** Waits until the machine's text screen's lines satisfy [ready]; the error shows the screen as it was. */
    fun waitForScreen(what: String, timeoutMs: Long, ready: (List<String>) -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        var last: List<String>? = null
        while (System.currentTimeMillis() < deadline) {
            last = screenText()?.lines()
            if (last != null && ready(last)) return
            settle(POLL_MS)
        }
        throw TourError("no $what on the machine's screen:\n${last?.joinToString("\n") { it.trimEnd() } ?: "(no text)"}")
    }

    /** Types [text] (letters, digits, spaces) and RETURN on a hardware keyboard, as one plugged into the phone. */
    fun typeOnHardwareKeyboard(text: String) {
        for (c in text) {
            val code = when (c) {
                ' ' -> KeyEvent.KEYCODE_SPACE
                in 'A'..'Z', in 'a'..'z', in '0'..'9' -> KeyEvent.keyCodeFromString("KEYCODE_${c.uppercaseChar()}")
                else -> throw TourError("no hardware key for '$c'")
            }
            device.pressKeyCode(code)
        }
        pressReturn()
    }

    /**
     * Presses RETURN until the machine's screen no longer shows [text]: a
     * "press a key" screen that may not be reading keys yet when it first shows.
     */
    fun pressReturnUntilGone(text: String, timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (screenText()?.contains(text, ignoreCase = true) != true) return
            pressReturn()
            settle(RETURN_RETRY_MS)
        }
        throw TourError("\"$text\" stayed on the machine's screen after RETURN")
    }

    /** SPACE, like a hardware keyboard: Ultima V's intro skips to its menu. */
    fun pressSpace() {
        device.pressKeyCode(KeyEvent.KEYCODE_SPACE)
        settle(STEP_MS)
    }

    fun settle(ms: Long = STEP_MS) = Thread.sleep(ms)

    /** From the library's pane: ONLINE LIBRARIES, then the online library for [family], by its row's name ("APPLE II"). */
    fun openOnlineLibrary(family: ModelFamily) {
        tap(ONLINE_LIBRARIES)
        tap(family.title)
    }

    /**
     * Taps the machine's picture, the middle of the screen between the strips:
     * with a mouse plugged in, a click of its left button.
     */
    fun tapPicture(settleMs: Long = STEP_MS) {
        device.click(device.displayWidth / 2, device.displayHeight / 2)
        settle(settleMs)
    }

    fun waitFor(text: String, timeoutMs: Long = FIND_TIMEOUT_MS) {
        findText(text, timeoutMs) ?: throw TourError("\"$text\" never showed (on screen: ${textsOnScreen()})")
    }

    /** Waits for something described as [description] (an icon, a drawn key), as [tapDesc] finds it. */
    fun waitForDesc(description: String, timeoutMs: Long = FIND_TIMEOUT_MS) {
        find(By.desc(description), timeoutMs) ?: throw TourError("nothing described \"$description\" showed")
    }

    // --- The disk library ---

    /** DISK: the library's title cards (not the file list), with [search] typed in. */
    fun openLibrary(search: String = "") {
        // Already open (e.g. back from a page): DISK is under the library.
        if (!libraryOpen()) tapDesc("Game library")
        if (has("▦ GRID")) tap("▦ GRID")
        // Back from a game page left open last time.
        if (has("< ALL TITLES")) tap("< ALL TITLES")
        // The box is behind FIND; CLEAR empties and closes it.
        val open = findNow(By.clazz("android.widget.EditText"))
        if (search.isEmpty()) {
            if (open != null) tapExact("CLEAR")
        } else {
            if (open == null) tapExact("FIND")
            val box = find(By.clazz("android.widget.EditText")) ?: throw TourError("FIND didn't open the SEARCH box")
            box.text = search
            // FIND brings up the keyboard, which would cover the cards and the
            // shots. Its Search key only hides it (FindBar); back could close the library.
            device.pressEnter()
        }
        settle(STEP_MS)
    }

    /** The library is on screen: its search box, FIND, the file list's ▦ GRID or a game page. */
    private fun libraryOpen(): Boolean =
        find(By.clazz("android.widget.EditText"), SHORT_TIMEOUT_MS) != null ||
            listOf("FIND", "▦ GRID", "< ALL TITLES").any { findNow(By.text(it)) != null }

    /** Taps the button labelled exactly [text]: FIND and CLEAR could start a game's name too. */
    private fun tapExact(text: String) {
        val target = find(By.text(text)) ?: throw TourError("no \"$text\" on screen (on screen: ${textsOnScreen()})")
        target.click()
        settle(STEP_MS)
    }

    /**
     * Opens the subfolder [name] of the disk folder: its card in the grid
     * (📁 and the name), shown while nothing is searched for. Each folder has
     * its own cards, and the library opens on the disk folder at each launch.
     */
    fun openFolder(name: String) {
        openLibrary()
        folderCard(name).click()
        settle(STEP_MS)
    }

    /** The grid's folder card [name] (📁 and the name), in view now. */
    fun folderCard(name: String): UiObject2 =
        find(By.clickable(true).hasDescendant(By.text("📁")).hasDescendant(By.text(name)))
            ?: throw TourError("no folder \"$name\" in the library (on screen: ${textsOnScreen()})")

    /** Holds [target] down past the long-press time, then lets go: a card or a row is selected. */
    fun hold(target: UiObject2) {
        target.click(ViewConfiguration.getLongPressTimeout() * HOLD_PRESSES)
        settle(STEP_MS)
    }

    /**
     * Opens the page of the card whose title contains [title]: searched for
     * (in the subfolder [folder] if given), then tapped. A title with a
     * subtitle (*A Question of Scruples*, *4am crack*) shows on two lines, so
     * give the line to tap as [shown].
     */
    fun openTitle(title: String, shown: String = title, folder: String? = null) {
        card(title, shown, folder).click()
        waitFor("< ALL TITLES")
        settle(STEP_MS)
    }

    /**
     * The card whose title contains [title], searched for (in the subfolder
     * [folder] if given), with its badges and title as descendants. [shown]
     * is the line of the title to look for, as for [openTitle].
     */
    fun card(title: String, shown: String = title, folder: String? = null): UiObject2 {
        folder?.let(::openFolder)
        openLibrary(search = title)
        return cardInView(shown)
    }

    /**
     * The card in view now whose title shows [shown] (any case), without
     * searching: with its badges and title as descendants, as for [card].
     */
    fun cardInView(shown: String): UiObject2 {
        // Any case, like SEARCH itself. Only the cards, right of the drives: a
        // disk in a drive shows its file name there, which can match too.
        val anyCase = Pattern.compile(".*" + Pattern.quote(shown) + ".*", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        // The cards' top bar: the title count, the SEARCH box in its place, or
        // while cards are selected, how many are.
        val cardsLeft = (find(By.text(Pattern.compile(".*(TITLES?|SELECTED)")), SHORT_TIMEOUT_MS)
            ?: findNow(By.clazz("android.widget.EditText")))?.visibleBounds?.left
            ?: throw TourError("no title count in the library (on screen: ${textsOnScreen()})")
        val titleText = By.clazz("android.widget.TextView").text(anyCase)
        val deadline = System.currentTimeMillis() + FIND_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            val shownAt = findAllNow(titleText).firstOrNull { it.visibleBounds.left >= cardsLeft }?.visibleBounds
            // The smallest tappable thing around the title: its card, not the grid holding it.
            if (shownAt != null) findAllNow(By.clickable(true).hasDescendant(titleText))
                .filter { it.visibleBounds.contains(shownAt) }
                .minByOrNull { it.visibleBounds.width() * it.visibleBounds.height() }
                ?.let { return it }
            Thread.sleep(POLL_MS)
        }
        throw TourError("no title \"$shown\" in the library (on screen: ${textsOnScreen()})")
    }

    /** BOOTs [title] (in the subfolder [folder] if given) from its page and waits [waitMs] for the game to get going. */
    fun boot(title: String, waitMs: Long, folder: String? = null) {
        openTitle(title, folder = folder)
        tap("▶ BOOT")
        // Several disks and no saved start: BOOT asks which. The first is the catalog's pick.
        if (bootAsks(SHORT_TIMEOUT_MS)) tapFirstChoice()
        settle(waitMs)
    }

    /** BOOT's "Which one?" is up (either wording: it may add that it remembers). */
    fun bootAsks(timeoutMs: Long = FIND_TIMEOUT_MS): Boolean =
        find(By.textContains("to start from?"), timeoutMs) != null

    private fun tapFirstChoice() {
        val choice = findNow(By.textStartsWith("▶ ")) ?: throw TourError("no disk to pick")
        choice.click()
        settle(STEP_MS)
    }

    /**
     * Loads the newest save of a game whose title contains [title], made on
     * one of [group]'s models when given (a C64 game's and a IIgs game's
     * titles can match), else BOOTs it from [folder]. Never a save that
     * would roll back the disk files in the user's folder: those aren't in
     * the backup.
     */
    fun resumeOrBoot(title: String, bootWaitMs: Long, group: ModelGroup? = null, folder: String? = null) {
        val models = app.machines.models
        val save = appSaves(context).getAll()
            .filter { !it.hidden && it.gameDisplayName.contains(title, ignoreCase = true) }
            .filter { group == null || models.byStoredIdOrDefault(it.modelId).group == group }
            .maxByOrNull { it.lastPlayed }
        if (save != null) {
            val vm = onEmulator { it }
            val check = runBlocking { vm.saveStates.prepareLaunch(save) }
            if (check is SaveStateDisks.Check.Ready) {
                onEmulator { it.saveStates.launch(save, allowRollback = false) }
                settle(SAVE_LOAD_MS)
                return
            }
            Log.i(TAG, "save of \"$title\" would change disk files: booting instead")
        }
        boot(title, bootWaitMs, folder)
    }

    /**
     * Forgets every card's saved boot disk (★ BOOT, or an answer to BOOT's
     * question), so BOOT asks again on a card it can only guess for. Call
     * before [launch]: the library reads its edits as it opens. Everything
     * else in the edits files is kept; screenshots.bat puts the picks back.
     */
    fun forgetBootPicks() {
        val dir = File(context.filesDir, "disk_library")
        dir.listFiles { f -> f.name.endsWith(".edits.json") }?.forEach { file ->
            val codec = EditsCodec(app.machines.programs)
            val edits = codec.decode(file.readText())
            val picked = edits.choices.filterValues { it.boot != null }.keys
            if (picked.isNotEmpty()) {
                file.writeText(codec.encode(picked.fold(edits) { e, id -> e.withCard(id) { it.copy(boot = null) } }))
                Log.i(TAG, "forgot ${picked.size} boot pick(s) in ${file.name}")
            }
        }
    }

    /** The MOVE TO TITLE button on the row of [fileName]: the one level with the file name. */
    fun tapMoveToTitleOf(fileName: String) {
        val file = find(By.textContains(fileName)) ?: throw TourError("no disk $fileName on the page")
        val y = file.visibleBounds.centerY()
        val button = findAllNow(By.text("MOVE TO TITLE"))
            .minByOrNull { kotlin.math.abs(it.visibleBounds.centerY() - y) }
            ?: throw TourError("no MOVE TO TITLE next to $fileName")
        button.click()
        settle(STEP_MS)
    }

    // --- Screenshots ---

    /** Saves the screen as [name].jpg, cut to [crop] if given, after [settleMs] for it to finish drawing. */
    fun shot(name: String, crop: Rect? = null, settleMs: Long = SHOT_SETTLE_MS) {
        settle(settleMs)
        val screen = screen()
        val picture = crop?.let {
            val box = Rect(it).apply { intersect(0, 0, screen.width, screen.height) }
            Bitmap.createBitmap(screen, box.left, box.top, box.width(), box.height())
        } ?: screen
        File(shotsDir, "$name.jpg").outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        Log.i(TAG, "saved $name.jpg")
    }

    /** What the screen shows now, the game's picture included. */
    fun screen(): Bitmap = instrumentation.uiAutomation.takeScreenshot() ?: throw TourError("the screenshot failed")

    /**
     * Two fingers either side of [center], level with it, moved from
     * [fromHalfSpan] to [toHalfSpan] pixels away from it: a pinch in when
     * the span shrinks. UiAutomator pinches only inside an object it can
     * find, and the game's picture isn't one.
     */
    fun pinch(center: Point, fromHalfSpan: Int, toHalfSpan: Int) {
        val ui = instrumentation.uiAutomation
        val downTime = SystemClock.uptimeMillis()
        fun inject(action: Int, fingers: Int, halfSpan: Int) {
            val properties = Array(fingers) { i ->
                MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER }
            }
            val coords = Array(fingers) { i ->
                MotionEvent.PointerCoords().apply {
                    x = (center.x + if (i == 0) -halfSpan else halfSpan).toFloat()
                    y = center.y.toFloat()
                    pressure = 1f
                    size = 1f
                }
            }
            val event = MotionEvent.obtain(
                downTime, SystemClock.uptimeMillis(), action, fingers, properties, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
            )
            try {
                if (!ui.injectInputEvent(event, true)) throw TourError("the pinch couldn't be made")
            } finally {
                event.recycle()
            }
        }
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        inject(MotionEvent.ACTION_DOWN, 1, fromHalfSpan)
        inject(MotionEvent.ACTION_POINTER_DOWN or second, 2, fromHalfSpan)
        for (step in 1..PINCH_STEPS) {
            inject(MotionEvent.ACTION_MOVE, 2, fromHalfSpan + (toHalfSpan - fromHalfSpan) * step / PINCH_STEPS)
            SystemClock.sleep(PINCH_STEP_MS)
        }
        inject(MotionEvent.ACTION_POINTER_UP or second, 2, toHalfSpan)
        inject(MotionEvent.ACTION_UP, 1, toHalfSpan)
        settle(STEP_MS)
    }

    /**
     * PROFILES → EDIT on the active built-in profile → MAKE A COPY → OPEN EDITOR,
     * the copy's suggested name kept. The name dialog opens the typing keyboard,
     * which covers OPEN EDITOR on a landscape phone.
     */
    fun editActiveBuiltIn() {
        tap("INPUT")
        tap("PROFILES")
        tap("EDIT")
        tap("MAKE A COPY")
        putAwayTypingKeyboard()
        tap("OPEN EDITOR")
        waitFor("SAVE")
    }

    /** The toolbar's buttons and the running model's drive lights (and track), with a margin: for 02-toolbar. */
    fun toolbarBounds(): Rect {
        val first = find(By.desc("System"))?.visibleBounds ?: throw TourError("no toolbar")
        val labels = onEmulator { vm -> vm.state.value.machine.model.driveLights.map { it.label } }
        // A light's label ("8") could be anywhere's text: only those level with SYS.
        val lights = (labels.flatMap { findAllNow(By.text(it)) } + findAllNow(By.text(Pattern.compile("T\\d+"))))
            .map { it.visibleBounds }
            .filter { it.centerY() in first.top..first.bottom }
        val right = lights.maxOfOrNull { it.right } ?: throw TourError("no drive lights")
        val margin = first.height() / 4
        return Rect(first.left - margin, first.top - margin, right + margin, first.bottom + margin)
    }

    companion object {
        const val TAG = "ScreenshotTour"
        private const val LAUNCH_TIMEOUT_MS = 20_000L
        private const val LAUNCH_SETTLE_MS = 3_000L
        private const val CLOSE_SETTLE_MS = 3_000L
        /** A normal close takes a second or two. */
        private const val CLOSE_WATCHDOG_MS = 15_000L
        private const val CLOSE_TIMEOUT_MS = 30_000L
        private const val CLOSE_AFTER_FINISH_MS = 15_000L
        private const val WORK_COUNT_MS = 5_000L
        private const val TOP_KINDS = 5
        private const val FIND_TIMEOUT_MS = 8_000L
        private const val SHORT_TIMEOUT_MS = 1_500L
        private const val POLL_MS = 250L
        /** Only for a list that never ends: [scrollUntil] stops at a list's end. */
        private const val MAX_SCROLLS = 200
        private const val SCROLL_PERCENT = 0.8f
        /** Room above a heading [scrollToHeading] brings up. */
        private const val HEADING_MARGIN_DP = 16
        /** A heading's drag in steps of about 5 ms: slow enough not to fling. */
        private const val HEADING_SWIPE_STEPS = 60
        /** Scrolls [scrollToHeading] makes at most, each for what the last fell short by. */
        private const val HEADING_SCROLLS = 6
        /** Close enough to the heading's place: a scroll this short is only touch slop. */
        private const val HEADING_TOLERANCE_PX = 12
        private const val STEP_MS = 800L
        /** A [hold] lasts this many long-press times: well past one, whatever the phone's timing. */
        private const val HOLD_PRESSES = 2L
        private const val SHOT_SETTLE_MS = 700L
        private const val SAVE_LOAD_MS = 4_000L
        private const val SESSION_SAVE_TIMEOUT_MS = 15_000L
        /** Between RETURNs on a "press a key" screen. */
        private const val RETURN_RETRY_MS = 1_500L
        private const val JPEG_QUALITY = 92
        /** A pinch's moves, and the time between them: a finger's pace. */
        private const val PINCH_STEPS = 20
        private const val PINCH_STEP_MS = 10L
    }
}
