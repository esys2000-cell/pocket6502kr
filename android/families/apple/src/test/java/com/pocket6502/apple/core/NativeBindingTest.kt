package com.pocket6502.apple.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/**
 * JNI binds each `external fun` to a C function named after its package,
 * class and method, so a moved or renamed bridge only fails when the engine
 * starts on a device. This keeps the two sides matched on the JVM.
 */
class NativeBindingTest {

    // Class literals load without initialising, so the libraries are never loaded.
    private val bridges = listOf(AppleWinBridge::class.java, KegsNative::class.java)

    private val exported = Regex("""\b(Java_\w+)\s*\(""")

    /** JNI's short name: `.` becomes `_`, and `_` and non-ASCII characters are escaped. */
    private fun mangle(name: String) = name.map { c ->
        when {
            c == '_' -> "_1"
            c == '.' -> "_"
            c.isLetterOrDigit() && c.code < 128 -> "$c"
            else -> "_0%04x".format(c.code)
        }
    }.joinToString("")

    @Test
    fun everyNativeMethodHasItsCFunctionAndNoneAreLeftOver() {
        val declared = bridges.flatMap { bridge ->
            bridge.declaredMethods.filter { Modifier.isNative(it.modifiers) }
                .map { "Java_${mangle(bridge.name)}_${mangle(it.name)}" }
        }.toSortedSet()
        val defined = File("src/main/cpp").walk()
            .filter { it.extension in setOf("c", "cpp") }
            .flatMap { file -> exported.findAll(file.readText()).map { it.groupValues[1] } }
            .toSortedSet()

        assertTrue("the bridges declare native methods", declared.isNotEmpty())
        assertEquals(declared, defined)
    }
}
