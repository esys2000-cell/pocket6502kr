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
}
