package com.rainbowdev.pocket.core

import android.util.Log

/** Logcat, kept out of the classes tests run on the JVM. Tests pass [NONE]. */
interface AppLog {
    fun info(message: String)
    fun warn(message: String, error: Throwable? = null)

    companion object {
        val NONE: AppLog = object : AppLog {
            override fun info(message: String) = Unit
            override fun warn(message: String, error: Throwable?) = Unit
        }

        /** To logcat under [tag]. */
        fun android(tag: String): AppLog = object : AppLog {
            override fun info(message: String) { Log.i(tag, message) }
            override fun warn(message: String, error: Throwable?) { Log.w(tag, message, error) }
        }
    }
}
