package com.pocket6502.core

import android.util.Log

/** Warnings for logcat, kept out of the classes tests run on the JVM. Tests pass [NONE]. */
fun interface AppLog {
    fun warn(message: String, error: Throwable?)

    fun warn(message: String) = warn(message, null)

    companion object {
        val NONE = AppLog { _, _ -> }

        /** To logcat under [tag]. */
        fun android(tag: String) = AppLog { message, error -> Log.w(tag, message, error) }
    }
}
