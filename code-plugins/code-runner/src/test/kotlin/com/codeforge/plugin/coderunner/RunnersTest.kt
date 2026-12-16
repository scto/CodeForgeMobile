package com.codeforge.plugin.coderunner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunnersTest {
    @Test
    fun buildsQuotedCommand() {
        assertEquals("cd '/p/s r' && python3 '/p/s r/a b.py'", Runners.commandFor("/p/s r/a b.py"))
        assertEquals(
            "cd '/p' && clang '/p/m.c' -o \${TMPDIR:-/tmp}/'m' && \${TMPDIR:-/tmp}/'m'",
            Runners.commandFor("/p/m.c"),
        )
        assertNull(Runners.commandFor("/p/readme.md"))
    }

    @Test
    fun overridesWin() {
        val o = Runners.parseOverrides(" .py = python3 -u \$file ; md=glow \$file\nbad")
        assertEquals(mapOf("py" to "python3 -u \$file", "md" to "glow \$file"), o)
        assertEquals("cd '/p' && glow '/p/R.md'", Runners.commandFor("/p/R.md", o))
    }
}
