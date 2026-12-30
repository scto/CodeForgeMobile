package com.codeforge.core.common.text

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class TextUtilsTest {

    @Test
    fun shellQuoting() {
        assertEquals("'it'\\''s'", Shell.quote("it's"))
        assertEquals("build:prod", Shell.quoteIfNeeded("build:prod"))
        assertEquals("'a b'", Shell.quoteIfNeeded("a b"))
        assertEquals("''", Shell.quoteIfNeeded(""))
        assertEquals("ls -la '/my dir'", Shell.join(listOf("ls", "-la", "/my dir")))
    }

    @Test
    fun byteSizes() {
        assertEquals("512 B", ByteSizes.format(512, Locale.US))
        assertEquals("1.5 KiB", ByteSizes.format(1536, Locale.US))
        assertEquals("2.0 MiB", ByteSizes.format(2L * 1024 * 1024, Locale.US))
        assertEquals("1,5 GiB", ByteSizes.format(1536L * 1024 * 1024, Locale.GERMANY))
        assertEquals("", ByteSizes.formatKib(0))
        assertEquals("812 KiB", ByteSizes.formatKib(812))
        assertEquals("100.0 MiB", ByteSizes.formatKib(102_400, Locale.US))
        assertEquals("1.5 GiB", ByteSizes.formatKib(1536 * 1024L, Locale.US))
    }
}
