package com.pocket6502.kegsspike

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.util.Log
import android.view.Choreographer
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.Toast
import java.io.File

/**
 * Throwaway test: KEGS 1.38 on a phone. First run asks for a IIgs ROM and a
 * disk image (pick both at once), copies them into app storage, then
 * boots. Touch = mouse: the finger is the pointer, finger down = button.
 *
 * Keys: a USB/Bluetooth keyboard works as the IIgs keyboard (Left Alt =
 * Open Apple, Right Alt = Option). A gamepad's D-pad is the arrow keys and
 * A/B are Open Apple/Option (the IIgs joystick buttons). The bar at the
 * bottom has the soft keyboard and the keys a phone lacks; "Power" switches
 * the IIgs off and on, "Files" picks a different ROM/disk and powers on.
 * Battery RAM (Control Panel settings) is kept between runs.
 *
 * Timing: the native loop makes frames on its own steady 59.92 Hz clock;
 * this side shows the newest one on each display vsync (Choreographer),
 * like Pocket6502's VsyncRenderer. Both log their timing every 5 s.
 */
class MainActivity : Activity(), Choreographer.FrameCallback {

    private external fun nativeStart(dir: String, rom: String, disk: String, slot: Int, disk2: String, slot2: Int): Int
    private external fun nativeFrameWidth(): Int
    private external fun nativeFrameHeight(): Int
    private external fun nativeRunLoop(): Int
    private external fun nativeStop()
    private external fun nativeTakeFrame(bitmap: Bitmap, lastSeq: Int): Int
    private external fun nativeFrameSeq(): Int
    private external fun nativeMouse(x: Int, y: Int, down: Boolean)
    private external fun nativeMouseMove(dx: Int, dy: Int, down: Boolean)
    private external fun nativeMouseSync()
    private external fun nativeSetPaused(paused: Boolean)
    private external fun nativeAndroidKey(keyCode: Int, up: Boolean): Boolean
    private external fun nativeIsIigsKey(keyCode: Int): Boolean
    private external fun nativeKey(a2code: Int, up: Boolean)
    private external fun nativeType(ch: Int)
    private external fun nativeCtrlReset(reboot: Boolean)
    private external fun nativeNewMachine(rom: String, disk: String, slot: Int, disk2: String, slot2: Int)

    private lateinit var screen: ScreenView
    private var emuThread: Thread? = null
    @Volatile private var running = false
    private var frame: Bitmap? = null
    private var lastSeq = 0
    @Volatile private var resumed = false

    // Display-side stats, logged every 5 s.
    private var statStart = 0L
    private var lastShown = 0L
    private var vsyncs = 0
    private var shown = 0
    private var skipped = 0
    private var maxGapNs = 0L
    private var gapsOver20 = 0
    private var gapsOver34 = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        System.loadLibrary("kegsspike")
        screen = ScreenView(this)
        screen.touchpad = getPreferences(Context.MODE_PRIVATE).getBoolean("touchpad", true)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(screen, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(buttonBar(), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        setContentView(root)
        if (romFile().exists() && diskFile() != null) startEmulator() else pickFiles()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        if (running) nativeSetPaused(false)
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onPause() {
        super.onPause()
        resumed = false
        if (running) nativeSetPaused(true)
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (running) nativeStop()
    }

    // ---- buttons ----

    private fun buttonBar(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun add(label: String, setup: Button.() -> Unit) {
            row.addView(Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 13f
                minWidth = 0
                minimumWidth = 0
                isFocusable = false      // keys go to the screen, not the button
                setup()
            })
        }
        // A key that stays down while the button is held (arrows, Apple keys).
        fun holdKey(label: String, a2code: Int) = add(label) {
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { v.isPressed = true; nativeKey(a2code, false) }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.isPressed = false; nativeKey(a2code, true) }
                }
                true
            }
        }
        // Machine buttons first so they are always on screen; keys after.
        add("Files") { setOnClickListener { pickFiles() } }
        add("Power") { setOnClickListener { powerCycle() } }
        add(mouseLabel()) {
            setOnClickListener {
                screen.touchpad = !screen.touchpad
                getPreferences(Context.MODE_PRIVATE).edit().putBoolean("touchpad", screen.touchpad).apply()
                (it as Button).text = mouseLabel()
                Toast.makeText(this@MainActivity,
                    if (screen.touchpad) "Touchpad: drag to move, tap to click, tap then drag to drag"
                    else "Tap to point: the pointer goes where you touch",
                    Toast.LENGTH_SHORT).show()
            }
        }
        add("Keyboard") { setOnClickListener { toggleSoftKeyboard() } }
        holdKey("Esc", A2_ESC)
        holdKey("Return", A2_RETURN)
        holdKey("←", A2_LEFT)
        holdKey("→", A2_RIGHT)
        holdKey("↑", A2_UP)
        holdKey("↓", A2_DOWN)
        holdKey("Open Apple", A2_COMMAND)
        holdKey("Option", A2_OPTION)
        holdKey("Ctrl", A2_CTRL)
        add("Ctrl-Reset") { setOnClickListener { nativeCtrlReset(false) } }
        add("Reboot") { setOnClickListener { nativeCtrlReset(true) } }   // Ctrl-Open Apple-Reset
        return HorizontalScrollView(this).apply {
            addView(row)
            isFocusable = false
        }
    }

    private fun mouseLabel() = if (screen.touchpad) "Mouse: Pad" else "Mouse: Tap"

    private fun toggleSoftKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        screen.requestFocus()
        @Suppress("DEPRECATION")
        imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)
    }

    private fun powerCycle() {
        val disk = diskFile() ?: return
        if (!running) return
        val disk2 = disk2File()
        nativeNewMachine(romFile().absolutePath, disk.absolutePath, slotFor(disk),
            disk2?.absolutePath ?: "", disk2?.let { slotFor(it) } ?: 0)
        Toast.makeText(this, "Power off and on", Toast.LENGTH_SHORT).show()
    }

    // ---- keys ----

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!running) return super.dispatchKeyEvent(event)
        val down = event.action == KeyEvent.ACTION_DOWN
        val up = event.action == KeyEvent.ACTION_UP
        if (!down && !up) return super.dispatchKeyEvent(event)
        // The soft keyboard's keys (Enter, Delete ...) come as key events from
        // the virtual keyboard: type what they mean, press and release at once.
        if (event.deviceId == KeyCharacterMap.VIRTUAL_KEYBOARD) {
            if (!down) return true
            val ch = event.unicodeChar
            if (ch != 0) nativeType(ch)
            else if (nativeAndroidKey(event.keyCode, false)) nativeAndroidKey(event.keyCode, true)
            else return super.dispatchKeyEvent(event)
            return true
        }
        // A real keyboard or gamepad: key down/up as they happen. The IIgs
        // repeats held keys itself, so Android's repeats are dropped.
        if (down && event.repeatCount > 0) {
            return nativeIsIigsKey(event.keyCode) || super.dispatchKeyEvent(event)
        }
        if (nativeAndroidKey(event.keyCode, up)) return true
        return super.dispatchKeyEvent(event)
    }

    // ---- frames ----

    override fun doFrame(frameTimeNanos: Long) {
        if (!resumed) return
        Choreographer.getInstance().postFrameCallback(this)
        val bmp = frame ?: return
        vsyncs++
        val moved = nativeTakeFrame(bmp, lastSeq)
        if (moved > 0) {
            lastSeq += moved
            skipped += moved - 1
            shown++
            if (lastShown != 0L) {
                val gap = frameTimeNanos - lastShown
                if (gap > maxGapNs) maxGapNs = gap
                if (gap > 20_000_000L) gapsOver20++
                if (gap > 34_000_000L) gapsOver34++
            }
            lastShown = frameTimeNanos
            screen.invalidate()
        }
        if (statStart == 0L) statStart = frameTimeNanos
        val secs = (frameTimeNanos - statStart) / 1e9
        if (secs >= 5.0) {
            Log.i(TAG, "frames shown: %.2f/s, vsyncs %.1f/s, never shown %d, max gap %.1f ms, gaps >20ms %d, >34ms %d"
                .format(shown / secs, vsyncs / secs, skipped, maxGapNs / 1e6, gapsOver20, gapsOver34))
            statStart = frameTimeNanos
            vsyncs = 0; shown = 0; skipped = 0; maxGapNs = 0; gapsOver20 = 0; gapsOver34 = 0
        }
    }

    // ---- files ----

    private fun romFile() = File(filesDir, "rom.bin")
    // disk.* boots (drive 1); disk2.* goes in the next drive, for a game disk
    // next to a system disk.
    private fun diskFile(): File? = filesDir.listFiles()?.firstOrNull { it.name.startsWith("disk.") }
    private fun disk2File(): File? = filesDir.listFiles()?.firstOrNull { it.name.startsWith("disk2.") }

    // A disk with an operating system on it: GS/OS / ProDOS system disks.
    private fun isSystemDisk(name: String) =
        Regex("sys|gs.?os|prodos|finder", RegexOption.IGNORE_CASE).containsMatchIn(name)

    // 140K images go in the 5.25" drive (slot 6); everything else in the
    // 3.5" drive (slot 5).
    private fun slotFor(disk: File): Int =
        if (disk.length() in 143_000L..144_000L || disk.extension in setOf("dsk", "do", "nib")) 6 else 5

    private fun pickFiles() {
        Toast.makeText(this, "Pick a IIgs ROM and/or a disk image", Toast.LENGTH_LONG).show()
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(intent, PICK)
    }

    @Deprecated("Fine for a test app")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK || resultCode != RESULT_OK || data == null) return
        val uris = buildList {
            data.clipData?.let { c -> for (i in 0 until c.itemCount) add(c.getItemAt(i).uri) }
            data.data?.let { add(it) }
        }.distinct()
        // ROMs by size. Disks: one picked = it boots, nothing else. Two picked
        // = the system disk (by name) boots and the other goes in drive 2.
        val disks = mutableListOf<Pair<Uri, String>>()
        for (uri in uris) {
            val (name, size) = nameAndSize(uri)
            if (size == 131072L || size == 262144L) copy(uri, romFile()) else disks += uri to name
        }
        if (disks.isNotEmpty()) {
            filesDir.listFiles()?.filter { it.name.startsWith("disk.") || it.name.startsWith("disk2.") }
                ?.forEach { it.delete() }
            val ordered = disks.sortedByDescending { isSystemDisk(it.second) }
            ordered.take(2).forEachIndexed { i, (uri, name) ->
                val ext = name.substringAfterLast('.', "po").lowercase()
                copy(uri, File(filesDir, (if (i == 0) "disk." else "disk2.") + ext))
            }
            val shown = ordered.take(2).mapIndexed { i, d -> "Drive ${i + 1}: ${d.second}" }
            Toast.makeText(this, shown.joinToString("\n"), Toast.LENGTH_LONG).show()
        }
        when {
            !romFile().exists() || diskFile() == null -> pickFiles()
            running -> powerCycle()
            else -> startEmulator()
        }
    }

    private fun nameAndSize(uri: Uri): Pair<String, Long> =
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            c.moveToFirst()
            c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) to
                c.getLong(c.getColumnIndexOrThrow(OpenableColumns.SIZE))
        } ?: ("disk.po" to 0L)

    private fun copy(uri: Uri, to: File) {
        contentResolver.openInputStream(uri)!!.use { i -> to.outputStream().use { i.copyTo(it) } }
    }

    private fun startEmulator() {
        if (emuThread != null) return
        val disk = diskFile()!!
        val disk2 = disk2File()
        emuThread = Thread({
            val ret = nativeStart(filesDir.absolutePath, romFile().absolutePath, disk.absolutePath, slotFor(disk),
                disk2?.absolutePath ?: "", disk2?.let { slotFor(it) } ?: 0)
            if (ret != 0) {
                runOnUiThread { Toast.makeText(this, "KEGS start failed: $ret (see kegs.log)", Toast.LENGTH_LONG).show() }
                return@Thread
            }
            val bmp = Bitmap.createBitmap(nativeFrameWidth(), nativeFrameHeight(), Bitmap.Config.ARGB_8888)
            runOnUiThread {
                frame = bmp
                screen.frame = bmp
                lastSeq = nativeFrameSeq()
            }
            running = true
            if (!resumed) nativeSetPaused(true)
            val r = nativeRunLoop()
            running = false
            if (r != 0) {
                runOnUiThread { Toast.makeText(this, "KEGS stopped: $r (see kegs.log)", Toast.LENGTH_LONG).show() }
            }
        }, "kegs").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    // ---- screen: picture, mouse, soft keyboard text ----

    inner class ScreenView(context: Context) : View(context) {
        var frame: Bitmap? = null
        private val dst = Rect()
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

        init {
            isFocusable = true
            isFocusableInTouchMode = true
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(0xff000000.toInt())
            val bmp = frame ?: return
            val scale = minOf(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
            val w = (bmp.width * scale).toInt()
            val h = (bmp.height * scale).toInt()
            dst.set((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2)
            canvas.drawBitmap(bmp, null, dst, paint)
        }

        // Finger = mouse. Fingers are not precise, so like Android's own
        // double-tap: a tap that starts near the last one (double-tap slop)
        // soon after it lands on exactly the same Apple pixel, and wobble
        // under the touch slop while the finger is down is ignored.
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private val doubleTapSlop = ViewConfiguration.get(context).scaledDoubleTapSlop
        private val doubleTapMs = maxOf(ViewConfiguration.getDoubleTapTimeout().toLong(), 500L)
        private var downScreenX = 0f
        private var downScreenY = 0f
        private var pressX = 0      // Apple frame pixel the press went to
        private var pressY = 0
        private var dragging = false
        private var lastTapUpMs = 0L
        private var lastTapScreenX = 0f
        private var lastTapScreenY = 0f
        private var lastTapX = 0
        private var lastTapY = 0

        // ---- touchpad mode ----
        // The whole screen is a laptop touchpad: drag moves the pointer from
        // where it is, tap clicks there, tap then drag holds the button (drag
        // windows, pull down menus). Touch and hold still for 0.4 s also holds
        // the button (buzz) until the finger lifts. A tap's release is held back for the
        // double-tap time: if the finger comes back it becomes a double-click
        // (lift without moving) or a drag (move), never a click plus a drag.
        // Faster swipes move the pointer further, like a real touchpad.
        var touchpad = true
            set(v) {
                if (field != v) padReset()
                field = v
            }
        private val tapMs = ViewConfiguration.getTapTimeout().toLong() * 3   // ~300 ms
        private val padRelease = Runnable { nativeMouseMove(0, 0, false); padHeld = false }
        // Touch and hold still: press the button (and buzz) until the finger lifts.
        private val longPressMs = 400L
        private val padLongPress = Runnable {
            if (!padHeld && !padMoved) {
                nativeMouseMove(0, 0, true)
                padHeld = true
                buzz()
            }
        }
        // The vibration motor directly: performHapticFeedback is skipped when
        // the phone's touch feedback setting is off (the default on many phones).
        private fun buzz() {
            val vib = if (android.os.Build.VERSION.SDK_INT >= 31)
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager).defaultVibrator
            else
                @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator)
            if (!vib.hasVibrator()) return
            vib.vibrate(android.os.VibrationEffect.createOneShot(30, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
        }
        private var padHeld = false        // IIgs button down from a tap / tap-drag
        private var padReleasePending = false
        private var padDownMs = 0L
        private var padLastX = 0f
        private var padLastY = 0f
        private var padLastMs = 0L
        private var padMoved = false
        private var padRestX = 0f          // fractions of an Apple pixel left over
        private var padRestY = 0f

        private fun padReset() {
            removeCallbacks(padRelease)
            removeCallbacks(padLongPress)
            if (padHeld) nativeMouseMove(0, 0, false)
            padHeld = false
            padReleasePending = false
        }

        private fun padTouch(e: MotionEvent): Boolean {
            val bmp = frame ?: return true
            if (dst.width() == 0) return true
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (!padHeld) nativeMouseSync()
                    padDownMs = e.eventTime
                    padLastX = e.x; padLastY = e.y; padLastMs = e.eventTime
                    downScreenX = e.x; downScreenY = e.y
                    padMoved = false
                    padRestX = 0f; padRestY = 0f
                    // Back within the double-tap time: the button is still
                    // down from the tap, keep it down for this touch.
                    if (padReleasePending) {
                        removeCallbacks(padRelease)
                        padReleasePending = false
                    } else if (!padHeld) {
                        postDelayed(padLongPress, longPressMs)
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!padMoved && Math.hypot((e.x - downScreenX).toDouble(), (e.y - downScreenY).toDouble()) > touchSlop) {
                        padMoved = true
                        removeCallbacks(padLongPress)
                        padLastX = e.x; padLastY = e.y; padLastMs = e.eventTime
                    }
                    if (padMoved) {
                        val dxs = e.x - padLastX
                        val dys = e.y - padLastY
                        val dt = maxOf(1L, e.eventTime - padLastMs)
                        // speed in dp per ms: slow = 1:1 with the picture, fast up to 3x
                        val speed = Math.hypot(dxs.toDouble(), dys.toDouble()).toFloat() / resources.displayMetrics.density / dt
                        val gain = (1f + (speed - 0.3f) * 1.5f).coerceIn(1f, 3f)
                        val toApple = bmp.width.toFloat() / dst.width()
                        padRestX += dxs * toApple * gain
                        padRestY += dys * toApple * gain
                        val ix = padRestX.toInt()
                        val iy = padRestY.toInt()
                        padRestX -= ix; padRestY -= iy
                        if (ix != 0 || iy != 0) nativeMouseMove(ix, iy, padHeld)
                        padLastX = e.x; padLastY = e.y; padLastMs = e.eventTime
                    }
                }
                MotionEvent.ACTION_UP -> {
                    removeCallbacks(padLongPress)
                    val tap = !padMoved && e.eventTime - padDownMs < tapMs
                    when {
                        padHeld && tap -> {
                            // second tap of a double-click: up, down, up
                            nativeMouseMove(0, 0, false)
                            nativeMouseMove(0, 0, true)
                            nativeMouseMove(0, 0, false)
                            padHeld = false
                        }
                        padHeld -> {
                            // end of a tap-drag (or a long still press)
                            nativeMouseMove(0, 0, false)
                            padHeld = false
                        }
                        tap -> {
                            // click; the release waits in case a drag follows
                            nativeMouseMove(0, 0, true)
                            padHeld = true
                            padReleasePending = true
                            postDelayed(padRelease, tapMs)
                        }
                    }
                }
                MotionEvent.ACTION_CANCEL -> padReset()
            }
            return true
        }
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (touchpad) return padTouch(e)
            val bmp = frame ?: return true
            if (dst.width() == 0) return true
            val x = ((e.x - dst.left) * bmp.width / dst.width()).toInt()
            val y = ((e.y - dst.top) * bmp.height / dst.height()).toInt()
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downScreenX = e.x
                    downScreenY = e.y
                    dragging = false
                    val nearLast = Math.hypot((e.x - lastTapScreenX).toDouble(), (e.y - lastTapScreenY).toDouble()) < doubleTapSlop
                    if (nearLast && e.eventTime - lastTapUpMs < doubleTapMs) {
                        pressX = lastTapX
                        pressY = lastTapY
                    } else {
                        pressX = x
                        pressY = y
                    }
                    nativeMouse(pressX, pressY, true)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging && Math.hypot((e.x - downScreenX).toDouble(), (e.y - downScreenY).toDouble()) > touchSlop) {
                        dragging = true
                    }
                    if (dragging) nativeMouse(x, y, true)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        nativeMouse(x, y, false)
                        lastTapUpMs = 0L
                    } else {
                        nativeMouse(pressX, pressY, false)
                        lastTapUpMs = e.eventTime
                        lastTapScreenX = downScreenX
                        lastTapScreenY = downScreenY
                        lastTapX = pressX
                        lastTapY = pressY
                    }
                }
            }
            return true
        }

        override fun onCheckIsTextEditor() = true

        // The soft keyboard: no suggestions or autocorrect, each committed
        // character is typed on the IIgs; Delete is the IIgs Delete key.
        override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
            outAttrs.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN or
                EditorInfo.IME_ACTION_NONE
            return object : BaseInputConnection(this, false) {
                override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean {
                    text.forEach { nativeType(it.code) }
                    return true
                }

                override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                    repeat(maxOf(beforeLength, 1)) { nativeType(0x7f) }
                    return true
                }
            }
        }
    }

    private companion object {
        const val PICK = 1
        const val TAG = "KegsSpike"
        // IIgs (ADB) key codes, as in kegs_machine.h.
        const val A2_RETURN = 0x24
        const val A2_ESC = 0x35
        const val A2_CTRL = 0x36
        const val A2_COMMAND = 0x37
        const val A2_OPTION = 0x3a
        const val A2_LEFT = 0x3b
        const val A2_RIGHT = 0x3c
        const val A2_DOWN = 0x3d
        const val A2_UP = 0x3e
    }
}
