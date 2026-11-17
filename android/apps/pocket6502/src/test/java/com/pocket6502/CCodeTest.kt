package com.pocket6502

import org.junit.Assert.assertEquals
import org.junit.Test

class CCodeTest {

    @Test
    fun aCommentIsNotCodeButAStringIs() {
        val code = CCode.codeOf(
            """
            const char *types = "*/*"; // the Apple's own
            /* an Apple /* not nested */ int kegs = 1; /* ProDOS */
            char q = '"'; char e = '\''; const char *s = "a \"//\" b"; /* a
            multi-line IIgs comment */ int c64;
            """.trimIndent()
        )
        assertEquals(
            listOf(
                "const char *types = \"*/*\";",
                "int kegs = 1;",
                "char q = '\"'; char e = '\\''; const char *s = \"a \\\"//\\\" b\";",
                "int c64;"
            ),
            code.lines().map { it.trim() }
        )
    }
}
