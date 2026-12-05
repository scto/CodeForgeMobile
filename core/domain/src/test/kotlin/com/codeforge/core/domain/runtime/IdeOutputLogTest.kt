package com.codeforge.core.domain.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdeOutputLogTest {

    @Test fun ringBufferKeepsNewestLines() {
        IdeOutputLog.clear()
        IdeOutputLog.setCapacity(IdeOutputLog.MIN_LINES)
        repeat(IdeOutputLog.MIN_LINES + 50) { IdeOutputLog.append(1, "t", IdeProgressKind.INSTALL, "line $it") }
        val lines = IdeOutputLog.snapshot()
        assertEquals(IdeOutputLog.MIN_LINES, lines.size)
        assertEquals("line 50", lines.first().text)
        IdeOutputLog.clear()
        assertEquals(0, IdeOutputLog.size())
        IdeOutputLog.setCapacity(IdeOutputLog.DEFAULT_LINES)
    }

    @Test fun capacityIsClamped() {
        IdeOutputLog.setCapacity(10)
        assertEquals(IdeOutputLog.MIN_LINES, IdeOutputLog.capacity)
        IdeOutputLog.setCapacity(1_000_000)
        assertEquals(IdeOutputLog.MAX_LINES, IdeOutputLog.capacity)
        IdeOutputLog.setCapacity(IdeOutputLog.DEFAULT_LINES)
    }

    @Test fun registryWritesHeaderAndFooter() {
        IdeOutputLog.clear()
        val id = IdeProgressRegistry.begin(IdeProgressKind.INSTALL, "apt ripgrep")
        IdeProgressRegistry.log(id, "Setting up ripgrep")
        IdeProgressRegistry.end(id, failed = false)
        val texts = IdeOutputLog.snapshot().map { it.text }
        assertEquals("▶ apt ripgrep", texts[0])
        assertEquals("Setting up ripgrep", texts[1])
        assertTrue(texts[2].startsWith("✔ apt ripgrep"))
        assertEquals(OutputLevel.SUCCESS, IdeOutputLog.snapshot()[2].level)
    }

    @Test fun classifiesTypicalLines() {
        assertEquals(OutputLevel.ERROR, IdeOutputLog.classify("e: file:///a/B.kt:3:1 Unresolved reference"))
        assertEquals(OutputLevel.WARNING, IdeOutputLog.classify("w: /a/B.kt: (3, 1): deprecated"))
        assertEquals(OutputLevel.SUCCESS, IdeOutputLog.classify("BUILD SUCCESSFUL in 12s"))
        assertEquals(OutputLevel.INFO, IdeOutputLog.classify("> Task :app:compileDebugKotlin"))
    }

    @Test fun parsesLinks() {
        assertEquals(OutputLink.FilePosition("/p/app/A.kt", 12, 5), OutputLinks.parse("e: file:///p/app/A.kt:12:5 Unresolved reference: foo"))
        assertEquals(OutputLink.FilePosition("/p/A.kt", 3, 7), OutputLinks.parse("w: /p/A.kt: (3, 7): Parameter never used"))
        assertEquals(OutputLink.FilePosition("/p/src/Main.java", 9, 1), OutputLinks.parse("/p/src/Main.java:9: error: cannot find symbol"))
        assertEquals(OutputLink.FileName("MainActivity.kt", 42), OutputLinks.parse("    at com.x.MainActivity.onCreate(MainActivity.kt:42)"))
        assertNull(OutputLinks.parse("> Task :app:compileDebugKotlin"))
    }
}
