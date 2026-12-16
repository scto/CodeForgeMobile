package com.codeforge.plugin.loghelper

import org.junit.Assert.assertEquals
import org.junit.Test

class LogLinesTest {
    @Test
    fun expressionAndStatements() {
        val text = "fun a() {\n    val user = load()\n    show(user.name)\n}"
        assertEquals("user", LogLines.expressionAt(text, text.indexOf("user =") + 2, 0, 0))
        assertEquals("user.name", LogLines.expressionAt(text, text.indexOf("name"), 0, 0))
        assertEquals("println(\"CFLOG A.kt:3 user = \$user\")", LogLines.statement("kotlin", "user", "A.kt:3", "CFLOG", LogLines.AndroidStyle.PRINTLN))
        assertEquals("println(\"CFLOG A.kt:3 user.name = \${user.name}\")", LogLines.statement("kotlin", "user.name", "A.kt:3", "CFLOG", LogLines.AndroidStyle.PRINTLN))
        assertEquals("print(f\"CFLOG a.py:1 x = {x!r}\")", LogLines.statement("python", "x", "a.py:1", "CFLOG", LogLines.AndroidStyle.PRINTLN))
        assertEquals("console.log(\"CFLOG a.ts:1 x =\", x);", LogLines.statement("js", "x", "a.ts:1", "CFLOG", LogLines.AndroidStyle.PRINTLN))
    }

    @Test
    fun insertionWithImportAndRemoval() {
        val text = "package a\n\nimport b.C\n\nfun f() {\n    val x = 1\n}"
        val stmt = LogLines.statement("kotlin", "x", "A.kt:7", "CFLOG", LogLines.AndroidStyle.LOG)!!
        val ins = LogLines.insertion(text, text.indexOf("x ="), stmt, "kotlin", LogLines.AndroidStyle.LOG)
        var out = text
        ins.sortedByDescending { it.offset }.forEach { out = out.substring(0, it.offset) + it.text + out.substring(it.offset) }
        assertEquals(
            "package a\n\nimport b.C\nimport android.util.Log\n\nfun f() {\n    val x = 1\n    Log.d(\"CFLOG\", \"A.kt:7 x = \$x\")\n}",
            out,
        )
        val ranges = LogLines.markedLines(out, "CFLOG")
        var removed = out
        ranges.sortedByDescending { it.first }.forEach { (s, e) -> removed = removed.substring(0, s) + removed.substring(e) }
        assertEquals("package a\n\nimport b.C\nimport android.util.Log\n\nfun f() {\n    val x = 1\n}", removed)
    }
}
