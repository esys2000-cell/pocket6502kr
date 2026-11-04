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
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import java.io.File

/**
 * Throwaway test: KEGS 1.38 on a phone. First run asks for a IIgs ROM and a
 * disk image (pick both at once), copies them into app storage, then
 * boots. Touch = mouse: the finger is the pointer, finger down = button.
 * Hold two fingers for 1.5 s to pick different files (restart the app after).
 *
 * Timing: the native loop makes frames on its own steady 59.92 Hz clock;
 * this side shows the newest one on each display vsync (Choreographer),
 * like Pocket6502's VsyncRenderer. Both log their timing every 5 s.
 */
class MainActivity : Activity(), Choreographer.FrameCallback {

    private external fun nativeStart(dir: String, rom: String, disk: String, slot: String): Int
    private external fun nativeFrameWidth(): Int
    private external fun nativeFrameHeight(): Int
    private external fun nativeRunLoop(): Int
    private external fun nativeStop()
    private external fun nativeTakeFrame(bitmap: Bitmap, lastSeq: Int): Int
    private external fun nativeFrameSeq(): Int
    private external fun nativeMouse(x: Int, y: Int, down: Boolean)
    private external fun nativeSetPaused(paused: Boolean)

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
        setContentView(screen)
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

    private fun romFile() = File(filesDir, "rom.bin")
    private fun diskFile(): File? = filesDir.listFiles()?.firstOrNull { it.name.startsWith("disk.") }

    private fun pickFiles() {
        Toast.makeText(this, "Pick a IIgs ROM and a disk image (both at once)", Toast.LENGTH_LONG).show()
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
        for (uri in uris) {
            val (name, size) = nameAndSize(uri)
            if (size == 131072L || size == 262144L) {
                copy(uri, romFile())
            } else {
                diskFile()?.delete()
                copy(uri, File(filesDir, "disk." + name.substringAfterLast('.', "po").lowercase()))
            }
        }
        if (romFile().exists() && diskFile() != null) startEmulator() else pickFiles()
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
        // 140K images go in the 5.25" drive (slot 6); everything else in
        // the 3.5" drive (slot 5).
        val slot = if (disk.length() in 143_000L..144_000L || disk.extension in setOf("dsk", "do", "nib")) "s6d1" else "s5d1"
        emuThread = Thread({
            val ret = nativeStart(filesDir.absolutePath, romFile().absolutePath, disk.absolutePath, slot)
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

    inner class ScreenView(context: Context) : View(context) {
        var frame: Bitmap? = null
        private val dst = Rect()
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private var twoFingers = false

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(0xff000000.toInt())
            val bmp = frame ?: return
            val scale = minOf(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
            val w = (bmp.width * scale).toInt()
            val h = (bmp.height * scale).toInt()
            dst.set((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2)
            canvas.drawBitmap(bmp, null, dst, paint)
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val bmp = frame ?: return true
            if (e.pointerCount == 2 && e.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
                postDelayed({ if (twoFingers) pickFiles() }, 1500)
            }
            val down = e.actionMasked != MotionEvent.ACTION_UP && e.actionMasked != MotionEvent.ACTION_CANCEL
            twoFingers = e.pointerCount >= 2 && down
            if (dst.width() == 0) return true
            val x = ((e.x - dst.left) * bmp.width / dst.width()).toInt()
            val y = ((e.y - dst.top) * bmp.height / dst.height()).toInt()
            nativeMouse(x, y, down)
            return true
        }
    }

    private companion object {
        const val PICK = 1
        const val TAG = "KegsSpike"
    }
}
