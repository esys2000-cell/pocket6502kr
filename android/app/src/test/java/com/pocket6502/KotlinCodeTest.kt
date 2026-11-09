package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Test

class KotlinCodeTest {

    @Test
    fun aCommentIsNotCodeButAStringIs() {
        val code = KotlinCode.codeOf(
            """
            val types = "*/*" // the Apple's own
            /* an Apple /* nested */ example */ val url = "https://apple${'$'}{ "/" + x }" // IIgs
            val raw = ${"\"\"\""}a "Kegs" ${'$'}{ "}" } b${"\"\"\""}; val c = '"'; val q = '\'' // ProDOS
            """.trimIndent()
        )
        assertEquals(
            listOf(
                "val types = \"*/*\"",
                "val url = \"https://apple\${ \"/\" + x }\"",
                "val raw = \"\"\"a \"Kegs\" \${ \"}\" } b\"\"\"; val c = '\"'; val q = '\\''"
            ),
            code.lines().map { it.trim() }
        )
    }

    @Test
    fun topLevelNamesAreTheOnesOtherFilesCanUse() {
        val code = """
            package a.b

            data class Shown(val x: Int)
            sealed interface Result
            fun interface Listener { fun heard() }
            internal fun Project.configure() = Unit
            fun <T> List<T>.second(): T = this[1]
            @JvmInline value class Id(val raw: String)
            const val LIMIT = 3
            typealias Names = List<String>
            private fun hidden() = Unit
            class Outer { fun member() = Unit }
        """.trimIndent()
        assertEquals(
            setOf("Shown", "Result", "Listener", "configure", "second", "Id", "LIMIT", "Names", "Outer"),
            KotlinCode.topLevelNamesOf(code)
        )
        assertEquals("a.b", KotlinCode.packageOf(code))
    }
}
