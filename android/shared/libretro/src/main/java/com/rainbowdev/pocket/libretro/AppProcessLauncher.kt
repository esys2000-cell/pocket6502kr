package com.rainbowdev.pocket.libretro

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Launches [LibretroService]'s process by binding to it, for
 * [EngineProcesses]. Its binder's death is the process's: that's when
 * `onGone` is told, whether the game closed or the core crashed. The binding
 * is let go of then too, or Android would start the service again.
 */
class AppProcessLauncher(
    context: Context,
    /** How long the process may take to start. */
    private val startTimeoutMs: Long = START_TIMEOUT_MS
) : ProcessLauncher {
    private val context = context.applicationContext

    /**
     * Each launched process's binder until its death is told: Android drops
     * a binder's death recipients once nothing holds the binder.
     */
    private val watched: MutableSet<IBinder> = ConcurrentHashMap.newKeySet()

    /** Blocks until the process has started: not on the main thread, which delivers the binding. */
    override fun launch(onGone: () -> Unit): EngineProcess? {
        check(Looper.myLooper() != Looper.getMainLooper()) { "an engine process is launched off the main thread" }
        val bound = ArrayBlockingQueue<IBinder>(1)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                bound.offer(binder)
            }

            override fun onServiceDisconnected(name: ComponentName) = Unit
        }
        val stillBound = AtomicBoolean(true)
        val unbind = { if (stillBound.getAndSet(false)) context.unbindService(connection) }
        if (!context.bindService(Intent(context, LibretroService::class.java), connection, Context.BIND_AUTO_CREATE)) {
            unbind()
            return null
        }
        val binder = bound.poll(startTimeoutMs, TimeUnit.MILLISECONDS)
        if (binder == null) {
            unbind()
            return null
        }
        val process = AppEngineProcess(ILibretroEngine.Stub.asInterface(binder), unbind)
        watched += binder
        try {
            binder.linkToDeath({
                watched -= binder
                process.markGone()
                unbind()
                onGone()
            }, 0)
        } catch (died: RemoteException) {
            watched -= binder
            unbind()
            return null
        }
        return process
    }

    private companion object {
        const val START_TIMEOUT_MS = 5_000L
    }
}
