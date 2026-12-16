package com.codeforge.plugin.adbwireless

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogcatTest {
    @Test
    fun commands() {
        assertEquals("adb -s 'S1' logcat -v color *:W", Logcat.command("S1", LogcatFilter("a", level = 'W')))
        assertEquals(
            "adb -s 'S1' logcat -v color --regex='crash|fatal' OkHttp:D *:S",
            Logcat.command("S1", LogcatFilter("b", tag = "OkHttp", level = 'D', grep = "crash|fatal")),
        )
        val app = Logcat.command("S1", LogcatFilter("c", packageName = "com.codeforge.app"))
        assertTrue(app, app.startsWith("PID=\$(adb -s 'S1' shell pidof -s 'com.codeforge.app');") && app.contains("--pid=\$PID"))
    }

    @Test
    fun validationAndStorage() {
        assertEquals(listOf("Name fehlt", "Paketname ungültig", "Tag ungültig"), Logcat.problems(LogcatFilter("", "x y", "a b")))
        assertTrue(Logcat.problems(LogcatFilter("n", grep = "(")).single().startsWith("Suchtext"))
        val list = listOf(LogcatFilter("App", "com.a.b", "", 'I', ""), LogcatFilter("Net", "", "OkHttp", 'D', "timeout"))
        assertEquals(list, Logcat.decode(Logcat.encode(list)))
    }
}
